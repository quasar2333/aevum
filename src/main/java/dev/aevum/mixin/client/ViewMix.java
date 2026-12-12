package dev.aevum.mixin.client;

import dev.aevum.client.EyeHistory;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Camera.class)
abstract class ViewMix {
    @Shadow protected abstract void setPosition(double x,double y,double z);
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Inject(method="setup",at=@At("RETURN"))
    private void aevum$eye(BlockGetter w,Entity entity,boolean third,boolean mirrored,float partial,CallbackInfo ci){
        if(third)return;
        var pose=EyeHistory.eye((Camera)(Object)this,entity,partial);
        if(pose!=null){
            setPosition(pose.x(),pose.y(),pose.z());
            setRotation(pose.yaw(),pose.pitch());
        }
    }
}
