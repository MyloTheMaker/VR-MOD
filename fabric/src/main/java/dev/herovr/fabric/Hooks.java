package dev.herovr.fabric;

import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.event.tick.EntityTickEvent;
import net.minecraft.world.entity.Entity;

/** What several mixins share. */
public final class Hooks {
    private Hooks() {}

    /** A listener can stop an entity's tick. */
    public static void tick(Entity e, Runnable tick) {
        if (NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(e)).isCanceled()) return;
        tick.run();
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(e));
    }
}
