package dev.herovr.client.swing;

import dev.herovr.HeroConfig;
import dev.herovr.client.Flight;
import dev.herovr.client.PowerInput;
import dev.herovr.client.VRClient;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Web swinging, one line per wrist. Grown out of ChaosSuper's Swing Line: a line only ever pulls, so you fall, it
 * catches you and you arc through the bottom; lines snag on corners and unwrap again; two at once both hold you.
 * New here: you keep far more of your speed (air drag is undone while swinging and after letting go), the bottom of
 * each arc gives a push, you are turned along with the curve, and in VR you can yank yourself along a line.
 */
public final class Swing {
    private Swing() {}

    public static final class Line {
        public final Side side;
        /** The anchor first, then every corner it has caught on. */
        public final List<Vec3> pts = new ArrayList<>();
        double length;
        public int age;
        int yankWait;
        Line(Side side) { this.side = side; }
        public boolean on() { return !pts.isEmpty(); }
        Vec3 pivot() { return pts.get(pts.size() - 1); }
    }

    public static final Line[] LINES = {new Line(Side.LEFT), new Line(Side.RIGHT)};
    /** Everyone else's: entity id -> lines by side. */
    public static final Map<Integer, Map<Side, List<Vec3>>> OTHERS = new HashMap<>();

    /** Degrees per tick the view is turning with the swing; read by BodyMotion. */
    public static float turnRate;
    private static Vec3 lastDir = Vec3.ZERO;

    public static boolean swinging() { return LINES[0].on() || LINES[1].on(); }

    public static void receive(Net.Line l) {
        if (l.points().isEmpty()) {
            var m = OTHERS.get(l.entityId());
            if (m != null) { m.remove(l.side()); if (m.isEmpty()) OTHERS.remove(l.entityId()); }
        } else OTHERS.computeIfAbsent(l.entityId(), k -> new HashMap<>()).put(l.side(), l.points());
    }

    public static void clear() {
        for (Line l : LINES) l.pts.clear();
        OTHERS.clear();
        turnRate = 0;
        zipTo = null;
    }

    private static BlockHitResult ray(LocalPlayer p, Vec3 from, Vec3 dir, double range) {
        BlockHitResult h = p.level().clip(new ClipContext(from, from.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return h.getType() == HitResult.Type.BLOCK ? h : null;
    }

    /** Where you aim, or (aim assist) the best anchor in a cone above and around it. */
    private static Vec3 findAnchor(LocalPlayer p, Side side) {
        Aim a = PowerInput.aim(p, side);
        Vec3 from = a.pos();
        BlockHitResult b = ray(p, from, a.dir(), 72);
        if (b != null) return b.getLocation();
        if (!HeroConfig.AIM_ASSIST.get()) return null;
        float yaw = (float) Math.toDegrees(Math.atan2(-a.dir().x, a.dir().z));
        float pitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(a.dir().y, -1, 1)));
        // two webs land either side of you, so they pull you down the middle
        float lean = side == Side.RIGHT ? 6 : -6;
        Vec3 best = null;
        double bestScore = -1e9;
        for (int dp = -10; dp <= 45; dp += 8) for (int dy = -32; dy <= 32; dy += 8) {
            BlockHitResult h = ray(p, from, Vec3.directionFromRotation(Mth.clamp(pitch - dp, -89, 89), yaw + dy), 64);
            if (h == null) continue;
            double up = h.getLocation().y - from.y, d = h.getLocation().distanceTo(from);
            if (up < 2 || d < 5) continue;
            double score = Math.min(d, 35) + up * 0.4 - Math.abs(dy - lean) * 0.3 - Math.abs(dp) * 0.15;
            if (score > bestScore) { bestScore = score; best = h.getLocation(); }
        }
        return best;
    }

    public static void fire(LocalPlayer p, Side side) {
        Line l = LINES[side.ordinal()];
        Vec3 a = findAnchor(p, side);
        if (a == null) {
            p.playSound(SoundEvents.DISPENSER_FAIL, 0.6f, 1.8f);
            VRClient.rumble(side, 0.05f, 0.2f);
            return;
        }
        if (!swinging()) lastDir = Vec3.ZERO;
        l.pts.clear();
        l.pts.add(a);
        l.length = Math.max(3, a.distanceTo(p.getEyePosition()) * 0.88);
        l.age = 0;
        l.yankWait = 6;
        p.playSound(SoundEvents.FISHING_BOBBER_THROW, 1f, 1.7f);
        p.playSound(SoundEvents.SLIME_BLOCK_PLACE, 0.5f, 1.6f);
        VRClient.rumble(side, 0.08f, 0.9f);
        sync(l);
    }

    private static void sync(Line l) {
        PacketDistributor.sendToServer(new Net.Line(0, l.side, new ArrayList<>(l.pts)));
    }

    /** Straight to where you aim, no swinging. */
    public static void zip(LocalPlayer p, Side side) {
        Vec3 a = findAnchor(p, side);
        if (a == null) {
            p.playSound(SoundEvents.DISPENSER_FAIL, 0.6f, 1.8f);
            return;
        }
        // tells the server a web went out (fall safety) and shows it to everyone for a moment
        PacketDistributor.sendToServer(new Net.Line(0, side, List.of(a)));
        PacketDistributor.sendToServer(new Net.Line(0, side, List.of()));
        dev.herovr.client.Beams.add(PowerInput.aim(p, side).pos(), a, 0xFFF2F4FA, 0.03f, 8);
        launch(p, a);
        VRClient.rumble(side, 0.12f, 1f);
    }

    /** Where a zip is headed (null = not zipping), how fast, and for how long. */
    private static Vec3 zipTo;
    private static double zipSpeed;
    private static int zipTicks;

    private static void launch(LocalPlayer p, Vec3 at) {
        zipTo = at;
        zipSpeed = Math.min(HeroConfig.SWING_MAX_SPEED.get(), 1.1 + at.distanceTo(p.getEyePosition()) * 0.05);
        zipTicks = 0;
        if (p.onGround()) p.setDeltaMovement(p.getDeltaMovement().add(0, 0.42, 0));
        p.playSound(SoundEvents.CROSSBOW_SHOOT, 0.8f, 1.6f);
    }

    /** Straight at the target, then a little hop with most of the speed gone, so you land there instead of flying past. */
    private static void zipping(LocalPlayer p) {
        Vec3 to = zipTo.subtract(p.getEyePosition());
        double d = to.length();
        boolean there = d < 1.5 + zipSpeed * 0.8, stuck = zipTicks > 3 && (p.horizontalCollision || p.onGround());
        if (there || stuck || ++zipTicks > 60) {
            zipTo = null;
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x * 0.25, there || stuck ? 0.45 : v.y * 0.5, v.z * 0.25);
            return;
        }
        p.setDeltaMovement(to.scale(zipSpeed / d));
        p.fallDistance = 0;
    }

    private static double caught(Line l) {
        double d = 0;
        for (int i = 1; i < l.pts.size(); i++) d += l.pts.get(i - 1).distanceTo(l.pts.get(i));
        return d;
    }

    /** Snagging on blocks in the way, and unwrapping once you can see the corner before again. */
    private static void wrap(LocalPlayer p, Line l, Vec3 eye) {
        boolean changed = false;
        while (l.pts.size() > 1) {
            Vec3 dir = l.pts.get(l.pts.size() - 2).subtract(eye);
            double d = dir.length();
            if (d < 0.5 || ray(p, eye, dir.scale(1 / d), d - 0.35) != null) break;
            l.pts.remove(l.pts.size() - 1);
            changed = true;
        }
        Vec3 pivot = l.pivot();
        Vec3 dir = pivot.subtract(eye);
        double d = dir.length();
        if (d > 0.8 && l.pts.size() < 20) {
            BlockHitResult h = ray(p, eye, dir.scale(1 / d), d - 0.4);
            if (h != null) {
                Vec3 n = Vec3.atLowerCornerOf(h.getDirection().getNormal());
                Vec3 corner = h.getLocation().add(n.scale(0.12)).add(eye.subtract(h.getLocation()).normalize().scale(0.05));
                if (corner.distanceToSqr(pivot) > 0.09) {
                    l.pts.add(corner);
                    changed = true;
                    p.playSound(SoundEvents.WOOL_STEP, 0.4f, 1.6f);
                }
            }
        }
        if (changed) sync(l);
    }

    public static void tick(LocalPlayer p) {
        if (!swinging()) {
            turnRate *= 0.7f;
            if (zipTo != null) zipping(p);
            return;
        }
        zipTo = null;
        double momentum = HeroConfig.SWING_MOMENTUM.get(), max = HeroConfig.SWING_MAX_SPEED.get();
        Vec3 eye = p.getEyePosition();
        Vec3 v = p.getDeltaMovement();
        // hardly any air drag on a web, a bit more the faster you go
        if (!p.onGround()) {
            double flat = Math.sqrt(v.x * v.x + v.z * v.z);
            double keep = Mth.lerp(Math.min(1, momentum), Flight.AIR, 0.995 - 0.012 * Math.max(0, flat / max - 0.6));
            v = Flight.drag(v, keep);
        }
        int count = 0;
        double tension = 0;
        Vec3 pull = Vec3.ZERO;
        for (Line l : LINES) {
            if (!l.on()) continue;
            l.age++;
            if (l.age > 3) wrap(p, l, eye);
            Vec3 d = l.pivot().subtract(eye);
            double dist = d.length(), fixed = caught(l);
            if (dist + fixed > 130) { drop(p, l); continue; }
            Vec3 dir = d.scale(1 / Math.max(dist, 1e-4));
            l.length = Math.max(fixed + 2.5, l.length - (p.input.shiftKeyDown ? 0.7 : 0.06));
            double free = l.length - fixed;
            if (dist > free) {
                double out = v.dot(dir);
                if (out < 0) {
                    // the line turns you instead of stopping you: speed along it becomes speed around it
                    double before = v.length();
                    Vec3 along = v.subtract(dir.scale(out));
                    if (along.lengthSqr() > 1e-4) {
                        double kept = Mth.lerp(0.75 * Math.min(1, momentum), along.length(), before);
                        v = along.normalize().scale(kept);
                    } else v = along;
                    tension = Math.max(tension, -out);
                }
                v = v.add(dir.scale(Math.min(0.5, (dist - free) * 0.25)));
            }
            v = v.add(yank(p, l, dir));
            pull = pull.add(dir);
            count++;
        }
        if (count == 0) return;
        Vec3 up = pull.lengthSqr() > 1e-6 ? pull.normalize() : new Vec3(0, 1, 0);
        if (p.onGround()) v = v.add(up.scale(0.2)).add(0, 0.25, 0);
        // steer with your head; the bottom of the arc, straight under the anchor, is where a push counts most
        Aim head = VRClient.head();
        Vec3 look = head != null ? head.dir() : p.getLookAngle();
        Vec3 steer = new Vec3(look.x, 0, look.z);
        if (steer.lengthSqr() > 1e-4) {
            double push = 0.045 + (up.y > 0.7 ? 0.03 : 0);
            if (up.y > 0.6 && v.y < 0.1) push += 0.035 * momentum;
            v = v.add(steer.normalize().scale(push));
        }
        double sp = v.length();
        if (sp > max) v = v.scale(max / sp);
        p.setDeltaMovement(v);
        p.fallDistance = 0;
        turn(v);
        if (tension > 0.15 && p.tickCount % 3 == 0) for (Line l : LINES) if (l.on()) VRClient.rumble(l.side, 0.05f, (float) Math.min(0.7, tension));
        if (p.tickCount % 4 == 0 && sp > 0.9) p.playSound(SoundEvents.ELYTRA_FLYING, (float) Math.min(0.25, sp * 0.08), 1.4f);
    }

    /** VR: pull your hand back sharply, away from the anchor, and you shoot along the line. */
    private static Vec3 yank(LocalPlayer p, Line l, Vec3 dir) {
        if (--l.yankWait > 0 || !HeroConfig.VR_YANK.get() || !VRClient.standing()) return Vec3.ZERO;
        double pull = -VRClient.handVelocity(l.side).dot(dir) / VRClient.worldScale();
        if (pull < 0.09) return Vec3.ZERO;
        l.yankWait = 14;
        l.length = Math.max(caught(l) + 2.5, l.length - 3);
        p.playSound(SoundEvents.CROSSBOW_SHOOT, 0.6f, 1.8f);
        VRClient.rumble(l.side, 0.15f, 1f);
        return dir.scale(Math.min(1.1, 0.45 + pull * 3)).add(0, 0.12, 0);
    }

    /** How fast your path is curving, sideways. Swinging back the other way (a sudden flip) doesn't count, so you aren't spun round. */
    private static void turn(Vec3 v) {
        Vec3 flat = new Vec3(v.x, 0, v.z);
        float want = 0;
        if (flat.length() > 0.35) {
            Vec3 now = flat.normalize();
            if (lastDir.lengthSqr() > 0.5) {
                double deg = Math.toDegrees(Math.atan2(lastDir.x * now.z - lastDir.z * now.x, lastDir.dot(now)));
                if (Math.abs(deg) < 25) want = (float) Mth.clamp(deg, -7, 7);
            }
            lastDir = now;
        } else lastDir = Vec3.ZERO;
        turnRate += (want - turnRate) * 0.4f;
    }

    private static void drop(LocalPlayer p, Line l) {
        l.pts.clear();
        sync(l);
    }

    public static void letGo(LocalPlayer p, Side side) {
        Line l = LINES[side.ordinal()];
        if (!l.on()) return;
        Vec3 pivot = l.pivot();
        boolean other = LINES[1 - side.ordinal()].on();
        if (l.age < 5) launch(p, pivot);
        else if (!other && p.getDeltaMovement().length() > 0.4) {
            // the fling: forward and up, more the faster you were going
            Vec3 v = p.getDeltaMovement(), flat = new Vec3(v.x, 0, v.z);
            double m = HeroConfig.SWING_MOMENTUM.get();
            if (flat.lengthSqr() > 1e-4) v = v.add(flat.normalize().scale(0.3 + 0.12 * m * flat.length()));
            p.setDeltaMovement(v.add(0, 0.42 + 0.1 * m * Math.min(2, v.length()), 0));
            p.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.5f);
        }
        VRClient.rumble(side, 0.05f, 0.5f);
        if (zipTo == null) Flight.coast();
        drop(p, l);
    }
}
