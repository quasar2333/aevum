package dev.aevum.mixin;

import dev.aevum.Zone;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only an overworld-wide field can own the server's shared data-pack clocks.
 * Honour per-clock pause and fractional rate inside the original implementation. */
@Mixin(ServerClockManager.class)
abstract class WorldClocks {
    @Shadow private MinecraftServer server;
    @Unique private boolean aevum$extra;
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aevum$step(CallbackInfo ci){
        if(aevum$extra||server==null||server.overworld()==null)return;
        var z=Zone.get(server.overworld());
        if(z==null||!z.area.global())return;
        if(z.clock.locked() || z.clock.steps==0){ci.cancel();return;}
        aevum$extra=true;
        try{
            for(int i=1;i<z.clock.steps;i++)((ServerClockManager)(Object)this).tick();
        }finally{aevum$extra=false;}
    }
}
