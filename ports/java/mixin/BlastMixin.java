package dev.aevum.mixin;

import dev.aevum.*;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

/** Keep loot at its position of origin before the vanilla stack collector coalesces it. */
@Mixin(ServerExplosion.class)
abstract class BlastMixin {
    @Redirect(method="interactWithBlocks",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;onExplosionHit(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;Ljava/util/function/BiConsumer;)V"))
    private void aevum$drops(BlockState state, ServerLevel level, BlockPos pos, Explosion boom,
                              BiConsumer<ItemStack,BlockPos> drops){
        var z=Zone.get(level);
        if(z==null||!z.area.contains(pos))state.onExplosionHit(level,pos,boom,drops);
        else if(!z.clock.locked()||!z.clock.area.contains(pos))
            Boundary.during(pos,()->state.onExplosionHit(level,pos,boom,
                (stack,at)->Block.popResource(level,at,stack)));
    }
}
