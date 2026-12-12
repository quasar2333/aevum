package dev.aevum.mixin.client;

import dev.aevum.client.RenderClock;
import net.minecraft.client.renderer.RenderStateShard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(RenderStateShard.class)
abstract class GlintMix {
    @Redirect(method="setupGlintTexturing",at=@At(value="INVOKE",target="Lnet/minecraft/Util;getMillis()J"))
    private static long aevum$glint(){return RenderClock.glint();}
}
