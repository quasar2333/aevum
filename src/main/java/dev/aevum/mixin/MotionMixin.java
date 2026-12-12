package dev.aevum.mixin;

import dev.aevum.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class MotionMixin {
    @Unique private boolean aevum$clamping;
    @Inject(method="setPos(DDD)V",at=@At("HEAD"),cancellable=true)
    private void aevum$contact(double x,double y,double z,CallbackInfo ci){
        Entity e=(Entity)(Object)this;
        if(aevum$clamping || !e.isAddedToWorld() || e.level()==null || e.level().isClientSide)return;
        Zone field=Zone.get(e.level());
        if(field==null || !field.clock.locked() || Zone.restoring(e.level()) ||
            field.clock.observer(e))return;
        if(field.clock.area.contains(e)) {ci.cancel();return;}
        Vec3 stop=Boundary.entry(field.clock.area,e.position(),new Vec3(x,y,z));
        if(stop==null)return;
        ci.cancel();aevum$clamping=true;
        try{e.setPos(stop.x,stop.y,stop.z);}finally{aevum$clamping=false;}
    }
    @Inject(method="setPosRaw",at=@At("HEAD"))
    private void aevum$track(double x,double y,double z,CallbackInfo ci){
        Entity e=(Entity)(Object)this;
        if(e.isAddedToWorld() && !e.level().isClientSide)Boundary.crossing(e,x,y,z);
    }
    @Inject(method="move",at=@At("HEAD"),cancellable=true)
    private void aevum$move(MoverType type,Vec3 motion,CallbackInfo ci){
        Entity e=(Entity)(Object)this;
        var c=Clock.get(e.level());
        if(c!=null && c.locked() && c.includes(e) && !Zone.restoring(e.level()))ci.cancel();
    }
}
