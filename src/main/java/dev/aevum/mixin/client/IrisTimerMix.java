package dev.aevum.mixin.client;

import dev.aevum.client.RenderClock;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer",remap=false)
abstract class IrisTimerMix {
    @Inject(method="beginFrame",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aevum$once(long nanos,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(dev.aevum.client.LocalPass.inside())ci.cancel();
    }
    @Inject(method="getFrameTimeCounter()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$counter(CallbackInfoReturnable<Float> ci){
        ci.setReturnValue(RenderClock.iris(ci.getReturnValueF()));
    }
    @Inject(method="getLastFrameTime()F",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$delta(CallbackInfoReturnable<Float> ci){
        var clock=dev.aevum.Clock.CLIENT;
        if(clock.global()||dev.aevum.client.LocalPass.inside())ci.setReturnValue(clock.locked()?0f:ci.getReturnValueF()*clock.rate);
    }
}
