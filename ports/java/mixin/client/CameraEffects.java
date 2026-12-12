package dev.aevum.mixin.client;
import dev.aevum.client.*;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
abstract class CameraEffects {
    @Inject(method="bobHurt",at=@At("HEAD"),cancellable=true)
    private void aevum$steady(CallbackInfo ci){if(EyeHistory.holdTilt())ci.cancel();}
    @Inject(method="bobView",at=@At("HEAD"),cancellable=true)
    private void aevum$walk(CallbackInfo ci){if(ClientTime.frozen())ci.cancel();}
    @Inject(method="renderLevel",at=@At("RETURN"))
    private void aevum$render(CallbackInfo ci){LocalPass.endEye();Dial.renderHand();}
}
