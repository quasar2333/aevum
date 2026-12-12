package dev.aevum.mixin.client;

import dev.aevum.client.LocalPass;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.irisshaders.iris.pipeline.IrisRenderingPipeline",remap=false)
abstract class IrisPassMix {
    @Inject(method="beginLevelRendering",at=@At("HEAD"),require=0,remap=false)
    private void aevum$pack(CallbackInfo ci){LocalPass.pulse(this);}
}
