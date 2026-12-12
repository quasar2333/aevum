package dev.aevum.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.aevum.Aevum;
import dev.aevum.client.Glass;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
abstract class DirectCrystal {
    @Inject(method="render",at=@At("HEAD"),cancellable=true)
    private void aevum$glass(ItemStack item,ItemDisplayContext context,boolean left,PoseStack pose,
                              MultiBufferSource buffers,int light,int overlay,BakedModel model,CallbackInfo ci){
        if(item.is(Aevum.DIAL.get())){Glass.render(context,pose,buffers);ci.cancel();}
    }
}
