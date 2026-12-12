package dev.aevum.mixin.client;
import dev.aevum.client.Dial;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MouseHandler.class)
abstract class MouseMix {
    @Inject(method="onPress",at=@At("HEAD"),cancellable=true)
    private void aevum$press(long window,int button,int action,int modifiers,CallbackInfo ci){
        if(Dial.button(button,action))ci.cancel();
    }
    @Inject(method="onScroll",at=@At("HEAD"),cancellable=true)
    private void aevum$scroll(long window,double x,double y,CallbackInfo ci){
        if(Dial.scroll(y))ci.cancel();
    }
}
