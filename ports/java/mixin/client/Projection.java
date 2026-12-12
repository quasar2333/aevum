package dev.aevum.mixin.client;
import dev.aevum.client.Dial;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
abstract class Projection {
    @Inject(method="render",at=@At("RETURN"))
    private void aevum$display(CallbackInfo ci){Dial.finish();}
}
