package dev.aevum.mixin.client;
import dev.aevum.client.ParticleMemory;
import net.minecraft.client.particle.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(ParticleGroup.class)
abstract class ParticleGroupMix {
    @Redirect(method="tickParticle",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/Particle;tick()V"))
    private void aevum$step(Particle p){ParticleMemory.tick(p);}
}
