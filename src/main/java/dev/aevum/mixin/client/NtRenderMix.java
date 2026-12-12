package dev.aevum.mixin.client;
import dev.aevum.client.EffectTrack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets={
    "com.hbm_m.particle.nt.NukeTorex","com.hbm_m.particle.nt.NukeExplosionRings",
    "com.hbm_m.particle.nt.MukeCloudParticle","com.hbm_m.particle.nt.MukeFlashParticle",
    "com.hbm_m.particle.nt.MukeWaveParticle","com.hbm_m.particle.nt.ParticleAshesNT",
    "com.hbm_m.particle.nt.ParticleSkeletonNT"
},remap=false)
abstract class NtRenderMix {
    @ModifyVariable(method={"render","renderFlashOnly"},at=@At("HEAD"),argsOnly=true,ordinal=0,require=0,remap=false)
    private float aevum$time(float partial){return EffectTrack.partial(this,partial);}
    // Suppress real-time camera impulses and HUD retriggers for a free
    // observer and during playback. The world-space flash is still rendered.
    @Redirect(method="render",at=@At(value="INVOKE",target="Ljava/lang/System;currentTimeMillis()J"),require=0,remap=false)
    private long aevum$steady(){return EffectTrack.quiet(this)?0L:System.currentTimeMillis();}
}
