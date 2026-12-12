package dev.aevum.mixin;

import dev.aevum.*;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
abstract class LevelMixin {
    @Inject(method="destroyBlock",at=@At("HEAD"),cancellable=true)
    private void aevum$destroy(BlockPos pos, boolean drops,net.minecraft.world.entity.Entity actor,int depth,CallbackInfoReturnable<Boolean> cb){
        Level w=(Level)(Object)this;
        var z=Zone.get(w);
        if(z!=null && z.clock.locked() && z.clock.area.contains(pos) && !Zone.restoring(w))cb.setReturnValue(false);
    }
    @Inject(method="getRainLevel",at=@At("HEAD"),cancellable=true)
    private void aevum$rain(float partial,CallbackInfoReturnable<Float> cb){
        if(((Level)(Object)this).isClientSide&&Clock.viewThread==Thread.currentThread())cb.setReturnValue(Clock.viewRain);
    }
    @Inject(method="getThunderLevel",at=@At("HEAD"),cancellable=true)
    private void aevum$thunder(float partial,CallbackInfoReturnable<Float> cb){
        if(((Level)(Object)this).isClientSide&&Clock.viewThread==Thread.currentThread())cb.setReturnValue(Clock.viewThunder);
    }
    @Inject(method="getGameTime",at=@At("HEAD"),cancellable=true)
    private void aevum$time(CallbackInfoReturnable<Long> cb) {
        if(((Level)(Object)this).isClientSide && Clock.viewThread==Thread.currentThread()){
            cb.setReturnValue(Clock.viewTick);return;
        }
        if(((Level)(Object)this).isClientSide && Clock.CLIENT.global()){
            cb.setReturnValue(Clock.CLIENT.ticks);return;
        }
        Zone z=Zone.localClock();
        if(z!=null && (Object)this==z.level) cb.setReturnValue(z.clock.ticks);
    }
    @Inject(method="getBlockEntity",at=@At("HEAD"),cancellable=true)
    private void aevum$read(BlockPos p,CallbackInfoReturnable<BlockEntity> cb){
        if(Boundary.hidden((Level)(Object)this,p))cb.setReturnValue(null);
    }
    @Inject(method="blockEntityChanged",at=@At("HEAD"))
    private void aevum$write(BlockPos p,CallbackInfo ci){Boundary.changed((Level)(Object)this,p);}
    @Redirect(method="tickBlockEntities",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V"))
    private void aevum$tick(TickingBlockEntity t) {
        Level w=(Level)(Object)this;
        Clock clock=Clock.get(w);
        if(clock==null){t.tick();return;}
        if(!clock.area.contains(t.getPos())) {
            if(w.isClientSide)t.tick();else Boundary.during(t.getPos(),t::tick);
            return;
        }
        if(w.isClientSide&&clock.reversing())Clock.animations.tick(t.getPos(),clock.ticks,true);
        if(clock.locked() || clock.steps==0) return;
        if(w.isClientSide) {
            for(int i=0;i<clock.steps&&!t.isRemoved();i++){
                Clock.animations.tick(t.getPos(),clock.ticks-clock.steps+i,false);
                t.tick();
            }
        } else Boundary.during(t.getPos(),()->Zone.get(w).local(t::tick));
    }
}
