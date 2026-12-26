package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public class EntityRenderersEvent extends Event {
    private EntityRenderersEvent() {}
    public static final class RegisterRenderers extends EntityRenderersEvent {
        public <T extends Entity> void registerEntityRenderer(EntityType<? extends T> type, EntityRendererProvider<T> r) { EntityRendererRegistry.register(type, r); }
    }
    /** Once for each kind of player. */
    public static final class AddLayers extends EntityRenderersEvent {
        private final PlayerRenderer renderer;
        public AddLayers(PlayerRenderer r) { renderer = r; }
        public Set<String> getSkins() { return Set.of(""); }
        public Object getSkin(String s) { return renderer; }
    }
}
