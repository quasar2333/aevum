package dev.aevum.client;

import dev.aevum.Clock;
import dev.aevum.Zone;
import dev.aevum.mixin.client.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import java.util.*;
import net.minecraft.client.particle.*;

/** Lossless tick columns. Positions and velocities stay double precision.
 * No decimation, sprite resampling or entity reconstruction on playback. */
public final class ParticleMemory {
    private static final int N=128;
    private static final Clock c=Clock.CLIENT;
    private static final long LIMIT=Math.min(176L<<20,Runtime.getRuntime().maxMemory()/10);
    private static final long COST=256+N*96L;
    private static final NavigableMap<Long,Slice> history=new TreeMap<>();
    private static final ArrayDeque<Page> pool=new ArrayDeque<>();
    private static final Set<Particle> keep=Collections.newSetFromMap(new IdentityHashMap<>());
    private static IdentityHashMap<Particle,Channels> prior=new IdentityHashMap<>(), now=new IdentityHashMap<>();
    private static long bytes,lastKey=Long.MIN_VALUE,frontTick=Long.MIN_VALUE,restored=Long.MIN_VALUE;
    private static Slice last;
    static int total;
    private static boolean newFront,reviving;
    private static final class Channels {
        final long[] data;
        int refs;
        Channels(long[] data){this.data=data;}
        int size(){return 48+8*data.length;}
        static Channels capture(Particle p){
            var old=now.get(p);
            if(old==null)old=prior.get(p);
            long[] v=VisualState.read(p,old==null?null:old.data);
            if(v==null)return null;
            var v2=old!=null&&v==old.data?old:new Channels(v);
            now.put(p,v2);
            if(v2.refs++==0)bytes+=v2.size();
            return v2;
        }
    }
    private static final class Page {
        int used;
        Page next;
        final Particle[] particles=new Particle[N];
        final TextureAtlasSprite[] sprites=new TextureAtlasSprite[N];
        final Channels[] extra=new Channels[N];
        final double[] xyz=new double[6*N];
        final float[] appearance=new float[6*N];
        final int[] ticks=new int[N*2];
        final byte[] flags=new byte[N];
        void add(Particle p){
            int i=used++,k=i*6;
            ParticleAccess a=(ParticleAccess)p;
            particles[i]=p;
            sprites[i]=p instanceof SheetAccess q?q.aevum$sprite():null;
            xyz[k]=a.aevum$x();xyz[k+1]=a.aevum$y();xyz[k+2]=a.aevum$z();
            xyz[k+3]=a.aevum$dx();xyz[k+4]=a.aevum$dy();xyz[k+5]=a.aevum$dz();
            appearance[k]=a.aevum$red();appearance[k+1]=a.aevum$green();appearance[k+2]=a.aevum$blue();
            appearance[k+3]=a.aevum$alpha();appearance[k+4]=a.aevum$roll();
            appearance[k+5]=p instanceof QuadAccess q?q.aevum$size():0;
            ticks[2*i]=a.aevum$age();ticks[2*i+1]=p.getLifetime();
            flags[i]=(byte)((a.aevum$ground()?1:0)|(a.aevum$collision()?2:0));
            extra[i]=Channels.capture(p);
        }
        void apply(ParticleEngine engine,boolean adjacent){
            for(int i=0;i<used;i++){
                Particle p=particles[i];var a=(ParticleAccess)p;int k=i*6;
                boolean born=!p.isAlive(),blend=adjacent&&!born;
                a.aevum$xo(blend?a.aevum$x():xyz[k]);a.aevum$yo(blend?a.aevum$y():xyz[k+1]);a.aevum$zo(blend?a.aevum$z():xyz[k+2]);
                a.aevum$oldRoll(blend?a.aevum$roll():appearance[k+4]);
                a.aevum$removed(false);a.aevum$age(ticks[2*i]);p.setLifetime(ticks[2*i+1]);
                a.aevum$ground((flags[i]&1)!=0);a.aevum$collision((flags[i]&2)!=0);
                a.aevum$alpha(appearance[k+3]);a.aevum$roll(appearance[k+4]);
                if(extra[i]!=null)VisualState.apply(p,extra[i].data);
                p.setPos(xyz[k],xyz[k+1],xyz[k+2]);p.setParticleSpeed(xyz[k+3],xyz[k+4],xyz[k+5]);
                p.setColor(appearance[k],appearance[k+1],appearance[k+2]);
                if(sprites[i]!=null&&p instanceof SheetAccess q)q.aevum$sprite(sprites[i]);
                if(p instanceof QuadAccess q)q.aevum$size(appearance[k+5]);
                if(born){
                    reviving=true;
                    try{engine.add(p);}finally{reviving=false;}
                }
                keep.add(p);
            }
        }
        void release(){
            for(int i=0;i<used;i++){
                var v=extra[i];
                if(v!=null&&--v.refs==0)bytes-=v.size();
                particles[i]=null;extra[i]=null;sprites[i]=null;
            }
            total-=used;bytes-=COST;
            used=0;next=null;
            if(pool.size()<96)pool.add(this);
        }
    }
    private static final class Slice {
        Page first,tail;
        void add(Particle p){
            if(tail==null||tail.used==N){
                Page page=pool.poll();
                if(page==null)page=new Page();
                if(first==null)first=page;else tail.next=page;
                tail=page;bytes+=COST;
            }
            tail.add(p);total++;
        }
        void release(){
            for(Page p=first;p!=null;){Page q=p.next;p.release();p=q;}
            first=tail=null;
            if(last==this)last=null;
        }
    }
    private static void remember(Particle p,long tick){
        if(last==null||lastKey!=tick){
            lastKey=tick;last=history.computeIfAbsent(tick,k->new Slice());
        }
        last.add(p);
        while(!history.isEmpty()&&(bytes>LIMIT||tick-history.firstKey()>Zone.MAX_FRAMES))
            history.pollFirstEntry().getValue().release();
    }
    public static boolean deny(Particle p){return !reviving&&c.locked()&&inside(p);}
    static void clear(){
        history.clear();keep.clear();pool.clear();now.clear();prior.clear();last=null;
        total=0;bytes=0;frontTick=restored=Long.MIN_VALUE;newFront=false;
    }
    public static boolean inside(Particle p){
        if(c.area==null)return false;
        var a=(ParticleAccess)p;
        return c.area.contains(a.aevum$x(),a.aevum$y(),a.aevum$z());
    }
    public static void prepare(ParticleEngine engine){
        if(c.area==null)return;
        newFront=c.rate==0&&c.wave>0&&frontTick!=c.ticks;
        frontTick=c.ticks;
        if(!c.reversing()){
            restored=Long.MIN_VALUE;
            if(!keep.isEmpty())keep.clear();
            var reuse=prior;prior=now;now=reuse;
            if(!now.isEmpty())now.clear();
            return;
        }
        if(restored==c.ticks)return;
        boolean adjacent=restored!=Long.MIN_VALUE&&restored-c.ticks==1;
        restored=c.ticks;keep.clear();
        while(!history.isEmpty()&&history.lastKey()>c.ticks)history.pollLastEntry().getValue().release();
        var entry=history.floorEntry(c.ticks);
        if(entry!=null&&c.ticks-entry.getKey()<=2)
            for(Page page=entry.getValue().first;page!=null;page=page.next)page.apply(engine,adjacent);
    }
    public static void tick(Particle p){
        if(!inside(p)){p.tick();return;}
        if(c.reversing()&&!keep.contains(p)){p.remove();return;}
        if(c.locked()){if(newFront)remember(p,c.ticks-1);return;}
        for(int i=0;i<c.steps&&p.isAlive();i++){
            remember(p,c.ticks-c.steps+i);
            p.tick();
            if(!inside(p))break;
        }
    }
}
