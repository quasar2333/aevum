package dev.aevum.mixin.client;

import dev.aevum.client.EyeHistory;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class ViewMix {
    @Shadow protected abstract void setPosition(double x,double y,double z);
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Inject(method="setup",at=@At("RETURN"))
    private void aevum$eye(CallbackInfo ci){
        var p=EyeHistory.eye((Camera)(Object)this);
        if(p!=null){
            setPosition(p.point().x,p.point().y,p.point().z);
            setRotation(p.yaw(),p.pitch());
        }
    }
}
