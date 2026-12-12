package dev.aevum.mixin.client;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.renderer.PostPass;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(PostPass.class)
public interface PassAccess {
    @Accessor("customUniforms") Map<String,GpuBuffer> aevum$uniforms();
}
