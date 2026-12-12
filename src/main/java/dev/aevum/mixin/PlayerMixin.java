package dev.aevum.mixin;

import dev.aevum.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class PlayerMixin {
    @Inject(method="doTick",at=@At("HEAD"),cancellable=true)
    private void aevum$skip(CallbackInfo ci) {
        ServerPlayer p=(ServerPlayer)(Object)this;
        Clock c=Clock.get(p.level());
        if(c!=null && c.includes(p) && (c.locked()||c.steps==0)) ci.cancel();
    }
}
