package dev.aevum.mixin;
import net.minecraft.world.entity.WalkAnimationState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WalkAnimationState.class)
public interface WalkAccess {
    @Accessor("speedOld") void aevum$old(float f);
    @Accessor("speed") void aevum$speed(float f);
    @Accessor("position") void aevum$position(float f);
}
