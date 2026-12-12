package dev.aevum.mixin.client;
import dev.aevum.client.LocalPass;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(TextureAtlas.class)
abstract class AtlasGate {
    @Inject(method="cycleAnimationFrames",at=@At("HEAD"))
    private void aevum$track(CallbackInfo ci){LocalPass.track((TextureAtlas)(Object)this);}
}
