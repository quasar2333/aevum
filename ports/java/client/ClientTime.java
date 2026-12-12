package dev.aevum.client;

import dev.aevum.*;
import dev.aevum.api.Visuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvents;

/** Network messages arrive on the client thread. Do not touch the server's Zone. */
public final class ClientTime {
    static final Clock C=Clock.CLIENT;
    static Visuals style=Visuals.FULL;
    static ClientLevel world;
    static int history;
    private static boolean ready;
    public static void start(){
        if(ready)return;
        Network.stateSink=ClientTime::receive;
        Network.poseSink=ClientTime::pose;
        Clock.animations=VisualState::tick;
        ready=true;
    }
    public static void tick(){
        start();
        var mc=Minecraft.getInstance();
        if(world!=mc.level){clear(false);world=mc.level;}
        if(world==null||mc.isPaused())return;
        FieldMotion.tick();EyeHistory.advance();
        if(C.area!=null)C.ticks+=C.advance();
        if(!Dial.held()||mc.screen!=null)Dial.open=false;
    }
    static void clear(boolean fade){
        if(fade&&C.area!=null&&style.visible())FieldMotion.retire(C.area,C.rate);else FieldMotion.clear();
        C.area=null;C.steps=1;C.wave=-1;C.free=null;C.rate=1;C.remainder=0;history=0;
        ParticleMemory.clear();VisualState.clear();EyeHistory.clear();Dial.open=false;
    }
    static void receive(Network.State s){
        var mc=Minecraft.getInstance();
        if(mc.level==null||!mc.level.dimension().location().equals(s.dim()))return;
        if(world!=mc.level){clear(false);world=mc.level;}
        if(s.radius()==0){clear(true);return;}
        var area=new Sphere(s.center(),s.radius());
        boolean fresh=C.area==null||!C.area.center().equals(area.center())||C.area.radius()!=s.radius();
        if(fresh||s.history()==0&&history>0&&s.rate()>0){VisualState.clear();ParticleMemory.clear();EyeHistory.clear();}
        style=s.visuals();
        if(fresh||C.rate!=s.rate()){
            FieldMotion.change(fresh,C.rate,s.rate(),s.wave());
            if(mc.player!=null&&style.sound())mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME,.45f,s.rate()<0?.7f:s.rate()==0?.52f:1.3f);
        }
        if(C.reversing()&&s.rate()>=0){VisualState.branch(s.time());EyeHistory.branch(s.time());}
        C.area=area.at(s.wave());C.wave=s.wave();C.rate=s.rate();C.ticks=s.time();C.remainder=s.partial();
        C.free=s.free();history=s.history();
        if(C.locked())C.steps=0;
    }
    public static boolean frozen(){
        var p=Minecraft.getInstance().player;
        return p!=null&&C.locked()&&C.includes(p);
    }
    static void pose(Network.Pose p){
        var mc=Minecraft.getInstance();
        if(world==null||world!=mc.level)return;
        Entity e=world.getEntity(p.id());
        if(e==null||C.observer(e))return;
        double x=e.getX(),y=e.getY(),z=e.getZ();
        float yaw=e.getYRot(),pitch=e.getXRot();
        e.setPos(p.x(),p.y(),p.z());e.setYRot(p.yaw());e.setXRot(p.pitch());e.setOldPosAndRot();e.tickCount=p.age();
        if(C.reversing()&&e.distanceToSqr(x,y,z)<64){
            e.xo=e.xOld=x;e.yo=e.yOld=y;e.zo=e.zOld=z;e.xRotO=pitch;
            e.yRotO=p.yaw()+net.minecraft.util.Mth.wrapDegrees(yaw-p.yaw());
        }
        p.motion().apply(e);
        if(e instanceof dev.aevum.mixin.client.ItemAccess item)item.aevum$itemAge(p.itemAge());
        if(e instanceof LivingEntity l){
            l.yHeadRotO=C.reversing()?l.yHeadRot:p.head();l.yHeadRot=p.head();
            l.yBodyRotO=C.reversing()?l.yBodyRot:p.body();l.yBodyRot=p.body();
            l.oAttackAnim=l.attackAnim=p.swing();l.hurtTime=p.hurt();l.deathTime=p.death();
        }
    }
}
