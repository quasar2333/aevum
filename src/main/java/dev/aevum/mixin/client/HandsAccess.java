package dev.aevum.mixin.client;

import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemInHandRenderer.class)
public interface HandsAccess {
    @Accessor("mainHandHeight") float aevum$main();
    @Accessor("mainHandHeight") void aevum$main(float f);
    @Accessor("offHandHeight") float aevum$off();
    @Accessor("offHandHeight") void aevum$off(float f);
    @Accessor("oMainHandHeight") float aevum$oldMain();
    @Accessor("oMainHandHeight") void aevum$oldMain(float f);
    @Accessor("oOffHandHeight") float aevum$oldOff();
    @Accessor("oOffHandHeight") void aevum$oldOff(float f);
    @Accessor("mainHandItem") ItemStack aevum$leftItem();
    @Accessor("mainHandItem") void aevum$leftItem(ItemStack stack);
    @Accessor("offHandItem") ItemStack aevum$rightItem();
    @Accessor("offHandItem") void aevum$rightItem(ItemStack stack);
}
