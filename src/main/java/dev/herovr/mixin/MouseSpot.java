package dev.herovr.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the game thinks the mouse is, for pointing with a Wii Remote. */
@Mixin(MouseHandler.class)
public interface MouseSpot {
    @Accessor("xpos") void herovr$x(double x);
    @Accessor("ypos") void herovr$y(double y);
}
