package dev.aevum.mixin.client;
import net.minecraft.client.renderer.*;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(PostChain.class)
public interface ChainAccess {
    @Accessor("passes") List<PostPass> aevum$passes();
}
