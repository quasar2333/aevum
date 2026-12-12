package dev.aevum.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aevum.Clock;
import dev.aevum.client.ClientTime;
import dev.aevum.client.ModelHistory;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockRenderMix {
    @Redirect(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"),require=0)
    private boolean aevum$range(net.minecraft.client.renderer.blockentity.BlockEntityRenderer<BlockEntity> renderer,BlockEntity obj,net.minecraft.world.phys.Vec3 eye){
        return dev.aevum.client.ObserverRange.draw(renderer,obj,eye);
    }
    @Inject(method="render",at=@At("RETURN"))
    private void aevum$end(CallbackInfo ci){ModelHistory.end();}
    @ModifyVariable(method="render",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$phase(float old,BlockEntity be,float partial,PoseStack stack,MultiBufferSource source) {
        ModelHistory.begin(be);
        var c=Clock.CLIENT;
        return c.area!=null&&c.area.contains(be.getBlockPos()) ? ClientTime.partial(old) : old;
    }
}
