package dev.aevum.mixin;

import dev.aevum.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class ChunkMixin {
    @Inject(method="setBlockState",at=@At("HEAD"),cancellable=true)
    private void aevum$before(BlockPos p, BlockState next, boolean moving, CallbackInfoReturnable<BlockState> cb) {
        LevelChunk c=(LevelChunk)(Object)this;
        Level w=c.getLevel();
        if(w.isClientSide || !w.getServer().isSameThread()) return;
        Zone z=Zone.get(w);
        if(z==null || Zone.restoring(w))return;
        if(c.getBlockState(p)!=next)Boundary.changed(w,p);
        if(!z.area.contains(p))return;
        if(z.clock.locked()&&z.clock.area.contains(p)) {cb.setReturnValue(null);return;}
        BlockState old=c.getBlockState(p);
        if(old!=next) z.changed(p,old);
    }
    @Redirect(method="setBlockState",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;onRemove(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"))
    private void aevum$remove(BlockState state,Level w,BlockPos p,BlockState next,boolean moving) {
        if(Zone.get(w)==null)state.onRemove(w,p,next,moving);
        else if(!Zone.restoring(w))Boundary.during(p,()->state.onRemove(w,p,next,moving));
    }
    @Redirect(method="setBlockState",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;onPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"))
    private void aevum$place(BlockState state,Level w,BlockPos p,BlockState old,boolean moving) {
        if(Zone.get(w)==null)state.onPlace(w,p,old,moving);
        else if(!Zone.restoring(w))Boundary.during(p,()->state.onPlace(w,p,old,moving));
    }
}
