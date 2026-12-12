package dev.aevum.mixin.client;
import dev.aevum.Aevum;
import dev.aevum.client.Glass;
import net.minecraft.client.renderer.item.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemModelResolver.class)
abstract class CrystalKey {
    @Inject(method="updateForTopItem",at=@At("RETURN"))
    private void aevum$glass(ItemStackRenderState state,ItemStack item,ItemDisplayContext mode,Level level,
                              LivingEntity owner,int seed,CallbackInfo ci){
        if(item.is(Aevum.DIAL.get()))((Glass.Key)(Object)state).aevum$crystal(mode);
    }
}
