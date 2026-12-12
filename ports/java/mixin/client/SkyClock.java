package dev.aevum.mixin.client;

import dev.aevum.Clock;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class SkyClock {
    @Shadow private int ticks;
    @Unique private long aevum$last=Long.MIN_VALUE;
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aevum$sky(CallbackInfo ci){
        var c=Clock.CLIENT;
        if(c.global()&&c.locked()){
            if(aevum$last!=Long.MIN_VALUE)ticks+=(int)(c.ticks-aevum$last);
            aevum$last=c.ticks;ci.cancel();
        }else aevum$last=Long.MIN_VALUE;
    }
}
