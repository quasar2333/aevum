package dev.aevum.mixin.client;

import dev.aevum.client.ModelHistory;
import java.util.UUID;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.*;

@Mixin(EntityRenderState.class)
abstract class ModelKey implements ModelHistory.Key {
    @Unique private UUID aevum$id;
    @Override public UUID aevum$model(){return aevum$id;}
    @Override public void aevum$model(UUID key){aevum$id=key;}
}
