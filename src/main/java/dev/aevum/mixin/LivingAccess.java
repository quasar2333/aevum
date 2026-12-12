package dev.aevum.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingAccess {
    @Accessor("dead") void aevum$dead(boolean value);
    @Accessor("lerpSteps") void aevum$lerp(int value);
    @Accessor("lerpHeadSteps") void aevum$headLerp(int value);
    @Accessor("useItemRemaining") void aevum$useTime(int value);
}
