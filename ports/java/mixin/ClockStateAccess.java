package dev.aevum.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import net.minecraft.world.clock.ClockState;
@Mixin(targets="net.minecraft.world.clock.ServerClockManager$ClockInstance")
public interface ClockStateAccess {
    @Invoker("loadFrom") void aevum$restore(ClockState state);
}
