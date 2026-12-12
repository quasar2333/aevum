package dev.aevum.mixin.client;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(MouseHandler.class)
public interface MouseAccess {
    @Accessor("xpos") double aevum$x();
    @Accessor("ypos") double aevum$y();
}
