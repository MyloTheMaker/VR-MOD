package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

public class ModelEvent extends Event {
    private ModelEvent() {}
    /** NeoForge names a model that belongs to no item or block like this. */
    public static ModelResourceLocation standalone(ResourceLocation id) { return new ModelResourceLocation(id, "standalone"); }
    public static final class RegisterAdditional extends ModelEvent {
        public final List<ResourceLocation> all = new ArrayList<>();
        public void register(ModelResourceLocation m) { all.add(m.id()); }
    }
}
