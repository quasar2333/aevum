package dev.aevum.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.aevum.client.Glass;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStackRenderState.class)
abstract class ItemProjection implements Glass.Key {
    @Unique private ItemDisplayContext aevum$mode;
    @Override public void aevum$crystal(ItemDisplayContext mode){aevum$mode=mode;}
    @Inject(method="clear",at=@At("HEAD"))
    private void aevum$reset(CallbackInfo ci){aevum$mode=null;}
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void aevum$draw(PoseStack pose,MultiBufferSource buffer,int light,int overlay,CallbackInfo ci){
        if(aevum$mode!=null){Glass.render(aevum$mode,pose,buffer);ci.cancel();}
    }
}
