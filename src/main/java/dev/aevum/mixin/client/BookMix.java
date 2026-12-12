package dev.aevum.mixin.client;

import dev.aevum.client.ClientTime;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(EnchantmentScreen.class)
abstract class BookMix {
    @Inject(method="tickBook",at=@At("HEAD"),cancellable=true)
    private void aevum$tick(CallbackInfo ci){if(ClientTime.frozen())ci.cancel();}
    @ModifyVariable(method="renderBook",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$phase(float t){return ClientTime.frozen()?1f:t;}
    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void aevum$input(CallbackInfoReturnable<Boolean> ci){if(ClientTime.frozen())ci.setReturnValue(false);}
}
