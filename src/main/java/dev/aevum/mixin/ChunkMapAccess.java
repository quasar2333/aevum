package dev.aevum.mixin;

import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkMap.class)
public interface ChunkMapAccess {
    @Invoker("getChunks") Iterable<ChunkHolder> aevum$holders();
    @Invoker("tick") void aevum$broadcast();
}
