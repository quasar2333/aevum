package dev.aevum.mixin.client;
import dev.aevum.client.SpriteTrack;
import net.minecraft.client.renderer.texture.SpriteTicker;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(targets="net.minecraft.client.renderer.texture.SpriteContents$AnimatedTexture")
abstract class AnimationLength {
    @Shadow @Final private java.util.List<?> frames;
    @Inject(method="createTicker",at=@At("RETURN"))
    private void aevum$count(CallbackInfoReturnable<SpriteTicker> ci){
        if(ci.getReturnValue() instanceof SpriteTrack.Sprite s)s.aevum$length(frames.size());
    }
}
