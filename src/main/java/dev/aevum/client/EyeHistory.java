package dev.aevum.client;

import dev.aevum.*;
import dev.aevum.mixin.client.HandsAccess;
import java.util.*;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;

/** Full resolution, view independent replay of the local camera. Network
 * position corrections still reach the player. Only rendering reads the spline.
 * A teleport, a new subject or an absent interval is a cut, never a fly-through. */
public final class EyeHistory {
    private static final Clock c=Clock.CLIENT;
    private static final NavigableMap<Double,Pose> samples=new TreeMap<>();
    private static final Matrix3f before=new Matrix3f();
    private static final Quaternionf impact=new Quaternionf();
    private static boolean reading;
    private static final boolean vanillaFire=Boolean.getBoolean("aevum.fireTilt");
    private static boolean burningHit;
    private static boolean breathHit;
    private static boolean isBreath(net.minecraft.world.damagesource.DamageSource source){
        if(source.is(net.minecraft.world.damagesource.DamageTypes.DRAGON_BREATH))return true;
        if(source.getDirectEntity() instanceof net.minecraft.world.entity.AreaEffectCloud cloud){
            return cloud.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH
                ||source.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon;
        }
        return source.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
            &&source.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon;
    }
    static boolean breathMuted(){return breathHit&&fireTiltMuted();}
    /** Classify the incoming damage, never the player's burning flag. A hit
     * or explosion while burning still has its normal camera impulse. */
    public static void damage(Entity target,net.minecraft.world.damagesource.DamageSource source){
        if(target==Minecraft.getInstance().player){
            breathHit=isBreath(source)&&!Boolean.getBoolean("aevum.breathTilt");
            burningHit=breathHit||(!vanillaFire&&source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE));
        }
    }
    static boolean fireTiltMuted(){
        var p=Minecraft.getInstance().player;
        return p!=null&&p.isAlive()&&p.hurtTime>0&&burningHit;
    }
    public static boolean subject(){
        if(c.area==null)return false;
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.getCameraEntity()==mc.player&&mc.options.getCameraType().isFirstPerson()&&c.includes(mc.player);
    }
    /** The damage roll is a function of hurtTime - partial. Letting partial
     * cycle under a static hurtTime creates a 20 Hz sawtooth in both passes.
     * Record the actual rendered rotation, including the user's tilt scale. */
    public static boolean beforeTilt(PoseStack pose){
        reading=false;
        if(!subject())return false;
        if(c.locked()){
            pose.mulPose(view!=null?view.tilt:impact);
            return true;
        }
        if(Minecraft.getInstance().player.hurtTime<=0)burningHit=false;
        if(fireTiltMuted()){
            impact.identity();
            return true;
        }
        before.set(pose.last().normal()).invert();reading=true;
        return false;
    }
    public static void afterTilt(PoseStack pose){
        if(!reading)return;
        reading=false;
        before.mul(pose.last().normal()).getNormalizedRotation(impact).normalize();
        if(!impact.isFinite())impact.identity();
    }
    private static double cursor,worldFov=70;
    private static long ticks;
    private static final ViewTrack timeline=new ViewTrack();
    private static final ViewTrack.Aim aim=new ViewTrack.Aim();
    static void advance(){ticks++;}
    private static Pose view;
    private static Restore backup;
    private static final int MAX=18000;
    private static ItemStack main=ItemStack.EMPTY,off=ItemStack.EMPTY;
    private static HandsAccess hands(){return (HandsAccess)Minecraft.getInstance().gameRenderer.itemInHandRenderer;}
    public record Pose(double x,double y,double z,float yaw,float pitch,double fov,
        float walk,float bob,float yawLag,float pitchLag,float swing,float left,float right,
        InteractionHand arm,ItemStack a,ItemStack b,Quaternionf tilt,boolean fire){
        Pose turn(ViewTrack.Aim.Angles r){
            float dy=Mth.wrapDegrees(r.yaw()-yaw),dp=r.pitch()-pitch;
            if(Math.abs(dy)>10||Math.abs(dp)>10)return this;
            return new Pose(x,y,z,yaw+dy,pitch+dp,fov,walk,bob,yawLag+dy,pitchLag+dp,
                swing,left,right,arm,a,b,tilt,fire);
        }
        Pose blend(Pose next,float f){
            if(f<=0)return this;
            var discrete=f<.5f?this:next;
            double dx=next.x-x,dy=next.y-y,dz=next.z-z;
            if(dx*dx+dy*dy+dz*dz>16)return discrete;
            float action=Math.abs(swing-next.swing)>.6f?discrete.swing:Mth.lerp(f,swing,next.swing);
            return new Pose(x+f*dx,y+f*dy,z+f*dz,Mth.rotLerp(f,yaw,next.yaw),Mth.lerp(f,pitch,next.pitch),
                fov+(next.fov-fov)*f,Mth.lerp(f,walk,next.walk),Mth.lerp(f,bob,next.bob),
                Mth.rotLerp(f,yawLag,next.yawLag),Mth.lerp(f,pitchLag,next.pitchLag),
                action,Mth.lerp(f,left,next.left),Mth.lerp(f,right,next.right),discrete.arm,discrete.a,discrete.b,new Quaternionf(tilt).slerp(next.tilt,f),discrete.fire);
        }
    }
    private record Restore(LocalPlayer p,HandsAccess h,float walk,float prevWalk,float bob,float prevBob,
        float xb,float oxb,float yb,float oyb,float swing,float oldSwing,InteractionHand arm,
        float l,float ol,float r,float or,ItemStack a,ItemStack b){
        Restore(LocalPlayer p,HandsAccess h){
            this(p,h,p.walkDist,p.walkDistO,p.bob,p.oBob,p.xBob,p.xBobO,p.yBob,p.yBobO,
                p.attackAnim,p.oAttackAnim,p.swingingArm,h.aevum$main(),h.aevum$oldMain(),h.aevum$off(),h.aevum$oldOff(),
                h.aevum$leftItem(),h.aevum$rightItem());
        }
        void apply(Pose v,float part){
            p.walkDist=p.walkDistO=v.walk;p.bob=p.oBob=v.bob;
            p.yBob=p.yBobO=p.getViewYRot(part)-v.yawLag;
            p.xBob=p.xBobO=p.getViewXRot(part)-v.pitchLag;
            p.attackAnim=p.oAttackAnim=v.swing;p.swingingArm=v.arm;
            h.aevum$main(v.left);h.aevum$oldMain(v.left);h.aevum$off(v.right);h.aevum$oldOff(v.right);
            h.aevum$leftItem(v.a);h.aevum$rightItem(v.b);
        }
        void close(){
            p.walkDist=walk;p.walkDistO=prevWalk;p.bob=bob;p.oBob=prevBob;
            p.xBob=xb;p.xBobO=oxb;p.yBob=yb;p.yBobO=oyb;
            p.attackAnim=swing;p.oAttackAnim=oldSwing;p.swingingArm=arm;
            h.aevum$main(l);h.aevum$oldMain(ol);h.aevum$off(r);h.aevum$oldOff(or);
            h.aevum$leftItem(a);h.aevum$rightItem(b);
        }
    }
    static void clear(){
        finish();impact.identity();burningHit=false;reading=false;samples.clear();timeline.reset();aim.clear();ticks=0;
        main=off=ItemStack.EMPTY;
    }
    static void branch(long t){
        samples.tailMap((double)t,false).clear();timeline.reset();aim.truncate(t);
        burningHit=!samples.isEmpty()&&samples.lastEntry().getValue().fire;
        main=off=ItemStack.EMPTY;
    }
    public static void finish(){
        if(backup!=null){backup.close();backup=null;}
        view=null;
    }
    public static double fov(double current,boolean world){
        if(!world)return current;
        worldFov=current;
        return view!=null?view.fov:current;
    }
    /** A bounded, monotone local playhead absorbs a late packet without
     * alternately displaying the live and previous cameras. */
    public static void begin(float partial){
        FieldMotion.sample(partial);
        if(backup!=null||view!=null)finish();
        if(c.area==null)return;
        if(c.reversing()){
            cursor=timeline.reverse(ticks+(double)partial,c.ticks,-c.rate,partial);
        }else{timeline.reset();cursor=c.stillTime()+c.remainder+partial*c.rate;}
        if(!c.locked()||samples.isEmpty())return;
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||!mc.options.getCameraType().isFirstPerson()||p!=mc.getCameraEntity()||!c.includes(p))return;
        var a=samples.floorEntry(cursor);var b=samples.ceilingEntry(cursor);
        if(a==null)a=b;if(b==null)b=a;
        if(a==null)return;
        double width=b.getKey()-a.getKey();
        if(width>2.75 || Math.min(Math.abs(cursor-a.getKey()),Math.abs(cursor-b.getKey()))>2.75){
            // A frozen interval carries one held pose, not alternating samples.
            if(width>0&&width<=Clock.WAVE+4)view=a.getValue();
            else return;
        }else view=width==0?a.getValue():a.getValue().blend(b.getValue(),(float)((cursor-a.getKey())/width));
        if(c.reversing()&&width<=1.5){
            var rotation=aim.sample(cursor);
            if(rotation!=null)view=view.turn(rotation);
        }
        backup=new Restore(p,hands());
        backup.apply(view,partial);
    }
    static double cursor(){return cursor;}
    /** Fraction from the most recently displayed state to the restored one.
     * A delayed state packet cannot restart the same interval on every tick. */
    public static float progress(){
        return c.reversing()?Mth.clamp((float)(1-(cursor-c.ticks)/-c.rate),0,1):1;
    }
    static int count(){return samples.size();}
    static boolean playing(){return view!=null;}
    public static Pose eye(Camera cam,Entity entity,float pt){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(c.area==null||cam!=mc.gameRenderer.getMainCamera()||p==null||entity!=p||!c.includes(p))return null;
        if(c.locked())return view;
        if(mc.isPaused()||mc.getOverlay()!=null)return null;
        var pos=cam.getPosition();
        var h=hands();
        if(!ItemStack.matches(main,h.aevum$leftItem()))main=h.aevum$leftItem().copy();
        if(!ItemStack.matches(off,h.aevum$rightItem()))off=h.aevum$rightItem().copy();
        double key=c.ticks+c.remainder+pt*c.rate;
        if(!samples.isEmpty()&&key<samples.lastKey()&&samples.lastKey()-key<2)return null;
        samples.put(key,new Pose(pos.x,pos.y,pos.z,cam.getYRot(),cam.getXRot(),worldFov,
            p.walkDist+(p.walkDist-p.walkDistO)*pt,Mth.lerp(pt,p.oBob,p.bob),
            Mth.wrapDegrees(p.getViewYRot(pt)-Mth.lerp(pt,p.yBobO,p.yBob)),
            p.getViewXRot(pt)-Mth.lerp(pt,p.xBobO,p.xBob),p.getAttackAnim(pt),
            Mth.lerp(pt,h.aevum$oldMain(),h.aevum$main()),Mth.lerp(pt,h.aevum$oldOff(),h.aevum$off()),
            p.swingingArm,main,off,new Quaternionf(impact),fireTiltMuted()));
        while(samples.size()>MAX||key-samples.firstKey()>Zone.MAX_FRAMES+2)samples.pollFirstEntry();
        aim.append(key,cam.getYRot(),cam.getXRot(),samples.firstKey());
        return null;
    }
}
