package dev.aevum.mixin.client;

import dev.aevum.client.ClientTime;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
abstract class AtlasMix {
    @Inject(method="cycleAnimationFrames",at=@At("HEAD"),cancellable=true)
    private void aevum$time(CallbackInfo ci) {
        var c=dev.aevum.Clock.CLIENT;
        if(c.global()&&!c.reversing()&&(c.locked()||c.steps==0)){ci.cancel();return;}
        dev.aevum.client.AtlasClock.block=((TextureAtlas)(Object)this).location().equals(InventoryMenu.BLOCK_ATLAS);
        if(dev.aevum.client.AtlasClock.block)ClientTime.atlasTime=c.global()?c.ticks+ClientTime.atlasOffset:ClientTime.atlasTime+1;
    }
    @Inject(method="cycleAnimationFrames",at=@At("RETURN"))
    private void aevum$end(CallbackInfo ci){dev.aevum.client.AtlasClock.block=false;}
}
