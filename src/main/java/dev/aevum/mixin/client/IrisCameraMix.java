package dev.aevum.mixin.client;

import dev.aevum.client.LocalPass;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.CameraUniforms$CameraPositionTracker",remap=false)
abstract class IrisCameraMix {
    @Unique private int aevum$exposure=-1;
    @Inject(method="update",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void aevum$once(CallbackInfo ci){
        if(!LocalPass.active())return;
        if(aevum$exposure==LocalPass.exposure())ci.cancel();
        else aevum$exposure=LocalPass.exposure();
    }
}
