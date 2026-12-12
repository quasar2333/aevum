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
        return Clock.CLIENT.includes(subject)?EyeHistory.partial(t):t;
    }
}
