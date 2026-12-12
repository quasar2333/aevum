package dev.aevum.mixin.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.aevum.client.ModelHistory;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelFeatureRenderer.class)
abstract class DeferredModel {
    @Inject(method="renderModel",at=@At("HEAD"))
    private void aevum$begin(SubmitNodeStorage.ModelSubmit<?> submit,RenderType type,VertexConsumer sink,
                             OutlineBufferSource outline,MultiBufferSource.BufferSource out,CallbackInfo ci){
        ModelHistory.submit(submit.state());
    }
    @Inject(method="renderModel",at=@At("RETURN"))
    private void aevum$end(CallbackInfo ci){ModelHistory.end();}
}
