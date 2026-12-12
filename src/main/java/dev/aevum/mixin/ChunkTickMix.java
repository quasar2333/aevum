package dev.aevum.mixin;

import dev.aevum.Zone;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep chunk delivery, entity tracking and undo packets running during a global hold. */
@Mixin(ServerChunkCache.class)
abstract class ChunkTickMix {
    @Shadow @Final private ServerLevel level;
    @Inject(method="tickChunks",at=@At("HEAD"),cancellable=true)
    private void aevum$simulation(CallbackInfo ci){
        var z=Zone.get(level);
        if(z==null||!z.globalHold())return;
        var map=(ChunkMapAccess)level.getChunkSource().chunkMap;
        for(ChunkHolder h:map.aevum$holders()){
            var c=h.getTickingChunk();
            if(c!=null)h.broadcastChanges(c);
        }
        map.aevum$broadcast();
        ci.cancel();
    }
}
