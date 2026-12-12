package dev.aevum.mixin.client;

import dev.aevum.Clock;
import dev.aevum.client.RenderClock;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMix {
    @Inject(method="updateVignetteBrightness",at=@At("HEAD"),cancellable=true)
    private void aevum$exposure(Entity eye,CallbackInfo ci){
        if(Clock.CLIENT.locked()&&RenderClock.eye())ci.cancel();
    }
}
