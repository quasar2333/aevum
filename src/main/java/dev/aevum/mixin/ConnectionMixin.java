package dev.aevum.mixin;

import dev.aevum.Clock;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ConnectionMixin {
    @Unique private boolean aevum$locked() {
        ServerPlayer player=((ServerGamePacketListenerImpl)(Object)this).player;
        if(!player.serverLevel().getServer().isSameThread()) return false;
        Clock c=Clock.get(player.level());
        return c!=null && c.locked() && c.includes(player);
    }
    @Inject(method="tick",at=@At("HEAD"))
    private void aevum$float(CallbackInfo ci){
        if(aevum$locked()) {((ConnectionAccess)this).aevum$floating(false);((ConnectionAccess)this).aevum$vehicleFloating(false);}
    }
    @Inject(method={"handleMovePlayer","handleMoveVehicle"},at=@At("HEAD"),cancellable=true)
    private void aevum$movement(CallbackInfo ci){if(aevum$locked())ci.cancel();}
    @Inject(method={"handleInteract","handleUseItemOn",
        "handleUseItem","handlePlayerAction","handleSetCarriedItem","handlePlaceRecipe",
        "handleContainerClick","handleSetCreativeModeSlot","handleContainerButtonClick",
        "handlePlayerCommand","handleAnimate"},at=@At("HEAD"),cancellable=true)
    private void aevum$lock(CallbackInfo ci){
        var p=((ServerGamePacketListenerImpl)(Object)this).player;
        if(!p.serverLevel().getServer().isSameThread())return;
        var c=Clock.get(p.level());
        if(c!=null&&c.locked()&&c.area.contains(p))ci.cancel();
    }
}
