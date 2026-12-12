package dev.aevum.mixin;

import dev.aevum.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Explosion.class)
abstract class BlastMixin {
    @Unique private List<Runnable> aevum$drops;
    // Vanilla combines like drops at an arbitrary block in the blast. Keep
    // field loot associated with the actual source until ordinary item merging.
    @Redirect(method="finalizeExplosion",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;getDrops(Lnet/minecraft/world/level/storage/loot/LootParams$Builder;)Ljava/util/List;"))
    private List<ItemStack> aevum$separate(BlockState state,LootParams.Builder builder){
        var stacks=state.getDrops(builder);
        var w=builder.getLevel();
        var z=Zone.get(w);
        if(z==null||stacks.isEmpty())return stacks;
        var pos=BlockPos.containing(builder.getParameter(LootContextParams.ORIGIN));
        if(!z.area.contains(pos))return stacks;
        if(aevum$drops==null)aevum$drops=new ArrayList<>();
        for(var stack:stacks)aevum$drops.add(()->Boundary.during(pos,()->Block.popResource(w,pos,stack)));
        return List.of();
    }
    @Inject(method="finalizeExplosion",at=@At("RETURN"))
    private void aevum$finish(boolean particles,CallbackInfo ci){
        if(aevum$drops!=null){aevum$drops.forEach(Runnable::run);aevum$drops=null;}
    }
}
