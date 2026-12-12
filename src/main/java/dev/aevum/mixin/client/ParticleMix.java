package dev.aevum.mixin.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.aevum.client.*;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
abstract class ParticleMix {
    @Inject(method="add(Lnet/minecraft/client/particle/Particle;)V",at=@At("HEAD"),cancellable=true)
    private void aevum$new(Particle p,CallbackInfo ci){
        if(ParticleMemory.deny(p))ci.cancel();
    }
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/TrackingEmitter;tick()V"))
    private void aevum$emit(TrackingEmitter e){if(!ParticleMemory.deny(e))e.tick();}
    @Inject(method="tick",at=@At("HEAD"))
    private void aevum$seek(CallbackInfo ci){ ParticleMemory.prepare((ParticleEngine)(Object)this); }
    @Redirect(method="tickParticle",at=@At(value="INVOKE",target="Lnet/minecraft/client/particle/Particle;tick()V"))
    private void aevum$particle(Particle p){ ParticleMemory.tick(p); }
    @Redirect(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/culling/Frustum;)V",remap=false,at=@At(value="INVOKE",remap=true,target="Lnet/minecraft/client/particle/Particle;render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V"))
    private void aevum$draw(Particle p,VertexConsumer out,Camera cam,float partial){
        if(ParticleMemory.inside(p)){
            partial=dev.aevum.Clock.CLIENT.reversing()?EyeHistory.progress():ClientTime.partial(partial);
        }
        p.render(out,cam,partial);
    }
}
