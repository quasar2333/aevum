package dev.aevum.mixin;

import dev.aevum.*;
import net.minecraft.server.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerFunctionManager.class)
abstract class FunctionsMix {
    @Shadow @Final private MinecraftServer server;
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aevum$serverTick(CallbackInfo ci){
        var z=Zone.get(server.overworld());
        if(z!=null && z.area.radius()==Sphere.ALL && z.clock.locked())ci.cancel();
    }
}
