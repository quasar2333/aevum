package dev.aevum.mixin.client;

import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TextureSheetParticle.class)
public interface SheetAccess {
    @Accessor("sprite") TextureAtlasSprite aevum$sprite();
    @Accessor("sprite") void aevum$sprite(TextureAtlasSprite sprite);
}
