package dev.aevum.client;

import dev.aevum.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side batches owned by a foreign particle engine. Keep the original
 * render objects, their scalar state and their ordered child lists. No render
 * buffers, world copies, off-thread ticking or calls to spawn on playback.
 * A composite effect belongs to the clock at its emitter, as does a model.
 */
public final class EffectTrack {
    private EffectTrack(){}
    private static final Clock c=Clock.CLIENT;
    private static final long LIMIT=Math.min(384L<<20,Runtime.getRuntime().maxMemory()/8);
    private static long bytes;
    private static final TreeMap<Long,Page> pages=new TreeMap<>();
    private static final IdentityHashMap<Object,List<Object>> parked=new IdentityHashMap<>();
    private static boolean failed,advanced;
    private static long playing=Long.MIN_VALUE,offset;
    private static int lastWave=-1;
    private static final Set<Object> motionless=Collections.newSetFromMap(new IdentityHashMap<>());
    // The clock in a sync packet can be one tick late. A sequence of
    // effects has to be append-only, even when two packets share a time.
    static void startReverse(long time){
        playing=Long.MIN_VALUE;
        offset=pages.isEmpty()?0:pages.lastKey()-time;
    }
    private static long nextPage(long target,long step){
        if(playing==Long.MIN_VALUE)return target;
        long next=playing-step;
        if(Math.abs(target-next)<=1)return next;
        return Math.min(target,playing);
    }
    private static final IdentityHashMap<Object,Sample> held=new IdentityHashMap<>();
    private static final class Emitter {
        final Field x,y,z,box,dead;
        final Method tick;
        final ArrayList<Field> groups=new ArrayList<>();
        Emitter(Class<?> t) throws ReflectiveOperationException {
            x=t.getField("x");y=t.getField("y");z=t.getField("z");
            dead=t.getField("dead");tick=t.getMethod("tick");
            Field aabb=null;
            for(Class<?> k=t;k!=null&&k!=Object.class;k=k.getSuperclass()){
                for(Field field:k.getDeclaredFields()){
                    int m=field.getModifiers();
                    if(Modifier.isStatic(m)||field.isSynthetic())continue;
                    if(field.getType()==AABB.class&&!Modifier.isFinal(m)&&field.trySetAccessible())aabb=field;
                    if(List.class.isAssignableFrom(field.getType())&&Modifier.isFinal(m)&&field.trySetAccessible())groups.add(field);
                }
            }
            box=aabb;
        }
        boolean inside(Object p) throws IllegalAccessException {
            return c.area.contains(x.getDouble(p),y.getDouble(p),z.getDouble(p));
        }
    }
    private static final ClassValue<Emitter> META=new ClassValue<>(){
        protected Emitter computeValue(Class<?> t){
            try{return new Emitter(t);}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        }
    };
    private static final class Shape {
        final Field[] numbers,colors;
        final Field age,dead;
        Shape(Class<?> t) throws ReflectiveOperationException {
            var ns=new ArrayList<Field>();var cs=new ArrayList<Field>();
            Field d=null;
            age=t.getDeclaredField("age");age.setAccessible(true);
            for(Field f:t.getDeclaredFields()){
                int m=f.getModifiers();
                if(Modifier.isStatic(m)||Modifier.isFinal(m)||f.isSynthetic())continue;
                // Per-step columns. Birth constants such as angle, seed,
                // lifetime and scale endpoints remain on the original object.
                if(f.getType()==double.class&&f.getName().matches("(?:pos|prevPos|motion)[XYZ]")){f.setAccessible(true);ns.add(f);}
                if(f.getType()==Vec3.class){f.setAccessible(true);cs.add(f);}
                if(f.getType()==boolean.class&&f.getName().equals("isDead")){f.setAccessible(true);d=f;}
            }
            numbers=ns.toArray(Field[]::new);colors=cs.toArray(Field[]::new);dead=d;
        }
    }
    private static final ClassValue<Shape> SHAPES=new ClassValue<>(){
        protected Shape computeValue(Class<?> t){
            try{return new Shape(t);}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        }
    };
    private static final class Group {
        final List<Object> list;
        final Object[] items;
        final int[] age;
        final double[] xyz;
        final Object[] colors;
        final Shape shape;
        @SuppressWarnings("unchecked")
        Group(List<?> source) throws IllegalAccessException {
            list=(List<Object>)source;items=list.toArray();int n=items.length;
            shape=n==0?null:SHAPES.get(items[0].getClass());
            age=new int[n];xyz=new double[n==0?0:n*shape.numbers.length];
            colors=new Object[n==0?0:n*shape.colors.length];
            int j=0,k=0;
            for(int i=0;i<n;i++){
                Object item=items[i];age[i]=shape.age.getInt(item);
                for(var f:shape.numbers)xyz[j++]=f.getDouble(item);
                for(var f:shape.colors)colors[k++]=f.get(item);
            }
        }
        void restore() throws IllegalAccessException {
            list.clear();
            int j=0,k=0;
            for(int i=0;i<items.length;i++){
                Object item=items[i];shape.age.setInt(item,age[i]);
                if(shape.dead!=null)shape.dead.setBoolean(item,false);
                for(var f:shape.numbers)f.setDouble(item,xyz[j++]);
                for(var f:shape.colors)f.set(item,colors[k++]);
                list.add(item);
            }
        }
        // Immutable colour vectors are shared by two adjacent frames.
        long weight(){return 160L+items.length*16L+xyz.length*8L+colors.length*26L;}
    }
    private static final class Sample {
        final Object particle;
        final long[] data;
        final Group[] nested;
        final Object box;
        long size;
        int users;
        long stalled=Long.MAX_VALUE;
        Sample(Object p) throws IllegalAccessException {
            var m=META.get(p.getClass());particle=p;
            box=m.box==null?null:m.box.get(p);
            data=VisualState.read(p);
            size=224+(data==null?0:8L*data.length);
            nested=new Group[m.groups.size()];
            for(int i=0;i<nested.length;i++){
                nested[i]=new Group((List<?>)m.groups.get(i).get(p));size+=nested[i].weight();
            }
        }
        void restore() throws IllegalAccessException {
            VisualState.apply(particle,data);
            if(box!=null)META.get(particle.getClass()).box.set(particle,box);
            for(var g:nested)g.restore();
        }
    }
    private static final class Page {
        long size=128;
        final IdentityHashMap<Object,List<Sample>> layers=new IdentityHashMap<>();
        Page(Map<?,List<Object>> live,long key)throws IllegalAccessException{
            var scope=c.area.at(-1);
            for(var pair:live.entrySet())for(Object p:pair.getValue()){
                var m=META.get(p.getClass());
                if(!scope.contains(m.x.getDouble(p),m.y.getDouble(p),m.z.getDouble(p)))continue;
                var snap=held.get(p);
                if(snap==null){
                    snap=new Sample(p);
                    if(c.locked()&&inside(p)){held.put(p,snap);snap.stalled=key;}
                }
                size+=16;
                layers.computeIfAbsent(pair.getKey(),k->new ArrayList<>()).add(snap);
            }
        }
        long retain(){
            long n=size;
            for(var batch:layers.values())for(var s:batch)if(s.users++==0)n+=s.size;
            return n;
        }
        long release(){
            long n=size;
            for(var batch:layers.values())for(var s:batch)if(--s.users==0)n+=s.size;
            return n;
        }
        void restore(Map<?,List<Object>> live)throws IllegalAccessException{
            for(var pair:layers.entrySet()){
                var layer=live.get(pair.getKey());if(layer==null)continue;
                for(var s:pair.getValue()){
                    // A particle that already escaped must stay in the live
                    // world. Never install the same instance in both clocks.
                    if(!inside(s.particle))continue;
                    if(playing>=s.stalled)motionless.add(s.particle);
                    s.restore();layer.add(s.particle);
                }
            }
        }
    }
    private static void disable(Throwable t){
        if(!failed)Aevum.LOG.warn("External particle history disabled for this level",t);
        failed=true;pages.clear();held.clear();bytes=0;
    }
    private static boolean inside(Object p){
        if(c.area==null||p==null||failed)return false;
        try{return META.get(p.getClass()).inside(p);}
        catch(ReflectiveOperationException|RuntimeException ex){disable(ex);return false;}
    }
    public static float partial(Object p,float original){
        if(!inside(p))return original;
        if(c.reversing()){
            if(motionless.contains(p))return 1f;
            return c.rate==-1f?1f-original:1f-EyeHistory.progress();
        }
        return ClientTime.partial(original);
    }
    public static boolean quiet(Object p){
        var player=net.minecraft.client.Minecraft.getInstance().player;return inside(p)&&(c.locked()||player!=null&&c.observer(player));
    }
    private static void remember(Map<?,List<Object>> live,long tick)throws IllegalAccessException {
        if(live.isEmpty()&&pages.isEmpty())return;
        if(!pages.isEmpty())tick=pages.lastKey()+1;
        Page v=new Page(live,tick);pages.put(tick,v);
        bytes+=v.retain();
        while(!pages.isEmpty()&&(bytes>LIMIT||tick-pages.firstKey()>Zone.MAX_FRAMES))
            bytes-=pages.pollFirstEntry().getValue().release();
    }
    // Engine still runs its own insertion, death and render-order logic for
    // every batch outside the field. Inside, temporarily detach the held set.
    public static void before(Map<?,List<Object>> live,List<Object> queued){
        advanced=false;
        if(c.area==null||failed)return;
        if(!c.locked()){
            lastWave=-1;held.clear();
            if(c.steps>0){advanced=true;return;}
        }
        if(c.locked())queued.removeIf(EffectTrack::inside);
        for(var e:live.entrySet()){
            List<Object> batch=e.getValue();
            if(batch.isEmpty())continue;
            if(c.reversing()){batch.removeIf(EffectTrack::inside);continue;}
            batch.removeIf(p->{
                if(!inside(p))return false;
                parked.computeIfAbsent(e.getKey(),k->new ArrayList<>()).add(p);
                return true;
            });
        }
    }
    public static void after(Map<?,List<Object>> live){
        for(var e:parked.entrySet()){
            var batch=live.get(e.getKey());if(batch!=null)batch.addAll(e.getValue());
        }
        parked.clear();
        if(c.area==null||failed)return;
        try{
            if(c.reversing()){
                motionless.clear();
                playing=nextPage(c.ticks+offset,-(long)c.rate);
                var f=pages.floorEntry(playing);
                if(f!=null)f.getValue().restore(live);
            }else if(c.wave>=0&&lastWave!=c.wave){
                lastWave=c.wave;
                // A moving front stops emitters at different times. Record the
                // moving ones and share held samples until the wave finishes.
                remember(live,c.ticks);
            }else if(advanced){
                for(int i=1;i<c.steps;i++){
                    remember(live,c.ticks-c.steps+i);
                    for(var batch:live.values())for(var it=batch.iterator();it.hasNext();){
                        Object p=it.next();if(!inside(p))continue;
                        var m=META.get(p.getClass());m.tick.invoke(p);
                        if(m.dead.getBoolean(p))it.remove();
                    }
                }
                remember(live,c.ticks);
            }
        }catch(ReflectiveOperationException|RuntimeException ex){disable(ex);}
    }
    public static void clear(){pages.clear();parked.clear();held.clear();motionless.clear();lastWave=-1;playing=Long.MIN_VALUE;offset=0;bytes=0;failed=advanced=false;}
    static void branch(long t){
        held.clear();motionless.clear();lastWave=-1;
        long cut=t+offset;
        while(!pages.isEmpty()&&pages.lastKey()>cut)bytes-=pages.pollLastEntry().getValue().release();
        playing=Long.MIN_VALUE;offset=0;
    }
}
