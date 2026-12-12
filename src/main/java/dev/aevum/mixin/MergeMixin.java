package dev.aevum.mixin;

import dev.aevum.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
abstract class MergeMixin {
    @Inject(method="merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),cancellable=true)
    private static void aevum$merge(ItemEntity a,ItemStack left,ItemEntity b,ItemStack right,CallbackInfo ci){
        var z=Zone.get(a.level());
        if(z==null)return;
        boolean inside=z.area.contains(a);
        if(inside!=z.area.contains(b) || z.clock.locked() && (z.clock.includes(a)||z.clock.includes(b))){ci.cancel();return;}
        if(inside)Boundary.bond(a,b);
    }
}
