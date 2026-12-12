package dev.aevum.mixin;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.world.clock.ServerClockManager;
@Mixin(ServerClockManager.class)
public interface ClockStore {
    @Accessor("clocks") Map<?,?> aevum$map();
}
