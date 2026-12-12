package dev.aevum.mixin.client;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccess {
    @Accessor("x") double aevum$x();
    @Accessor("y") double aevum$y();
    @Accessor("z") double aevum$z();
    @Accessor("rCol") float aevum$red();
    @Accessor("gCol") float aevum$green();
    @Accessor("bCol") float aevum$blue();
    @Accessor("age") int aevum$age();
    @Accessor("age") void aevum$age(int v);
    @Accessor("alpha") float aevum$alpha();
    @Accessor("alpha") void aevum$alpha(float v);
    @Accessor("roll") float aevum$roll();
    @Accessor("roll") void aevum$roll(float v);
    @Accessor("xd") double aevum$dx();
    @Accessor("yd") double aevum$dy();
    @Accessor("zd") double aevum$dz();
    @Accessor("onGround") boolean aevum$ground();
    @Accessor("onGround") void aevum$ground(boolean v);
    @Accessor("stoppedByCollision") boolean aevum$collision();
    @Accessor("stoppedByCollision") void aevum$collision(boolean v);
    @Accessor("xo") void aevum$xo(double v);
    @Accessor("yo") void aevum$yo(double v);
    @Accessor("zo") void aevum$zo(double v);
    @Accessor("oRoll") void aevum$oldRoll(float v);
    @Accessor("removed") void aevum$removed(boolean v);
}
