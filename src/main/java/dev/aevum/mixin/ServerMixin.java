package dev.aevum.mixin;

import dev.aevum.*;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerMixin {
    @Inject(method="tick",at=@At("HEAD"))
    private void aevum$begin(BooleanSupplier budget, CallbackInfo ci) {
        var w=(ServerLevel)(Object)this;
        Zone z=Zone.get(w);
        if(z==null) return;
        try { z.begin(); }
        catch(RuntimeException ex) {
            Aevum.LOG.error("Aevum suspended a field after a simulation error",ex);
            z.hint("时域运行异常，已解除。请查看 latest.log");
            Zone.clear(w);
        }
    }
    @Inject(method="advanceWeatherCycle",at=@At("HEAD"),cancellable=true)
    private void aevum$weather(CallbackInfo ci){
        Zone z=Zone.get((ServerLevel)(Object)this);
        if(z!=null&&z.globalHold())ci.cancel();
    }
    @Redirect(method="tickTime",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"))
    private void aevum$sun(ServerLevel w,long day){
        Zone z=Zone.get(w);
        if(z==null || !z.area.global())w.setDayTime(day);
        else if(!z.globalHold())w.setDayTime(day+z.clock.steps-1);
    }
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/dimension/end/EndDragonFight;tick()V"))
    private void aevum$fight(net.minecraft.world.level.dimension.end.EndDragonFight fight){
        Zone z=Zone.get((ServerLevel)(Object)this);
        if(z==null || !z.fightCovered() || !z.clock.locked()&&z.clock.steps>0)fight.tick();
    }
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/raid/Raids;tick()V"))
    private void aevum$raids(net.minecraft.world.entity.raid.Raids raids){
        Zone z=Zone.get((ServerLevel)(Object)this);
        if(z==null||!z.globalHold())raids.tick();
    }
    @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
    private void aevum$rider(Entity mount,Entity e,CallbackInfo ci){
        var c=Clock.get(e.level());
        if(c!=null&&c.includes(e)&&(c.locked()||c.steps==0))ci.cancel();
    }
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void aevum$gate(Entity e, CallbackInfo ci) {
        Clock c=Clock.get(e.level());
        if(c!=null && (c.locked() || c.steps==0) && c.includes(e)) {e.setOldPosAndRot(); ci.cancel();}
    }
    @Redirect(method="tickNonPassenger",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;tick()V"))
    private void aevum$time(Entity e) {
        Zone z=Zone.get(e.level());
        if(z!=null && z.clock.includes(e)) z.local(e::tick); else e.tick();
    }
    @Redirect(method="tickChunk",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void aevum$block(BlockState state,ServerLevel w,BlockPos p,RandomSource rng) {
        Zone z=Zone.get(w);
        if(z==null || !z.area.contains(p)) state.randomTick(w,p,rng);
        else if(!z.clock.skip(p)) z.local(()->state.randomTick(w,p,rng));
    }
    @Redirect(method="tickChunk",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/material/FluidState;randomTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void aevum$fluid(FluidState state,Level w,BlockPos p,RandomSource rng) {
        Zone z=Zone.get(w);
        if(z==null || !z.clock.skip(p)) state.randomTick(w,p,rng);
    }
    @Redirect(method="runBlockEvents",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;shouldTickBlocksAt(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean aevum$blockEvent(ServerLevel w,BlockPos pos) {
        Zone z=Zone.get(w);
        return (z==null || !z.clock.skip(pos)) && w.shouldTickBlocksAt(pos);
    }
}
