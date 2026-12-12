package dev.aevum.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.aevum.Clock;
import dev.aevum.client.RenderClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=RenderSystem.class,remap=false)
abstract class UniformMix {
    @Inject(method="getShaderGameTime",at=@At("HEAD"),cancellable=true,remap=false)
    private static void aevum$time(CallbackInfoReturnable<Float> ci){
        var c=Clock.CLIENT;
        if(c.locked()&&(c.global()||RenderClock.eye()))
            ci.setReturnValue(Math.floorMod(c.stillTime(),24000L)/24000f);
    }
}
