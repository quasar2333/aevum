package dev.aevum.mixin.client;
import dev.aevum.Clock;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(TextureAtlas.class)
abstract class AtlasGate {
    @Inject(method="cycleAnimationFrames",at=@At("HEAD"),cancellable=true)
    private void aevum$hold(CallbackInfo ci){
        var c=Clock.CLIENT;
        if(c.global()&&(c.locked()||c.steps==0))ci.cancel();
    }
}
