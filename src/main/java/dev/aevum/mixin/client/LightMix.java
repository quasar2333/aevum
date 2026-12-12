package dev.aevum.mixin.client;

import dev.aevum.client.RenderClock;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
abstract class LightMix {
    @Inject(method="turnOnLightLayer",at=@At("RETURN"))
    private void aevum$bind(CallbackInfo ci){dev.aevum.client.Terrain.bindLocalLight();}
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aevum$flicker(CallbackInfo ci){if(RenderClock.world())ci.cancel();}
}
