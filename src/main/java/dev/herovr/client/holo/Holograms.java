package dev.herovr.client.holo;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.HeroConfig;
import dev.herovr.ability.Abilities;
import dev.herovr.client.VRClient;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

/**
 * The radar, the 3D map, the scanner and the visor display. They're made of light in the world, not painted on the
 * screen: in VR the radar and map float over the watch and are lined up with the real world around you. On a flat
 * screen they hang in the corners of your view.
 */
public final class Holograms {
    private Holograms() {}

    private static final int RED = 0xFF4A4A, BLUE = 0x5AB4FF, GREEN = 0x7AF08C, ORANGE = 0xFFB040;

    // ---------------------------------------------------------------- every tick

    private static LivingEntity target;
    private static int locked, lost;
    private static float speed;

    /** Your surroundings from above: how high the ground is and its color. */
    private static final int N = 45;
    private static final int[][] HEIGHT = new int[N][N], COLOR = new int[N][N];
    private static BlockPos middle = BlockPos.ZERO;
    private static int mapAge = 99;

    private static List<BlockPos> ores = List.of();
    private static int oreLeft;

    public static void scan(List<BlockPos> found) { ores = found; oreLeft = 200; }

    public static void clear() { target = null; ores = List.of(); oreLeft = 0; mapAge = 99; }

    public static void tick(LocalPlayer p) {
        Loadout l = Loadout.of(p);
        if (oreLeft > 0) oreLeft--;
        speed = Mth.lerp(0.3f, speed, (float) new Vec3(p.getX() - p.xo, p.getY() - p.yo, p.getZ() - p.zo).length() * 20);
        if (l.isOn(Abilities.TARGET_SCAN)) aim(p); else target = null;
        if (l.isOn(Abilities.HOLO_MAP) && ++mapAge > 8) { mapAge = 0; survey(p); }
    }

    /** Whoever is closest to the middle of your view. Stays for a second after you look away. */
    private static void aim(LocalPlayer p) {
        Aim head = VRClient.head();
        Vec3 eye = head != null ? head.pos() : p.getEyePosition(), look = head != null ? head.dir() : p.getLookAngle();
        LivingEntity best = null;
        double off = 1;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(56), e -> e != p && e.isAlive() && !e.isInvisible() && !e.isSpectator())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length(), a = Math.acos(Math.clamp(to.normalize().dot(look), -1, 1)) / (0.07 + e.getBbHeight() * 0.5 / Math.max(1, d));
            if (a < off && d < 56 && p.hasLineOfSight(e)) { off = a; best = e; }
        }
        if (best != null) {
            if (best != target) { target = best; locked = 0; p.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BIT.value(), 0.12f, 1.9f); }
            lost = 0;
        } else if (target != null && ++lost > 20 || target != null && (target.isRemoved() || !target.isAlive())) target = null;
        locked++;
    }

    private static void survey(LocalPlayer p) {
        var level = p.level();
        middle = p.blockPosition();
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, middle.getX(), middle.getZ());
        boolean under = top > middle.getY() + 5; // a cave or a house: what's around you instead of the roof
        BlockPos.MutableBlockPos b = new BlockPos.MutableBlockPos();
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
            int x = middle.getX() + i - N / 2, z = middle.getZ() + j - N / 2, y;
            if (under) {
                y = middle.getY() + 3;
                while (y > middle.getY() - 14 && level.getBlockState(b.set(x, y - 1, z)).getMapColor(level, b).col == 0) y--;
                if (y == middle.getY() + 3) y = middle.getY() + 4; // solid all the way: a wall
            } else y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            HEIGHT[i][j] = Mth.clamp(y - middle.getY(), -12, 10);
            COLOR[i][j] = level.isLoaded(b.set(x, y - 1, z)) ? level.getBlockState(b).getMapColor(level, b).col : 0;
        }
    }

    // ---------------------------------------------------------------- every frame

    public static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, LocalPlayer p, float partial) {
        Loadout l = Loadout.of(p);
        if (l.isBare() && oreLeft <= 0) return;
        boolean first = VRClient.active() || Minecraft.getInstance().options.getCameraType().isFirstPerson();
        Draw d = new Draw(pose, buffers, camera);
        float time = p.tickCount + partial;
        boolean watch = false;
        Side wrist = Side.LEFT;
        for (Side s : Side.values()) if (l.gear(GearSlot.wrist(s)).is(ModContent.HOLO_WATCH.get())) { watch = true; wrist = s; }
        int glow = GearItem.glow(l, GearSlot.wrist(wrist), 0x5AD8FF), visor = GearItem.glow(l, GearSlot.HEAD, 0x5AD8FF);
        if (oreLeft > 0) ores(d, partial);
        if (watch || l.isOn(Abilities.VISOR_HUD)) marks(d, p, time);
        if (target != null && l.isOn(Abilities.TARGET_SCAN)) scanner(d, p, target, visor, partial, time);
        if (!first || Minecraft.getInstance().options.hideGui) return;
        double size = HeroConfig.HOLO_SIZE.get();
        Aim hand = VRClient.renderHand(wrist);
        if (l.isOn(Abilities.RADAR)) {
            if (hand != null) { double s = VRClient.worldScale(); radar(d, p, hand.pos().add(0, 0.13 * s, 0), 0.12 * s * size, true, glow, partial, time); }
            else radar(d, p, flat(d, 0.95 - 0.22 * (size - 1), 0.43 - 0.2 * (size - 1)), 0.2 * size * K, false, glow, partial, time);
        }
        if (l.isOn(Abilities.HOLO_MAP)) {
            if (hand != null) { double s = VRClient.worldScale(); map(d, p, hand.pos().add(0, (l.isOn(Abilities.RADAR) ? 0.42 : 0.2) * s, 0), 0.2 * s * size, true, glow, partial, time); }
            else map(d, p, flat(d, -0.9 + 0.25 * (size - 1), 0), 0.25 * size * K, false, glow, partial, time);
        }
        if (l.isOn(Abilities.VISOR_HUD)) visor(d, p, visor, partial, time);
    }

    /** On a flat screen everything is small and right in front of your eyes, so no wall gets in between. */
    private static final double K = 0.3;
    private static Vec3 flat(Draw d, double x, double y) {
        double wide = Minecraft.getInstance().getWindow().getWidth() / (double) Math.max(1, Minecraft.getInstance().getWindow().getHeight()) / (16 / 9.0);
        return d.cam.add(d.look.scale(K)).add(d.right.scale(x * wide * K)).add(d.up.scale(y * K));
    }

    private static int kind(Entity e, LocalPlayer p) {
        return e instanceof Enemy || e instanceof Mob m && m.isAggressive() ? RED : e instanceof Player ? BLUE : e instanceof Projectile ? ORANGE : GREEN;
    }

    /** Turns directions of the world into directions of a hologram. In your hand they're the same; flat, it's turned so that ahead is up. */
    private record Frame(Vec3 east, Vec3 up, Vec3 south) {
        Vec3 at(Vec3 c, double x, double y, double z) { return c.add(east.scale(x)).add(up.scale(y)).add(south.scale(z)); }

        static Frame of(Draw d, boolean real, double tilt) {
            if (real) return new Frame(new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1));
            Vec3 f = new Vec3(d.look.x, 0, d.look.z);
            f = f.lengthSqr() < 1e-6 ? new Vec3(d.up.x, 0, d.up.z).normalize() : f.normalize();
            Vec3 ahead = d.up.scale(Math.sin(tilt)).add(d.look.scale(Math.cos(tilt))), high = d.up.scale(Math.cos(tilt)).subtract(d.look.scale(Math.sin(tilt)));
            // east = f.x ahead + (its part to the right); right of f is (-f.z, f.x)
            return new Frame(ahead.scale(f.x).add(d.right.scale(-f.z)), high, ahead.scale(f.z).add(d.right.scale(f.x)));
        }
    }

    private static final double RANGE = 40;

    private static void radar(Draw d, LocalPlayer p, Vec3 c, double r, boolean real, int glow, float partial, float time) {
        Frame f = Frame.of(d, real, 0.95);
        double w = r * 0.012;
        // a dark plate, rings and a cross
        int n = 28;
        for (int i = 0; i < n; i += 2) d.quad(false, 0x70061420, c, Draw.round(c, f.east, f.south, i * Math.PI * 2 / n, r), Draw.round(c, f.east, f.south, (i + 1) * Math.PI * 2 / n, r), Draw.round(c, f.east, f.south, (i + 2) * Math.PI * 2 / n, r));
        Vec3 lift = f.up.scale(r * 0.01);
        c = c.add(lift);
        for (int i = 1; i <= 3; i++) d.circle(false, c, f.east, f.south, r * i / 3, i == 3 ? w * 1.5 : w * 0.7, n, Draw.solid(glow, i == 3 ? 230 : 110));
        d.line(false, f.at(c, -r, 0, 0), f.at(c, r, 0, 0), w * 0.5, Draw.solid(glow, 80));
        d.line(false, f.at(c, 0, 0, -r), f.at(c, 0, 0, r), w * 0.5, Draw.solid(glow, 80));
        // the sweep
        double turn = time * 0.09;
        for (int i = 0; i < 14; i++) d.quad(false, Draw.solid(glow, 120 - i * 8), c, Draw.round(c, f.east, f.south, turn - i * 0.07, r), Draw.round(c, f.east, f.south, turn - (i + 1) * 0.07, r), c);
        d.text(false, "N", f.at(c, 0, r * 0.06, -r * 1.12), r * 0.2, 0.5f, Draw.solid(0xFFFFFF, 230));
        Vec3 me = p.getPosition(partial);
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(RANGE, 24, RANGE), e -> (e instanceof LivingEntity && e.isAlive() || e instanceof Projectile) && !e.isSpectator() && !e.isInvisible())) {
            Vec3 o = e.getPosition(partial).subtract(me);
            double far = Math.hypot(o.x, o.z);
            if (far > RANGE) continue;
            // bright when the sweep has just gone over it
            double since = ((turn - Math.atan2(o.z, o.x)) % (Math.PI * 2) + Math.PI * 2) % (Math.PI * 2), bright = 0.45 + 0.55 * Math.exp(-since * 0.7);
            int color = Draw.alpha(Draw.solid(kind(e, p), 255), bright);
            double k = r / RANGE, h = Mth.clamp(o.y, -10, 10) * k * 1.6, s = r * (e instanceof Projectile ? 0.025 : e.getBbWidth() > 1.5 ? 0.075 : 0.05);
            Vec3 foot = f.at(c, o.x * k, 0, o.z * k), at = f.at(c, o.x * k, Math.max(0, h) + s, o.z * k);
            if (Math.abs(h) > r * 0.05) d.line(false, foot, at, w * 0.5, Draw.alpha(color, 0.6));
            d.rect(false, at, -s, -s, s, s, color);
        }
        for (var m : Waypoints.here()) {
            Vec3 o = m.at().subtract(me);
            double far = Math.hypot(o.x, o.z), k = r / Math.max(RANGE, far); // stays on the rim
            Vec3 at = f.at(c, o.x * k, r * 0.08, o.z * k);
            diamond(d, false, at, r * 0.075, Draw.solid(m.color(), 255));
        }
        // you, and where you look
        Vec3 look = real ? new Vec3(d.look.x, 0, d.look.z).normalize() : p.getViewVector(partial).multiply(1, 0, 1).normalize();
        Vec3 tip = f.at(c, look.x * r * 0.13, r * 0.02, look.z * r * 0.13), a = f.at(c, -look.z * r * 0.06 - look.x * r * 0.05, r * 0.02, look.x * r * 0.06 - look.z * r * 0.05), b = f.at(c, look.z * r * 0.06 - look.x * r * 0.05, r * 0.02, -look.x * r * 0.06 - look.z * r * 0.05);
        d.quad(false, 0xFFFFFFFF, tip, a, b, tip);
    }

    private static void diamond(Draw d, boolean through, Vec3 at, double s, int color) {
        d.quad(through, color, at.add(d.up.scale(s)), at.add(d.right.scale(s * 0.7)), at.subtract(d.up.scale(s)), at.subtract(d.right.scale(s * 0.7)));
    }

    private static void map(Draw d, LocalPlayer p, Vec3 c, double r, boolean real, int glow, float partial, float time) {
        Frame f = Frame.of(d, real, 0.85);
        double k = r / (N / 2.0), flicker = 0.93 + 0.07 * Math.sin(time * 0.9);
        Vec3 off = p.getPosition(partial).subtract(Vec3.atLowerCornerOf(middle));
        for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) {
            double x = i - N / 2 - off.x, z = j - N / 2 - off.z;
            if (Math.hypot(x + 0.5, z + 0.5) > N / 2.0 || COLOR[i][j] == 0) continue; // round, so it can turn
            double y = (HEIGHT[i][j] - off.y) * k, x0 = x * k, z0 = z * k, x1 = x0 + k, z1 = z0 + k;
            int top = tint(COLOR[i][j], glow, 1), side = tint(COLOR[i][j], glow, 0.62);
            int a = (int) (225 * flicker);
            d.quad(false, Draw.solid(top, a), f.at(c, x0, y, z0), f.at(c, x0, y, z1), f.at(c, x1, y, z1), f.at(c, x1, y, z0));
            // walls down to lower neighbors
            if (i + 1 < N && HEIGHT[i + 1][j] < HEIGHT[i][j]) wall(d, f, c, side, a, x1, z0, x1, z1, y, (HEIGHT[i + 1][j] - off.y) * k);
            if (i > 0 && HEIGHT[i - 1][j] < HEIGHT[i][j]) wall(d, f, c, side, a, x0, z0, x0, z1, y, (HEIGHT[i - 1][j] - off.y) * k);
            if (j + 1 < N && HEIGHT[i][j + 1] < HEIGHT[i][j]) wall(d, f, c, side, a, x0, z1, x1, z1, y, (HEIGHT[i][j + 1] - off.y) * k);
            if (j > 0 && HEIGHT[i][j - 1] < HEIGHT[i][j]) wall(d, f, c, side, a, x0, z0, x1, z0, y, (HEIGHT[i][j - 1] - off.y) * k);
        }
        d.circle(false, c, f.east, f.south, r * 1.06, r * 0.008, 40, Draw.solid(glow, 200));
        d.text(false, "N", f.at(c, 0, r * 0.06, -r * 1.2), r * 0.15, 0.5f, 0xE6FFFFFF);
        Vec3 me = p.getPosition(partial);
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(N / 2.0, 16, N / 2.0), e -> e instanceof LivingEntity && e.isAlive() && !e.isInvisible() && !e.isSpectator())) {
            Vec3 o = e.getPosition(partial).subtract(me);
            if (Math.hypot(o.x, o.z) < N / 2.0) d.rect(false, f.at(c, o.x * k, o.y * k + r * 0.03, o.z * k), -r * 0.022, -r * 0.022, r * 0.022, r * 0.022, Draw.solid(kind(e, p), 255));
        }
        for (var m : Waypoints.here()) {
            Vec3 o = m.at().subtract(me);
            double far = Math.hypot(o.x, o.z), q = far > N / 2.0 ? r / far : k;
            Vec3 at = f.at(c, o.x * q, Mth.clamp(o.y * k, -r * 0.4, r * 0.4), o.z * q);
            d.line(false, at, at.add(f.up.scale(r * 0.2)), r * 0.006, Draw.solid(m.color(), 220));
            diamond(d, false, at.add(f.up.scale(r * 0.24)), r * 0.05, Draw.solid(m.color(), 255));
        }
        // you: a pin
        double bob = r * (0.12 + 0.015 * Math.sin(time * 0.2));
        d.line(false, c, c.add(f.up.scale(bob)), r * 0.006, 0xFFFFFFFF);
        diamond(d, false, c.add(f.up.scale(bob + r * 0.04)), r * 0.045, 0xFFFFFFFF);
    }

    private static void wall(Draw d, Frame f, Vec3 c, int color, int a, double x0, double z0, double x1, double z1, double y, double low) {
        d.quad(false, Draw.solid(color, a), f.at(c, x0, y, z0), f.at(c, x0, low, z0), f.at(c, x1, low, z1), f.at(c, x1, y, z1));
    }

    private static int tint(int c, int glow, double k) {
        int out = 0;
        for (int s = 0; s <= 16; s += 8) out |= Mth.clamp((int) (((c >> s & 255) * 0.72 + (glow >> s & 255) * 0.28) * k), 0, 255) << s;
        return out;
    }

    // ---------------------------------------------------------------- scanner

    private static void scanner(Draw d, LocalPlayer p, LivingEntity e, int glow, float partial, float time) {
        AABB b = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
        Vec3 c = b.getCenter();
        double far = c.distanceTo(d.cam), in = 1 + 0.8 * Math.pow(1 - Mth.clamp((locked + partial) / 7, 0, 1), 2);
        double w = (b.getXsize() * 0.6 + 0.15) * in, h = (b.getYsize() * 0.5 + 0.15) * in, t = far * 0.0016 + 0.004, arm = Math.min(w, h) * 0.45;
        int kind = kind(e, p), color = Draw.solid(kind, 235);
        // towards you a bit, so it isn't inside them
        Vec3 at = c.add(d.cam.subtract(c).normalize().scale(Math.min(far * 0.3, b.getXsize() * 0.7)));
        for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) {
            Vec3 k = at.add(d.right.scale(sx * w)).add(d.up.scale(sy * h));
            d.line(false, k, k.subtract(d.right.scale(sx * arm)), t, color);
            d.line(false, k, k.subtract(d.up.scale(sy * arm)), t, color);
        }
        double s = Math.clamp(far * 0.028, 0.055, 0.6); // the height of a line of text
        double open = Mth.clamp((locked + partial - 4) / 6, 0, 1);
        if (open <= 0) return;
        String name = e.getDisplayName().getString();
        double wide = Math.max(10 * s, Minecraft.getInstance().font.width(name) * s / 9 + s), x = w + s * 1.4, y = Math.max(h, s * 1.5);
        Vec3 o = at.add(d.right.scale(x)).add(d.up.scale(y)).add(d.cam.subtract(at).normalize().scale(0.05));
        d.line(false, at.add(d.right.scale(w)).add(d.up.scale(h * 0.6)), o.subtract(d.up.scale(s)), t, Draw.solid(glow, 200));
        double tall = s * 5.4 * open;
        d.rect(false, o, 0, -tall, wide, 0, 0x90061420);
        d.rect(false, o, 0, -t * 2, wide, 0, Draw.solid(glow, 230));
        d.rect(false, o, 0, -tall, t * 2, 0, Draw.solid(glow, 230));
        if (open < 1) return;
        Vec3 z = d.cam.subtract(o).normalize().scale(0.02 + far * 0.002);
        d.text(false, name, o.add(z).add(d.right.scale(s * 0.5)).subtract(d.up.scale(s * 0.95)), s, 0, 0xFFFFFFFF);
        float hp = Mth.clamp(e.getHealth() / Math.max(1, e.getMaxHealth()), 0, 1);
        Vec3 bar = o.add(z).subtract(d.up.scale(s * 2.1));
        d.rect(false, bar, s * 0.5, -s * 0.28, wide - s * 0.5, s * 0.28, 0xB0202A34);
        d.rect(false, bar.add(z.scale(0.4)), s * 0.5, -s * 0.28, s * 0.5 + (wide - s) * hp, s * 0.28, Draw.solid(hp > 0.5 ? GREEN : hp > 0.25 ? ORANGE : RED, 255));
        d.text(false, String.format(Locale.ROOT, "%.0f/%.0f", Math.ceil(e.getHealth()), e.getMaxHealth()), o.add(z).add(d.right.scale(s * 0.5)).subtract(d.up.scale(s * 3.2)), s * 0.8, 0, Draw.solid(glow, 255));
        d.text(false, String.format(Locale.ROOT, "%.0f m", p.distanceTo(e)), o.add(z).add(d.right.scale(wide - s * 0.5)).subtract(d.up.scale(s * 3.2)), s * 0.8, 1, 0xFFE0F0FF);
        String what = net.minecraft.client.resources.language.I18n.get("holo.herovr." + (kind == RED ? "hostile" : kind == BLUE ? "player" : "peaceful"));
        d.text(false, what, o.add(z).add(d.right.scale(s * 0.5)).subtract(d.up.scale(s * 4.4)), s * 0.8, 0, Draw.solid(kind, 255));
        if (e.getArmorValue() > 0) d.text(false, net.minecraft.client.resources.language.I18n.get("holo.herovr.armor", e.getArmorValue()), o.add(z).add(d.right.scale(wide - s * 0.5)).subtract(d.up.scale(s * 4.4)), s * 0.8, 1, 0xFFB8C8D8);
    }

    // ---------------------------------------------------------------- visor

    private static void visor(Draw d, LocalPlayer p, int glow, float partial, float time) {
        boolean vr = VRClient.active();
        // in VR further away and closer to the middle, where you can read it
        double k = vr ? 1.3 : K, wide = vr ? 0.62 : 1, high = vr ? 0.62 : 1;
        Vec3 mid = d.cam.add(d.look.scale(k));
        int c = Draw.solid(glow, 220), dim = Draw.solid(glow, 120);
        double s = 0.036 * k * (vr ? 0.9 : 1);
        java.util.function.BiFunction<Double, Double, Vec3> at = (x, y) -> mid.add(d.right.scale(x * wide * k)).add(d.up.scale(y * high * k));
        // compass
        double yaw = Math.toDegrees(Math.atan2(-d.look.x, d.look.z)), y = 0.6, span = 60;
        String[] names = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        for (int a = 0; a < 360; a += 15) {
            double off = Mth.wrapDegrees(a - yaw);
            if (Math.abs(off) > span) continue;
            double x = off / span * 0.42, fade = 1 - Math.pow(Math.abs(off) / span, 3);
            boolean big = a % 45 == 0;
            Vec3 q = at.apply(x, y);
            d.rect(false, q, -0.0016 * k, big ? -0.02 * k : -0.012 * k, 0.0016 * k, 0, Draw.alpha(c, fade));
            if (big) d.text(false, names[a / 45], at.apply(x, y - 0.045 / high), s * (a % 90 == 0 ? 1 : 0.75), 0.5f, Draw.alpha(a == 180 ? 0xFFFF6A6A : 0xFFFFFFFF, fade));
        }
        diamond(d, false, at.apply(0.0, y + 0.018), 0.012 * k, 0xFFFFFFFF);
        for (var m : Waypoints.here()) {
            Vec3 o = m.at().subtract(d.cam);
            double off = Mth.clamp(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-o.x, o.z)) - yaw), -span, span);
            diamond(d, false, at.apply(off / span * 0.42, y + 0.018), 0.013 * k, Draw.solid(m.color(), 255));
        }
        // arcs round the middle that lean with you
        double lean = Math.atan2(d.right.y, d.up.y);
        for (int side = -1; side <= 1; side += 2) for (int i = -4; i < 4; i++) {
            double a0 = (side > 0 ? 0 : Math.PI) + i * 0.08, a1 = a0 + 0.08;
            d.line(false, Draw.round(mid, d.right, d.up, a0, 0.2 * k), Draw.round(mid, d.right, d.up, a1, 0.2 * k), 0.0016 * k, dim);
        }
        for (int side = -1; side <= 1; side += 2) d.line(false, Draw.round(mid, d.right, d.up, -lean + (side > 0 ? 0 : Math.PI), 0.215 * k), Draw.round(mid, d.right, d.up, -lean + (side > 0 ? 0 : Math.PI), 0.25 * k), 0.003 * k, c);
        // speed on the left, height on the right, with bars
        gauge(d, at.apply(-0.36, 0.0), k, speed / 40, c, dim, -1);
        gauge(d, at.apply(0.36, 0.0), k, (p.getY() - p.level().getMinBuildHeight()) / (p.level().getMaxBuildHeight() - p.level().getMinBuildHeight()), c, dim, 1);
        d.text(false, String.format(Locale.ROOT, "%.0f", speed), at.apply(-0.40, 0.015), s, 1, 0xFFFFFFFF);
        d.text(false, "m/s", at.apply(-0.40, -0.025), s * 0.65, 1, c);
        d.text(false, String.format(Locale.ROOT, "%.0f", p.getY()), at.apply(0.40, 0.015), s, 0, 0xFFFFFFFF);
        d.text(false, "Y", at.apply(0.40, -0.025), s * 0.65, 0, c);
        // place, time, health
        long day = p.level().getDayTime() % 24000;
        BlockPos b = p.blockPosition();
        String biome = p.level().getBiome(b).unwrapKey().map(x -> net.minecraft.client.resources.language.I18n.get(net.minecraft.Util.makeDescriptionId("biome", x.location()))).orElse("");
        d.text(false, b.getX() + "  " + b.getZ(), at.apply(-0.42, 0.52), s * 0.8, 1, 0xFFE0F0FF);
        d.text(false, biome, at.apply(-0.42, 0.48), s * 0.65, 1, c);
        d.text(false, String.format(Locale.ROOT, "%02d:%02d", (day / 1000 + 6) % 24, day % 1000 * 60 / 1000), at.apply(vr ? 0.42 : 0.46, 0.52), s * 0.8, 0, 0xFFE0F0FF);
        float hp = p.getHealth() / p.getMaxHealth();
        if (hp <= 0.35f && Math.sin(time * 0.5) > 0) d.text(false, net.minecraft.client.resources.language.I18n.get("holo.herovr.low"), at.apply(0.0, -0.3), s * 1.1, 0.5f, 0xFFFF5A4A);
        // what's coming at you from where you can't see it
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().inflate(14), e -> e instanceof Enemy && e.isAlive() && !e.isInvisible())) {
            Vec3 o = e.position().subtract(p.position());
            double a = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-o.x, o.z)) - yaw);
            if (Math.abs(a) < 50) continue;
            double t = Math.toRadians(90 - a), near = 1 - o.length() / 16;
            Vec3 q = Draw.round(mid, d.right, d.up, t, 0.29 * k), out = Draw.round(Vec3.ZERO, d.right, d.up, t, 1), side = Draw.round(Vec3.ZERO, d.right, d.up, t + Math.PI / 2, 1);
            Vec3 tip = q.add(out.scale(0.028 * k));
            d.quad(false, Draw.solid(RED, (int) (90 + 160 * Math.clamp(near, 0, 1))), tip, q.add(side.scale(0.02 * k)), q.subtract(side.scale(0.02 * k)), tip);
        }
    }

    private static void gauge(Draw d, Vec3 at, double k, double v, int c, int dim, int side) {
        v = Mth.clamp(v, 0, 1);
        d.rect(false, at, -0.002 * k, -0.12 * k, 0.002 * k, 0.12 * k, dim);
        for (int i = 0; i <= 8; i++) d.rect(false, at.add(d.up.scale((i * 0.03 - 0.12) * k)), side > 0 ? 0 : -0.012 * k, -0.001 * k, side > 0 ? 0.012 * k : 0, 0.001 * k, dim);
        d.rect(false, at.subtract(d.look.scale(0.002 * k)), -0.005 * k, -0.12 * k, 0.005 * k, (-0.12 + 0.24 * v) * k, c);
    }

    // ---------------------------------------------------------------- in the world

    private static void marks(Draw d, LocalPlayer p, float time) {
        for (var m : Waypoints.here()) {
            Vec3 to = m.at().add(0, 1.6, 0).subtract(d.cam);
            double far = to.length();
            Vec3 at = far > 60 ? d.cam.add(to.scale(60 / far)) : d.cam.add(to); // still there when it's too far to draw
            double s = Math.clamp(Math.min(far, 60) * 0.022, 0.12, 1.4);
            if (far < 90) for (int i = 0; i < 6; i++) d.line(true, m.at().add(0, i * 4, 0), m.at().add(0, i * 4 + 4, 0), 0.03 + far * 0.001, Draw.solid(m.color(), 120 - i * 19));
            if (far < 60) d.circle(true, m.at().add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.6 + 0.15 * Math.sin(time * 0.15), 0.02 + far * 0.0006, 20, Draw.solid(m.color(), 190));
            diamond(d, true, at, s * 1.2, Draw.solid(m.color(), 230));
            d.text(true, String.valueOf(m.number()), at, s, 0.5f, 0xFF101820);
            d.text(true, String.format(Locale.ROOT, "%.0f m", p.position().distanceTo(m.at())), at.subtract(d.up.scale(s * 1.9)), s * 0.8, 0.5f, 0xFFFFFFFF);
        }
    }

    private static void ores(Draw d, float partial) {
        double show = Math.min(1, Math.min(oreLeft - partial, 200 - oreLeft + partial) / 12);
        for (BlockPos b : ores) {
            var s = Minecraft.getInstance().level.getBlockState(b);
            String n = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
            if (s.isAir()) continue;
            int c = n.contains("diamond") ? 0x5AF0F0 : n.contains("emerald") ? 0x3AF07A : n.contains("gold") ? 0xFFD94A : n.contains("redstone") ? 0xFF3A3A : n.contains("lapis") ? 0x4A6AFF : n.contains("copper") ? 0xFF9A5A : n.contains("iron") ? 0xF0C8A8 : n.contains("coal") ? 0x9098A0 : n.contains("debris") ? 0xC07A5A : 0xFFFFFF;
            int line = Draw.solid(c, (int) (230 * show));
            Vec3 o = Vec3.atLowerCornerOf(b);
            double w = 0.012 + o.distanceTo(d.cam) * 0.0011;
            for (int i = 0; i < 4; i++) { // twelve edges
                double p = i & 1, q = i >> 1;
                d.line(true, o.add(0, p, q), o.add(1, p, q), w, line);
                d.line(true, o.add(p, 0, q), o.add(p, 1, q), w, line);
                d.line(true, o.add(p, q, 0), o.add(p, q, 1), w, line);
            }
            Vec3 m = o.add(0.5, 0.5, 0.5);
            d.rect(true, m, -0.22, -0.22, 0.22, 0.22, Draw.solid(c, (int) (90 * show)));
        }
    }
}
