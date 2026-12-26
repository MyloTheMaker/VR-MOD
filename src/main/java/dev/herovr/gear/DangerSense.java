package dev.herovr.gear;

import dev.herovr.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The mask's passive: warns you, with a direction, when something starts hunting you or a shot is on its way. */
public final class DangerSense {
    private DangerSense() {}

    private static final Map<UUID, Map<Integer, Long>> WARNED = new HashMap<>();

    public static void tick(ServerPlayer p) {
        if (p.tickCount % 4 != 0 || p.isCreative() || p.isSpectator() || !Loadout.of(p).wears(ModContent.MASK.get())) return;
        long now = p.level().getGameTime();
        var warned = WARNED.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        warned.values().removeIf(t -> t < now);
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(Upgrades.wears(p, ModContent.MASK.get()) ? 44 : 24), e -> threat(p, e))) {
            if (warned.containsKey(e.getId())) continue;
            warned.put(e.getId(), now + (e instanceof Mob ? 120 : 40));
            Net.danger(p, e.getBoundingBox().getCenter());
        }
    }

    private static boolean threat(ServerPlayer p, Entity e) {
        if (e instanceof Mob m) return m.isAlive() && m.getTarget() == p;
        if (!(e instanceof Projectile pr) || pr.getOwner() == p) return false;
        Vec3 v = pr.getDeltaMovement(), to = p.getBoundingBox().getCenter().subtract(pr.position());
        return v.lengthSqr() > 0.05 && v.normalize().dot(to.normalize()) > 0.93;
    }

    public static void forget(ServerPlayer p) { WARNED.remove(p.getUUID()); }
}
