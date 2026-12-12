package dev.aevum.mixin.client;

import dev.aevum.client.ModelHistory;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.class)
abstract class ModelPartMix {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",at=@At("HEAD"))
    private void aevum$part(CallbackInfo ci){ModelHistory.part((ModelPart)(Object)this);}
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",at=@At("RETURN"))
    private void aevum$done(CallbackInfo ci){ModelHistory.done((ModelPart)(Object)this);}
}
