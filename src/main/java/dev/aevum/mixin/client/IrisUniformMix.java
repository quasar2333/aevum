package dev.aevum.mixin.client;

import dev.aevum.client.LocalPass;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.irisshaders.iris.gl.program.ProgramUniforms",remap=false)
abstract class IrisUniformMix {
    @Shadow(remap=false) int lastFrame;
    @Shadow(remap=false) long lastTick;
    @Unique private int aevum$serial=-1;
    // A held shader frameCounter must not hold the camera matrix cache.
    @Inject(method="update",at=@At("HEAD"),require=0,remap=false)
    private void aevum$camera(CallbackInfo ci){
        if(aevum$serial!=LocalPass.serial() && (LocalPass.active()||dev.aevum.client.RenderClock.world())){
            aevum$serial=LocalPass.serial();lastFrame=-1;lastTick=-1;
        }
    }
}
