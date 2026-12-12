package dev.aevum.mixin.client;

import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SingleQuadParticle.class)
public interface QuadAccess {
    @Accessor("quadSize") float aevum$size();
    @Accessor("quadSize") void aevum$size(float value);
}
