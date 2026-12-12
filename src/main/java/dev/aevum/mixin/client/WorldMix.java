package dev.aevum.mixin.client;

import dev.aevum.Clock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class WorldMix {
    @Unique private boolean aevum$inside;
    @Inject(method="tickTime",at=@At("HEAD"),cancellable=true)
    private void aevum$sky(CallbackInfo ci){if(Clock.CLIENT.global()&&Clock.CLIENT.locked())ci.cancel();}
    @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
    private void aevum$passenger(Entity mount,Entity rider,CallbackInfo ci){
        var c=Clock.CLIENT;
        if(c.includes(rider)&&(c.locked()||c.steps==0))ci.cancel();
    }
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void aevum$advance(Entity e, CallbackInfo ci) {
        Clock clock=Clock.CLIENT;
        if(aevum$inside || !clock.includes(e))return;
        if(clock.locked() || clock.steps==0){
            if(clock.rate==0)e.setOldPosAndRot();
            ci.cancel();return;
        }
        if(clock.steps==1)return;
        ci.cancel();aevum$inside=true;
        try{
            for(int i=0;i<clock.steps && !e.isRemoved() && clock.includes(e);i++)
                ((ClientLevel)(Object)this).tickNonPassenger(e);
        } finally {aevum$inside=false;}
    }
    @Inject(method="doAnimateTick",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"),cancellable=true)
    private void aevum$ambient(int x,int y,int z,int d,RandomSource r,Block b,BlockPos.MutableBlockPos p,CallbackInfo ci){
        if(Clock.CLIENT.skip(p))ci.cancel();
    }
}
