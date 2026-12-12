package dev.aevum.mixin;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerLevel.class)
public interface ServerAccess {
    @Accessor("blockEvents") ObjectLinkedOpenHashSet<BlockEventData> aevum$events();
    @Invoker("doBlockEvent") boolean aevum$fire(BlockEventData event);
}
