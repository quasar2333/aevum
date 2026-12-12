package dev.aevum.mixin;
import dev.aevum.Progress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerStatsCounter.class)
abstract class StatsMix {
    @Inject(method="setValue",at=@At("HEAD"))
    private void aevum$stat(Player p,Stat<?> key,int value,CallbackInfo ci){
        if(p instanceof ServerPlayer s)Progress.stat(s,key,((ServerStatsCounter)(Object)this).getValue(key));
    }
}
