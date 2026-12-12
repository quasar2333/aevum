package dev.aevum.client;

import dev.aevum.*;
import java.util.TreeMap;
import net.minecraft.client.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

/** Capture the actual first-person camera after vanilla positions it. Samples
 * never move the player or an observer and never retain world references. */
public final class EyeHistory {
    private static final Clock c=Clock.CLIENT;
    private static final ViewTrack track=new ViewTrack();
    private static final ViewTrack.Aim aim=new ViewTrack.Aim();
    private static final TreeMap<Double,Pose> path=new TreeMap<>();
    private static long ticks;
    private static boolean muted;
    public record Pose(Vec3 point,float yaw,float pitch){}
    public static void damage(Entity e, DamageSource hit){
        if(e!=Minecraft.getInstance().player)return;
        boolean breath=hit.is(DamageTypes.DRAGON_BREATH)
            ||hit.is(DamageTypes.INDIRECT_MAGIC)&&hit.getEntity() instanceof EnderDragon
            ||hit.getDirectEntity() instanceof AreaEffectCloud cloud
                &&(cloud.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH
                   ||hit.getEntity() instanceof EnderDragon);
        muted=breath&&!Boolean.getBoolean("aevum.breathTilt")
            ||hit.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)&&!Boolean.getBoolean("aevum.fireTilt");
    }
    public static boolean holdTilt(){
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.getCameraEntity()==mc.player&&
            (ClientTime.frozen()||muted&&c.area!=null&&mc.player.hurtTime>0);
    }
    static void advance(){ticks++;}
    static void clear(){path.clear();aim.clear();track.reset();muted=false;ticks=0;}
    static void branch(long t){path.tailMap((double)t,false).clear();aim.truncate(t);track.reset();}
    public static float partial(float value){
        if(c.rate==0)return 1;
        if(c.rate<0)return value;
        return c.rate>=1?value:(float)Math.min(1,c.remainder+value*c.rate);
    }
    public static Pose eye(Camera camera){
        var mc=Minecraft.getInstance();
        if(c.area==null||mc.player==null||mc.getCameraEntity()!=mc.player||camera.isDetached()
            ||camera!=mc.gameRenderer.getMainCamera()||!c.includes(mc.player))return null;
        float part=mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        if(!c.locked()){
            if(mc.isPaused())return null;
            double key=c.ticks+c.remainder+part*c.rate;
            if(!path.isEmpty()&&key<path.lastKey())return null;
            var pose=new Pose(camera.getPosition(),camera.getYRot(),camera.getXRot());
            path.put(key,pose);
            while(path.size()>18000||key-path.firstKey()>Zone.MAX_FRAMES+2)path.pollFirstEntry();
            aim.append(key,pose.yaw,pose.pitch,path.firstKey());
            return null;
        }
        if(path.isEmpty())return null;
        double time=c.reversing()?track.reverse(ticks+(double)part,c.ticks,-c.rate,part):c.stillTime()+c.remainder;
        var a=path.floorEntry(time);
        var b=path.ceilingEntry(time);
        if(a==null)return b.getKey()-time<3?b.getValue():null;
        if(b==null)return time-a.getKey()<=Clock.WAVE+4?a.getValue():null;
        double gap=b.getKey()-a.getKey();
        var left=a.getValue();var right=b.getValue();
        if(gap==0||gap>2.75)return gap>Clock.WAVE+4?null:left;
        float f=(float)((time-a.getKey())/gap);
        if(left.point.distanceToSqr(right.point)>16)return f<.5?left:right;
        var angle=c.reversing()&&gap<=1.5?aim.sample(time):null;
        return new Pose(left.point.lerp(right.point,f),angle!=null?angle.yaw():Mth.rotLerp(f,left.yaw,right.yaw),
            angle!=null?angle.pitch():Mth.lerp(f,left.pitch,right.pitch));
    }
}
