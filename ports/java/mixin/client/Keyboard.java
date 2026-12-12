package dev.aevum.mixin.client;
import dev.aevum.client.Dial;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(KeyboardHandler.class)
abstract class Keyboard {
    @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
    private void aevum$key(long window,int key,int scan,int action,int mods,CallbackInfo ci){
        if(action==1&&(mods&15)==0&&Dial.key(key))ci.cancel();
    }
}
