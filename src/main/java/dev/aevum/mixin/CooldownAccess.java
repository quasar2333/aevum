package dev.aevum.mixin;

import java.util.Map;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemCooldowns.class)
public interface CooldownAccess {
    @Accessor("cooldowns") Map<Item,Object> aevum$map();
    @Accessor("tickCount") int aevum$now();
    @Accessor("tickCount") void aevum$setTime(int tick);
}
