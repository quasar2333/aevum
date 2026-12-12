package dev.aevum.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.aevum.client.Terrain;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Vanilla draws the fire again after the world pass. Select the local
 * atlas here as well, without cancelling another mod's overlay event. */
@Mixin(ScreenEffectRenderer.class)
abstract class OverlayMix {
    @Redirect(method="renderFire",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V",remap=false))
    private static void aevum$clock(int slot,ResourceLocation original){
        if(!Terrain.overlay(slot,ModelBakery.FIRE_1.sprite()))RenderSystem.setShaderTexture(slot,original);
    }
}
