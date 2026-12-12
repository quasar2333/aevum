package dev.aevum.mixin.client;

import dev.aevum.Clock;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** LevelTimeAccess.dayTime() reads LevelData directly for sky angle and shadows. */
@Mixin(ClientLevel.ClientLevelData.class)
abstract class SolarMix {
    @Inject(method="getDayTime",at=@At("HEAD"),cancellable=true)
    private void aevum$day(CallbackInfoReturnable<Long> cb){
        if(Clock.viewThread==Thread.currentThread())cb.setReturnValue(Clock.viewDay);
    }
}
