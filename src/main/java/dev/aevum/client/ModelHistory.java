package dev.aevum.client;

import dev.aevum.Clock;
import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * View-independent animation track. Store transforms, not mesh vertices,
 * per rendered object, keyed by the actual renderer's shared model parts.
 * Restore every part on exit so another entity using the model is untouched.
 */
public final class ModelHistory {
    private static final Clock C=Clock.CLIENT;
    private static final int BUDGET=230_000;
    private record Joint(float x,float y,float z,float a,float b,float c,float sx,float sy,float sz,
                         boolean visible,boolean skip) {
        Joint(ModelPart p){this(p.x,p.y,p.z,p.xRot,p.yRot,p.zRot,p.xScale,p.yScale,p.zScale,p.visible,p.skipDraw);}
        void set(ModelPart p) {
            p.setPos(x,y,z);p.setRotation(a,b,c);p.xScale=sx;p.yScale=sy;p.zScale=sz;
            p.visible=visible;p.skipDraw=skip;
        }
        private static float angle(float x,float y,float f){
            float d=y-x;
            return x+f*(d-(float)(Math.PI*2)*Math.round(d/(float)(Math.PI*2)));
        }
        void interpolate(ModelPart p,Joint later,float f){
            if(later==null){set(p);return;}
            p.setPos(Mth.lerp(f,x,later.x),Mth.lerp(f,y,later.y),Mth.lerp(f,z,later.z));
            p.setRotation(angle(a,later.a,f),angle(b,later.b,f),angle(c,later.c,f));
            p.xScale=Mth.lerp(f,sx,later.sx);p.yScale=Mth.lerp(f,sy,later.sy);p.zScale=Mth.lerp(f,sz,later.sz);
            p.visible=visible;p.skipDraw=skip;
        }
    }
    static class Slice {
        int count;
        final Map<Object,IdentityHashMap<Object,float[]>> custom=new HashMap<>();
        final Map<Object,IdentityHashMap<ModelPart,Joint>> poses=new HashMap<>();
    }
    private static final NavigableMap<Long,Slice> track=new TreeMap<>();
    private static final IdentityHashMap<ModelPart,Joint> undo=new IdentityHashMap<>();
    private static int count;
    private static Map<ModelPart,Joint> current,next;
    private static Slice slice;
    private static float fraction;
    private static Map<Object,float[]> bones,following;
    public static void clear(){end();track.clear();count=0;}
    static void branch(long t){
        while(!track.isEmpty() && track.lastKey()>t)count-=track.pollLastEntry().getValue().count;
    }
    public static void begin(Entity entity) { if(C.includes(entity)&&!(entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon)) beginKey(entity.getUUID());else end(); }
    public static void begin(BlockEntity block){
        if(C.area!=null&&C.area.contains(block.getBlockPos()))beginKey(block.getBlockPos());else end();
    }
    private static void beginKey(Object id) {
        end();
        long tick=C.stillTime();
        if(!C.locked()) {
            while(!track.isEmpty() && (count>BUDGET || tick-track.firstKey()>1200))
                count-=track.pollFirstEntry().getValue().count;
            slice=track.computeIfAbsent(tick,k->new Slice());
            bones=slice.custom.computeIfAbsent(id,k->new IdentityHashMap<>());
            current=slice.poses.computeIfAbsent(id,k->new IdentityHashMap<>());
        }else{
            double at=C.reversing()?EyeHistory.cursor():tick;
            tick=(long)Math.floor(at);
            var lo=track.floorEntry(tick);
            var hi=track.higherEntry(tick);
            fraction=C.reversing()&&lo!=null&&hi!=null?
                (float)((at-lo.getKey())/(hi.getKey()-lo.getKey())):0;
            if(lo!=null && tick-lo.getKey()<=8)current=lo.getValue().poses.get(id);
            if(hi!=null && hi.getKey()-tick<=8)next=hi.getValue().poses.get(id);
            if(current==null)current=next;
            if(lo!=null && tick-lo.getKey()<=8)bones=lo.getValue().custom.get(id);
            if(hi!=null && hi.getKey()-tick<=8)following=hi.getValue().custom.get(id);
            if(bones==null)bones=following;
        }
    }
    public static void part(ModelPart p){
        if(current==null)return;
        if(!C.locked()){
            if(current.put(p,new Joint(p))==null){count++;slice.count++;}
        }else{
            Joint j=current.get(p);
            if(j==null)return;
            undo.put(p,new Joint(p));
            j.interpolate(p,next==null?null:next.get(p),fraction);
        }
    }
    public static void done(ModelPart p){
        if(!undo.isEmpty()){Joint old=undo.remove(p);if(old!=null)old.set(p);}
    }
    public static void end(){
        if(!undo.isEmpty()){undo.forEach((p,j)->j.set(p));undo.clear();}
        current=next=null;bones=following=null;slice=null;
    }
    /** Per-renderer channels for optional model libraries. A read never writes
     * to an animation controller or alters the shared bone for other models. */
    public static float channel(Object part,int axis,float live){
        if(bones==null || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread())return live;
        float[] value=bones.get(part);
        if(!C.locked()){
            if(value==null){
                value=new float[14];Arrays.fill(value,Float.NaN);
                bones.put(part,value);count++;slice.count++;
            }
            value[axis]=live;return live;
        }
        if(value==null || Float.isNaN(value[axis]))return live;
        float from=value[axis];
        if(axis>=12||following==null||!C.reversing())return from;
        float[] hi=following.get(part);
        if(hi==null||!Float.isFinite(hi[axis]))return from;
        return axis<3?Joint.angle(from,hi[axis],fraction):Mth.lerp(fraction,from,hi[axis]);
    }
    public static boolean local(){return current!=null||bones!=null;}
    static int size(){return count;}
}
