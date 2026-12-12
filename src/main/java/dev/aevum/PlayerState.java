package dev.aevum;

import dev.aevum.mixin.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.RecipeBook;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

/** Extra state deliberately omitted by vanilla's player save format. */
record PlayerState(int cooldownTime, Map<Item,Object> cooldowns, List<byte[]> escrow) {
    static PlayerState save(ServerPlayer p) {
        var cd=(CooldownAccess)p.getCooldowns();
        // CooldownInstance holds only two immutable ints. Copy the map, not the timer owner.
        var extra=new ArrayList<byte[]>();
        var m=p.containerMenu;
        saveItem(extra,m.getCarried());
        boolean temporary=m instanceof EnchantmentMenu || m instanceof ItemCombinerMenu
            || m instanceof GrindstoneMenu || m instanceof StonecutterMenu || m instanceof LoomMenu
            || m instanceof CartographyTableMenu || m instanceof BeaconMenu;
        for(Slot slot:m.slots) {
            if(slot.container instanceof ResultContainer) continue;
            boolean input=slot.container instanceof CraftingContainer
                || (temporary && slot.container instanceof SimpleContainer)
                || (slot.container instanceof MerchantContainer && slot.getContainerSlot()<2);
            if(input) saveItem(extra,slot.getItem());
        }
        return new PlayerState(cd.aevum$now(),Map.copyOf(cd.aevum$map()),extra);
    }
    private static void saveItem(List<byte[]> out, ItemStack stack) {
        if(!stack.isEmpty()) out.add(Binary.encode(stack.save(new CompoundTag())));
    }
    int weight() {return 160+cooldowns.size()*64+escrow.stream().mapToInt(b->32+b.length).sum();}
    static void close(ServerPlayer p) {
        if(p.containerMenu!=p.inventoryMenu) p.closeContainer();
        // These slots will be restored from the target's detached state.
        p.inventoryMenu.setCarried(ItemStack.EMPTY);
        p.inventoryMenu.getCraftSlots().clearContent();
        p.inventoryMenu.getSlot(0).set(ItemStack.EMPTY);
    }
    static boolean before(ServerPlayer p,CompoundTag tag) {
        boolean changed=!tag.getCompound("recipeBook").equals(p.getRecipeBook().toNbt());
        if(changed) p.getRecipeBook().copyOverData(new RecipeBook());
        else tag.remove("recipeBook");
        if(!tag.contains("ShoulderEntityLeft")) tag.put("ShoulderEntityLeft",new CompoundTag());
        if(!tag.contains("ShoulderEntityRight")) tag.put("ShoulderEntityRight",new CompoundTag());
        if(!tag.contains("LastDeathLocation")) p.setLastDeathLocation(Optional.empty());
        return changed;
    }
    void after(ServerPlayer p, boolean recipeChange) {
        var cd=(CooldownAccess)p.getCooldowns();
        var old=new HashSet<>(cd.aevum$map().keySet());
        cd.aevum$map().clear();
        cd.aevum$map().putAll(cooldowns);
        cd.aevum$setTime(cooldownTime);
        // Closed workstation inputs and the carried stack belong to the player.
        // Never count a virtual recipe preview or the contents of a real chest twice.
        for(byte[] b:escrow) p.getInventory().placeItemBackInInventory(ItemStack.of(Binary.decode(b)),false);
        p.getInventory().setChanged();
        if(p.connection==null) return;
        if(!Zone.get(p.level()).clock.observer(p)){
        p.connection.teleport(p.getX(),p.getY(),p.getZ(),p.getYRot(),p.getXRot());
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        }
        p.connection.send(new ClientboundSetHealthPacket(p.getHealth(),p.getFoodData().getFoodLevel(),p.getFoodData().getSaturationLevel()));
        p.connection.send(new ClientboundSetExperiencePacket(p.experienceProgress,p.totalExperience,p.experienceLevel));
        p.connection.send(new ClientboundSetCarriedItemPacket(p.getInventory().selected));
        p.onUpdateAbilities();
        for(var effect:p.getActiveEffects()) p.connection.send(new ClientboundUpdateMobEffectPacket(p.getId(),effect));
        old.addAll(cooldowns.keySet());
        for(Item item:old) {
            var interval=(CooldownSpan)cooldowns.get(item);
            p.connection.send(new ClientboundCooldownPacket(item,interval==null?0:Math.max(0,interval.aevum$end()-cooldownTime)));
        }
        if(recipeChange) p.getRecipeBook().sendInitialRecipeBook(p);
        p.inventoryMenu.broadcastFullState();
    }
}
