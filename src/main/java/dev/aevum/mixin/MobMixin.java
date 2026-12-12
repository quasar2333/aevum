package dev.aevum.mixin;

import dev.aevum.Clock;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class MobMixin {
    @Inject(method="checkDespawn",at=@At("HEAD"),cancellable=true)
    private void aevum$skip(CallbackInfo ci) {
        Mob e=(Mob)(Object)this;
        Clock c=Clock.get(e.level());
        if(c!=null && (c.locked()||c.steps==0) && c.includes(e)) ci.cancel();
    }
}
