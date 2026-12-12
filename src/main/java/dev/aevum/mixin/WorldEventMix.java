package dev.aevum.mixin;

import dev.aevum.Zone;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vibration listeners and sided world events can be triggered without
 * passing through a block or entity ticker. Drop new inputs during a hold. */
@Mixin(ServerLevel.class)
abstract class WorldEventMix {
    @Unique private boolean aevum$sealed(BlockPos p){
        var z=Zone.get((ServerLevel)(Object)this);
        return z!=null&&z.clock.locked()&&z.clock.area.contains(p);
    }
    @Inject(method="gameEvent",at=@At("HEAD"),cancellable=true)
    private void aevum$game(GameEvent event,Vec3 pos,GameEvent.Context ctx,CallbackInfo ci){
        if(aevum$sealed(BlockPos.containing(pos)))ci.cancel();
    }
    @Inject(method="levelEvent",at=@At("HEAD"),cancellable=true)
    private void aevum$level(Player p,int event,BlockPos pos,int data,CallbackInfo ci){
        if(aevum$sealed(pos))ci.cancel();
    }
    @Inject(method="globalLevelEvent",at=@At("HEAD"),cancellable=true)
    private void aevum$wide(int event,BlockPos pos,int data,CallbackInfo ci){
        if(aevum$sealed(pos))ci.cancel();
    }
}
