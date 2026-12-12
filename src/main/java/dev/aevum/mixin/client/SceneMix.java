package dev.aevum.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aevum.Clock;
import dev.aevum.client.*;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.*;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=LevelRenderer.class,priority=1100)
abstract class SceneMix implements LocalPass.SkyClock {
    @org.spongepowered.asm.mixin.Shadow private int ticks;
    @Override public int aevum$skyTick(int value){int previous=ticks;ticks=value;return previous;}
    @org.spongepowered.asm.mixin.Unique private long aevum$last=Long.MIN_VALUE;
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void aevum$tick(CallbackInfo ci){
        var c=Clock.CLIENT;
        if(c.global()&&c.locked()){
            if(aevum$last!=Long.MIN_VALUE)ticks+=(int)(c.ticks-aevum$last);
            aevum$last=c.ticks;ci.cancel();
        }else aevum$last=Long.MIN_VALUE;
    }
    @ModifyConstant(method="addParticleInternal(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDDDD)Lnet/minecraft/client/particle/Particle;",constant=@Constant(doubleValue=1024.0),require=0)
    private double aevum$distance(double range,net.minecraft.core.particles.ParticleOptions option,boolean forced,boolean visible,
            double x,double y,double z,double dx,double dy,double dz){
        return ObserverRange.radius(range,x,y,z);
    }
    @ModifyArg(method="renderEntity",index=5,at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"),require=0)
    private float aevum$phase(Entity e,double x,double y,double z,float yaw,float part,PoseStack ps,MultiBufferSource bs,int light){
        // Translation was already interpolated from later to earlier.
        // Time-based renderers sample tickCount + partial in the other direction.
        var c=Clock.CLIENT;
        if(c.reversing()&&c.includes(e)&&(!(e instanceof net.minecraft.world.entity.LivingEntity living)||living.deathTime>0||!living.isAlive()))return 1f-part;
        return part;
    }
    @ModifyVariable(method="renderEntity",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$interpolate(float old, Entity e,double x,double y,double z,float partial,PoseStack stack,MultiBufferSource source) {
        ModelHistory.begin(e);
        return Clock.CLIENT.includes(e)?(Clock.CLIENT.reversing()?EyeHistory.progress():ClientTime.partial(old)):old;
    }
    @Inject(method="renderEntity",at=@At("RETURN"))
    private void aevum$end(CallbackInfo ci){ModelHistory.end();}
    @ModifyVariable(method="renderChunkLayer",at=@At("STORE"),ordinal=0,require=0)
    private ShaderInstance aevum$terrain(ShaderInstance vanilla, RenderType layer, PoseStack stack, double x,double y,double z,Matrix4f proj){
        return Terrain.select(vanilla,layer,x,y,z);
    }
}
