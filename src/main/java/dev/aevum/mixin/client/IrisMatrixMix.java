package dev.aevum.mixin.client;

import dev.aevum.client.LocalPass;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both colors are rendered from this exposure. The previous transform
 * must refer to the previous displayed frame even in the second pass. */
@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.MatrixUniforms$Previous",remap=false)
abstract class IrisMatrixMix {
    @Unique private int aevum$exposure=-1;
    @Unique private Matrix4f aevum$prior;
    @Inject(method="get()Lorg/joml/Matrix4f;",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private void aevum$previous(CallbackInfoReturnable<Matrix4f> ci){
        if(!LocalPass.active())return;
        if(aevum$exposure==LocalPass.exposure()&&aevum$prior!=null){
            ci.setReturnValue(new Matrix4f(aevum$prior));return;
        }
        aevum$exposure=LocalPass.exposure();
        aevum$prior=new Matrix4f(ci.getReturnValue());
    }
}
