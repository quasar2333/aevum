package dev.aevum.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aevum.client.ModelHistory;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class ImmediateModel {
    @Inject(method="render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"))
    private void aevum$begin(Entity e,double x,double y,double z,float t,PoseStack stack,MultiBufferSource out,int light,CallbackInfo ci){ModelHistory.begin(e);}
    @Inject(method="render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("RETURN"))
    private void aevum$end(CallbackInfo ci){ModelHistory.end();}
}
