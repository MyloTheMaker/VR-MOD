package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;

public class RegisterGuiLayersEvent extends Event {
    public void registerAboveAll(ResourceLocation id, LayeredDraw.Layer layer) { HudRenderCallback.EVENT.register(layer::render); }
}
