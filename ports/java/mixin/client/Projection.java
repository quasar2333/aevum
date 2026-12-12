package dev.aevum.mixin.client;
import dev.aevum.client.Dial;
import net.minecraft.client.gui.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Gui.class)
abstract class Projection {
    @Inject(method="render",at=@At("RETURN"))
    private void aevum$dial(GuiGraphics g,net.minecraft.client.DeltaTracker dt,CallbackInfo ci){Dial.draw(g);}
}
