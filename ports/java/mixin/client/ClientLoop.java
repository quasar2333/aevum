package dev.aevum.mixin.client;
import dev.aevum.client.*;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Minecraft.class)
abstract class ClientLoop {
    @Unique private boolean aevum$usingDial;
    @Inject(method="tick",at=@At("HEAD"))
    private void aevum$tick(CallbackInfo ci){
        if(!Minecraft.getInstance().options.keyUse.isDown())aevum$usingDial=false;
        ClientTime.tick();
    }
    @Inject(method="startUseItem",at=@At("HEAD"),cancellable=true)
    private void aevum$use(CallbackInfo ci){
        if(aevum$usingDial||Dial.toggle()){
            aevum$usingDial=true;
            ci.cancel();
        }else if(ClientTime.frozen())ci.cancel();
    }
}
