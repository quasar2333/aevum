package dev.aevum.mixin.client;

import dev.aevum.client.RenderClock;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.SystemTimeUniforms$FrameCounter",remap=false)
abstract class IrisFrameMix {
    @Inject(method="beginFrame",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aevum$once(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
        if(dev.aevum.client.LocalPass.inside())ci.cancel();
    }
    @Inject(method="getAsInt()I",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$counter(CallbackInfoReturnable<Integer> ci){
        ci.setReturnValue(RenderClock.counter(ci.getReturnValueI()));
    }
}
