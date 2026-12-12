package dev.aevum.mixin.client;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.*;
@Mixin(GameRenderer.class)
public interface RenderAccess {
    @Accessor("resourcePool") CrossFrameResourcePool aevum$pool();
    @Invoker("getFov") float aevum$fov(Camera camera,float part,boolean world);
}
