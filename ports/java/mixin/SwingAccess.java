package dev.aevum.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.SwingState.class)
public interface SwingAccess {
    @Accessor("ticks") int aevum$age();
    @Accessor("ticks") void aevum$age(int value);
    @Accessor("currentSwing") void aevum$current(LivingEntity.SwingDescription value);
    @Accessor("oldAnimation") void aevum$old(float value);
    @Accessor("animation") void aevum$value(float value);
}
