package dev.aevum.mixin;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.server.level.ServerBossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WitherBoss.class)
public interface WitherAccess {
    @Accessor("bossEvent") ServerBossEvent aevum$bar();
    @Accessor("xRotHeads") float[] aevum$x();
    @Accessor("yRotHeads") float[] aevum$y();
    @Accessor("nextHeadUpdate") int[] aevum$next();
    @Accessor("idleHeadUpdates") int[] aevum$idle();
    @Accessor("destroyBlocksTick") int aevum$delay();
    @Accessor("destroyBlocksTick") void aevum$delay(int i);
}
