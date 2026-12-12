package dev.aevum.mixin.client;
import dev.aevum.Clock;
import dev.aevum.client.EyeHistory;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(EntityRenderer.class)
abstract class EntityClock {
    @ModifyVariable(method="createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;",
        at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$frame(float t,Entity subject,float original){
        var c=Clock.CLIENT;
        if(!c.includes(subject))return t;
        if(c.reversing()){
            if(!(subject instanceof net.minecraft.world.entity.LivingEntity living)||living.deathTime>0||!living.isAlive())
                return 1f-EyeHistory.progress();
            return EyeHistory.progress();
        }
        return EyeHistory.partial(t);
    }
}
