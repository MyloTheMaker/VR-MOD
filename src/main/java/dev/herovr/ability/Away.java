package dev.herovr.ability;

import dev.herovr.gear.Loadout;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Things you throw that only come back when you call them: they fly until they hit something, however far that is. Past the part
 * of the world that's awake there's nothing to see, so there we only remember where one went, and it comes from there when called.
 */
public final class Away {
    private Away() {}

    /** stays: it got stuck there, so it should still be there when you walk up to it. */
    private record Seen(ResourceKey<Level> dim, Vec3 pos, boolean stays) {}
    private static final Map<Ability, Map<UUID, Seen>> SEEN = new HashMap<>();

    public static void seen(Ability a, ServerPlayer p, Entity e, boolean stays) {
        SEEN.computeIfAbsent(a, k -> new HashMap<>()).put(p.getUUID(), new Seen(e.level().dimension(), e.position(), stays));
    }

    static void forget(Ability a, ServerPlayer p) { if (SEEN.containsKey(a)) SEEN.get(a).remove(p.getUUID()); }

    private static Seen last(Ability a, ServerPlayer p) { return SEEN.getOrDefault(a, Map.of()).get(p.getUUID()); }

    /** Who threw it, also after they died and came back. Null when they aren't on the server. */
    public static ServerPlayer thrower(Entity owner, UUID id, ServerLevel l) {
        return owner instanceof ServerPlayer p && !p.isRemoved() ? p : id == null ? null : l.getServer().getPlayerList().getPlayer(id);
    }

    /** Is the next step still in the part of the world that's awake? */
    public static boolean leaves(ServerLevel l, Entity e) {
        Vec3 next = e.position().add(e.getDeltaMovement());
        return next.y > l.getMaxBuildHeight() + 200 || next.y < l.getMinBuildHeight() - 40 || !l.isPositionEntityTicking(BlockPos.containing(next));
    }

    private static <T extends Entity> List<T> all(ServerPlayer p, EntityType<T> type, Function<T, UUID> whose) {
        List<T> out = new ArrayList<>();
        for (ServerLevel l : p.server.getAllLevels()) out.addAll(l.getEntities(type, e -> !e.isRemoved() && p.getUUID().equals(whose.apply(e))));
        return out;
    }

    static <T extends Entity> void clear(ServerPlayer p, EntityType<T> type, Function<T, UUID> whose) { for (T e : all(p, type, whose)) e.discard(); }

    /** call: turn this one round. make: a new one at this place, already on its way back. */
    static <T extends Entity> void recall(ServerPlayer p, Ability a, EntityType<T> type, Function<T, UUID> whose, Consumer<T> call, Consumer<Vec3> make) {
        boolean comes = false;
        for (T e : all(p, type, whose)) {
            if (!comes && e.level() == p.level() && e.distanceToSqr(p) < 150 * 150 && p.serverLevel().isPositionEntityTicking(e.blockPosition())) { call.accept(e); comes = true; }
            else { seen(a, p, e, false); e.discard(); }
        }
        if (comes) return;
        Seen s = last(a, p);
        Vec3 way = s != null && s.dim.equals(p.level().dimension()) && s.pos.distanceToSqr(p.position()) > 4 ? s.pos.subtract(p.position()) : p.getLookAngle();
        double off = Math.min(way.length() < 4 ? 96 : way.length(), 96);
        way = way.normalize();
        way = new Vec3(way.x, Math.max(way.y, 0.1), way.z).normalize();
        while (off > 4 && !p.serverLevel().isPositionEntityTicking(BlockPos.containing(p.position().add(way.scale(off))))) off -= 4;
        make.accept(p.getEyePosition().add(way.scale(off)));
    }

    /** Every second while it's out: one that got stuck is there again when you come near. */
    static <T extends Entity> void keep(ServerPlayer p, Ability a, EntityType<T> type, Function<T, UUID> whose, Consumer<Vec3> make) {
        if (p.tickCount % 20 != 0 || !Loadout.of(p).isOn(a)) return;
        Seen s = last(a, p);
        if (s != null && s.stays && s.dim.equals(p.level().dimension()) && p.serverLevel().isPositionEntityTicking(BlockPos.containing(s.pos)) && all(p, type, whose).isEmpty()) make.accept(s.pos);
    }
}
