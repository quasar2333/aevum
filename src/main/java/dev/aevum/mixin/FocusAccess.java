package dev.aevum.mixin;

import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mob.class)
public interface FocusAccess {
    @Accessor("target") void aevum$target(LivingEntity value);
}
