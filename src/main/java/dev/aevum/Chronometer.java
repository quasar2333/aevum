package dev.aevum;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class Chronometer extends Item {
    public Chronometer(){super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());}
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
        lines.add(Component.translatable("item.aevum.hint").withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    @Override public void initializeClient(Consumer<IClientItemExtensions> bind){
        bind.accept(new IClientItemExtensions(){
            private dev.aevum.client.CrystalRenderer renderer;
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new dev.aevum.client.CrystalRenderer();
                return renderer;
            }
        });
    }
}
