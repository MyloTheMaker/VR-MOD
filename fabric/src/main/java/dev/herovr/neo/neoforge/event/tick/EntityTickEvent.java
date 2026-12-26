package dev.herovr.neo.neoforge.event.tick;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.world.entity.Entity;

public class EntityTickEvent extends Event {
    private final Entity entity;
    private EntityTickEvent(Entity e) { entity = e; }
    public Entity getEntity() { return entity; }
    public static final class Pre extends EntityTickEvent { public Pre(Entity e) { super(e); } }
    public static final class Post extends EntityTickEvent { public Post(Entity e) { super(e); } }
}
