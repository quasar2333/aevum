package dev.aevum.mixin.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LightTexture.class)
public interface LightAccess {
    @Accessor("lightTexture") net.minecraft.client.renderer.texture.DynamicTexture aevum$light();
    @Accessor("lightPixels") NativeImage aevum$lightPixels();
}
