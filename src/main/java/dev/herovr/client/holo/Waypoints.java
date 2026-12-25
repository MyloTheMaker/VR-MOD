package dev.herovr.client.holo;

import dev.herovr.client.PowerInput;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Marks you put into the world. Only you see them, and they last until you leave. */
public final class Waypoints {
    private Waypoints() {}

    static final int MAX = 8;
    static final int[] COLORS = {0x5AD8FF, 0xFFC24A, 0xFF6A8A, 0x8CFF7A, 0xC08CFF, 0xFFF07A, 0xFF9A4A, 0x7AFFE0};

    record Mark(Vec3 at, ResourceKey<Level> where, int number) { int color() { return COLORS[(number - 1) % COLORS.length]; } }

    static final List<Mark> ALL = new ArrayList<>();

    public static void clear() { ALL.clear(); }

    static List<Mark> here() {
        var l = Minecraft.getInstance().level;
        return l == null ? List.of() : ALL.stream().filter(w -> w.where == l.dimension()).toList();
    }

    /** Pointing at one takes it away, pointing anywhere else puts one there. */
    public static void press(LocalPlayer p, Side side) {
        Aim aim = PowerInput.aim(p, side);
        for (Mark w : here()) {
            Vec3 to = w.at.add(0, 1, 0).subtract(aim.pos());
            if (to.normalize().dot(aim.dir()) < Math.cos(Math.max(0.05, 0.8 / Math.max(1, to.length())))) continue;
            ALL.remove(w);
            p.displayClientMessage(Component.translatable("message.herovr.waypoint_gone", w.number), true);
            return;
        }
        var hit = p.level().clip(new ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(160)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? p.position() : hit.getLocation(); // at the sky: right here
        int n = 1;
        for (int i = 1; i <= MAX; i++) { int k = i; if (ALL.stream().noneMatch(w -> w.number == k)) { n = i; break; } }
        if (ALL.size() >= MAX) { n = ALL.get(0).number; ALL.remove(0); }
        ALL.add(new Mark(at, p.level().dimension(), n));
        p.displayClientMessage(Component.translatable("message.herovr.waypoint", n), true);
    }
}
