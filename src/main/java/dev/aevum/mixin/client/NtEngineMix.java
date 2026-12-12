package dev.aevum.mixin.client;
import dev.aevum.client.EffectTrack;
import java.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.hbm_m.particle.nt.ParticleEngineNT",remap=false)
abstract class NtEngineMix {
    @Shadow @Final private Map<?,List<Object>> particlesByType;
    @Shadow @Final private List<Object> newParticles;
    @Inject(method="tick()V",at=@At("HEAD"),remap=false)
    private void aevum$detach(CallbackInfo ci){EffectTrack.before(particlesByType,newParticles);}
    @Inject(method="tick()V",at=@At("RETURN"),remap=false)
    private void aevum$attach(CallbackInfo ci){EffectTrack.after(particlesByType);}
    @Inject(method="clear()V",at=@At("HEAD"),remap=false)
    private void aevum$clear(CallbackInfo ci){EffectTrack.clear();}
}
