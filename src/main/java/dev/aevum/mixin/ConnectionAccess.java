package dev.aevum.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerGamePacketListenerImpl.class)
public interface ConnectionAccess {
    @Accessor("clientIsFloating") void aevum$floating(boolean state);
    @Accessor("clientVehicleIsFloating") void aevum$vehicleFloating(boolean state);
}
