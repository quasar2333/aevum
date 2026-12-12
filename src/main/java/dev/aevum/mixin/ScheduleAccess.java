package dev.aevum.mixin;

import java.util.Queue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.timers.TimerQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TimerQueue.class)
public interface ScheduleAccess {
    @Accessor("queue") Queue<TimerQueue.Event<MinecraftServer>> aevum$queue();
}
