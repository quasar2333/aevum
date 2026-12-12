package dev.aevum.mixin.client;
import dev.aevum.client.Dial;
import net.minecraft.client.renderer.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemInHandRenderer.class)
abstract class HandMix {
    // Vanilla derives the shoulder transform before it calls renderArmWithItem.
    // Pin its partial tick too, so the arm cannot bob behind a held fire frame.
    @ModifyVariable(method="renderHandsWithItems",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float aevum$shoulder(float original){
        if(!dev.aevum.client.ClientTime.frozen())return original;
        return dev.aevum.Clock.CLIENT.reversing()?dev.aevum.client.EyeHistory.progress():1f;
    }
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void aevum$hand(AbstractClientPlayer p,float part,float pitch,InteractionHand hand,float swing,ItemStack stack,
                            float height,PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci){
        if(Dial.hand(stack,hand,height))ci.cancel();
    }
}
