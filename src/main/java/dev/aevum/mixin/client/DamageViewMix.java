package dev.aevum.mixin.client;

import dev.aevum.client.EyeHistory;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class DamageViewMix {
    @Inject(method="handleDamageEvent",at=@At("HEAD"))
    private void aevum$source(DamageSource source,CallbackInfo ci){
        EyeHistory.damage((LivingEntity)(Object)this,source);
    }
}
