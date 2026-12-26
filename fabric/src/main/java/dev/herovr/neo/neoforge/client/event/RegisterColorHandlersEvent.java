package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.world.level.ItemLike;

public class RegisterColorHandlersEvent extends Event {
    private RegisterColorHandlersEvent() {}
    public static final class Item extends RegisterColorHandlersEvent { public void register(ItemColor c, ItemLike... items) { ColorProviderRegistry.ITEM.register(c, items); } }
}
