package dev.aevum.mixin.client;
import dev.aevum.client.*;
import net.minecraft.client.particle.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(SingleQuadParticle.class)
abstract class ParticleClock {
    @ModifyVariable(method="render",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$frame(float t){
        return ParticleMemory.inside((Particle)(Object)this)?EyeHistory.partial(t):t;
    }
}
