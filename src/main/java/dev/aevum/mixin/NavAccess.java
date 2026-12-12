package dev.aevum.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PathNavigation.class)
public interface NavAccess {
    @Accessor("path") void aevum$path(Path value);
    @Accessor("targetPos") void aevum$destination(BlockPos value);
    @Accessor("speedModifier") double aevum$speed();
    @Accessor("hasDelayedRecomputation") boolean aevum$recompute();
    @Accessor("hasDelayedRecomputation") void aevum$recompute(boolean value);
    @Accessor("tick") int aevum$age();
    @Accessor("tick") void aevum$age(int value);
    @Accessor("lastStuckCheck") int aevum$last();
    @Accessor("lastStuckCheck") void aevum$last(int value);
}
