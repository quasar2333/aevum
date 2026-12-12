package dev.aevum.mixin.client;

import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SoundEngine.class)
public interface SoundAccess {
    @Accessor("instanceToChannel") Map<SoundInstance,ChannelAccess.ChannelHandle> aevum$channels();
}
