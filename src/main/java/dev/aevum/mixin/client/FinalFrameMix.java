package dev.aevum.mixin.client;

import dev.aevum.client.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(GameRenderer.class)
abstract class FinalFrameMix {
    @Inject(method="render",at=@At("HEAD"))
    private void aevum$start(float partial,long nanos,boolean world,CallbackInfo ci){
        if(world)EyeHistory.begin(partial);
    }
    @Inject(method="getFov",at=@At("RETURN"),cancellable=true)
    private void aevum$fov(Camera camera,float part,boolean world,CallbackInfoReturnable<Double> ci){
        if(dev.aevum.Clock.CLIENT.area!=null)ci.setReturnValue(EyeHistory.fov(ci.getReturnValueD(),world));
    }
    @Inject(method="bobHurt",at=@At("HEAD"),cancellable=true)
    private void aevum$startTilt(PoseStack pose,float part,CallbackInfo ci){
        if(EyeHistory.beforeTilt(pose))ci.cancel();
    }
    @Inject(method="bobHurt",at=@At("RETURN"))
    private void aevum$endTilt(PoseStack pose,float part,CallbackInfo ci){EyeHistory.afterTilt(pose);}
    // Keep camera interpolation independent of simulation time. Hook the call
    // boundary, not the local-variable layout of an alternate world renderer.
    @ModifyArg(index=1,method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V"))
    private float aevum$level(PoseStack pose,float partial,long nanos,boolean outline,Camera camera,
                               GameRenderer renderer,LightTexture lights,Matrix4f projection){
        FieldRender.view(pose.last().pose(),projection);
        LocalPass.before(pose,partial,nanos,outline,camera,renderer,lights,projection);
        return RenderClock.world()&&!dev.aevum.Clock.CLIENT.reversing()?1f:partial;
    }
    @Inject(method="render",at=@At("RETURN"))
    private void aevum$finish(float partial,long nanos,boolean world,CallbackInfo ci){
        EyeHistory.finish();
        if(world) Replay.render(partial);
    }
}
