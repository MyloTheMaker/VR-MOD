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
 * each arc gives a push, you are turned along with the curve, and in VR a web just holds you until you pull your arm back.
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
        /** How far the arm has been pulled back in one go. */
        double pulled;
        /** A zip web: pulling launches you all the way to it. */
        boolean zip;
        /** It has really carried you (pulled tight or launched you), so letting go may fling you. */
        boolean used;
        /** Its own hand's grip is on it, and the other hand, if that has grabbed it. */
        public boolean held;
        public Side helper;
        double hauled;
        Line(Side side) { this.side = side; }
        public boolean on() { return !pts.isEmpty(); }
        public Vec3 pivotPoint() { return pivot(); }
        Vec3 pivot() { return pts.get(pts.size() - 1); }
    }

    /** From the upgrades of whatever shoots it: a web shooter or a grapple launcher. */
    private static double reach(LocalPlayer p, Side side) { return Math.min(2.6, Math.max(dev.herovr.gear.Upgrades.range(p, dev.herovr.ability.Abilities.WEB_SWING, side), dev.herovr.gear.Upgrades.range(p, dev.herovr.ability.Abilities.GRAPPLE, side)) * (dev.herovr.gear.Upgrades.on(p, side) ? 1.2 : 1)); }
    private static double fast(LocalPlayer p, Side side) { return Math.max(dev.herovr.gear.Upgrades.speed(p, dev.herovr.ability.Abilities.WEB_SWING, side), Math.max(dev.herovr.gear.Upgrades.speed(p, dev.herovr.ability.Abilities.WEB_ZIP, side), dev.herovr.gear.Upgrades.speed(p, dev.herovr.ability.Abilities.GRAPPLE, side))); }

    public static final Line[] LINES = {new Line(Side.LEFT), new Line(Side.RIGHT)};
    /** Everyone else's: entity id -> lines by side. */
    public static final Map<Integer, Map<Side, List<Vec3>>> OTHERS = new HashMap<>();

    /** Degrees per tick the view is turning with the swing; read by BodyMotion. */
    public static float turnRate;
    private static Vec3 lastDir = Vec3.ZERO;

    public static boolean zipping() { return zipTo != null; }
    public static boolean swinging() { return LINES[0].on() || LINES[1].on(); }

    public static void receive(Net.Line l) {
        if (l.points().isEmpty()) {
            var m = OTHERS.get(l.entityId());
            if (m != null) { m.remove(l.side()); if (m.isEmpty()) OTHERS.remove(l.entityId()); }
        } else {
            var me = net.minecraft.client.Minecraft.getInstance().player;
            var old = OTHERS.get(l.entityId());
            if (me != null && (old == null || !old.containsKey(l.side()))) splat(me, l.points().get(0));
            OTHERS.computeIfAbsent(l.entityId(), k -> new HashMap<>()).put(l.side(), l.points());
        }
    }

    public static void clear() {
        for (Line l : LINES) { l.pts.clear(); l.helper = null; l.held = false; }
        Tumble.clear();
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
        double far = reach(p, side);
        BlockHitResult b = ray(p, from, a.dir(), 72 * far);
        if (b != null) return b.getLocation();
        if (!HeroConfig.AIM_ASSIST.get()) return null;
        float yaw = (float) Math.toDegrees(Math.atan2(-a.dir().x, a.dir().z));
        float pitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(a.dir().y, -1, 1)));
        // two webs land either side of you, so they pull you down the middle
        float lean = side == Side.RIGHT ? 6 : -6;
        Vec3 best = null;
        double bestScore = -1e9;
        for (int dp = -10; dp <= 45; dp += 8) for (int dy = -32; dy <= 32; dy += 8) {
            BlockHitResult h = ray(p, from, Vec3.directionFromRotation(Mth.clamp(pitch - dp, -89, 89), yaw + dy), 64 * far);
            if (h == null) continue;
            double up = h.getLocation().y - from.y, d = h.getLocation().distanceTo(from);
            if (up < 2 || d < 5) continue;
            double score = Math.min(d, 35) + up * 0.4 - Math.abs(dy - lean) * 0.3 - Math.abs(dp) * 0.15;
            if (score > bestScore) { bestScore = score; best = h.getLocation(); }
        }
        return best;
    }

    /** Webs that wait for your arm: only with real hands. */
    private static boolean pullMode() { return HeroConfig.VR_PULL.get() && VRClient.standing(); }

    public static void fire(LocalPlayer p, Side side) { attach(p, side, false); }

    private static void attach(LocalPlayer p, Side side, boolean zip) {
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
        l.length = Math.max(3, a.distanceTo(p.getEyePosition()) * (pullMode() ? 1 : 0.88));
        l.age = 0;
        l.yankWait = 3;
        l.pulled = 0;
        l.zip = zip;
        l.used = false;
        p.playSound(SoundEvents.FISHING_BOBBER_THROW, 1f, 1.7f);
        p.playSound(SoundEvents.SLIME_BLOCK_PLACE, 0.5f, 1.6f);
        VRClient.rumble(side, 0.08f, 0.9f);
        splat(p, a);
        sync(l);
    }

    /** Web sticking to whatever it hit. */
    private static void splat(LocalPlayer near, Vec3 at) {
        var web = new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState());
        for (int i = 0; i < 10; i++) near.level().addParticle(web, true, at.x, at.y, at.z, near.getRandom().nextGaussian() * 0.1, near.getRandom().nextGaussian() * 0.1, near.getRandom().nextGaussian() * 0.1);
    }

    private static void sync(Line l) {
        PacketDistributor.sendToServer(new Net.Line(0, l.side, new ArrayList<>(l.pts)));
    }

    /** Straight to where you aim, no swinging. In VR the web sticks first and you pull to go. */
    public static void zip(LocalPlayer p, Side side) {
        if (pullMode()) {
            attach(p, side, true); // and then it's up to your arm
            return;
        }
        Vec3 a = findAnchor(p, side);
        if (a == null) {
            p.playSound(SoundEvents.DISPENSER_FAIL, 0.6f, 1.8f);
            return;
        }
        // tells the server a web went out (fall safety) and shows it to everyone for a moment
        PacketDistributor.sendToServer(new Net.Line(0, side, List.of(a)));
        PacketDistributor.sendToServer(new Net.Line(0, side, List.of()));
        dev.herovr.client.Beams.add(PowerInput.aim(p, side).pos(), a, 0xFF000000 | dev.herovr.gear.GearItem.glow(dev.herovr.gear.Loadout.of(p), dev.herovr.gear.GearSlot.wrist(side), 0xF5F5FA), 0.03f, 8);
        launch(p, a, fast(p, side));
        VRClient.rumble(side, 0.12f, 1f);
    }

    /** Where a zip is headed (null = not zipping), how fast, and for how long. */
    private static Vec3 zipTo;
    private static double zipSpeed;
    private static int zipTicks;

    private static void launch(LocalPlayer p, Vec3 at, double fast) {
        zipTo = at;
        zipSpeed = Math.min(HeroConfig.SWING_MAX_SPEED.get(), (1.1 + at.distanceTo(p.getEyePosition()) * 0.05) * fast);
        zipTicks = 0;
        if (p.onGround()) p.setDeltaMovement(p.getDeltaMovement().add(0, 0.42, 0));
        p.playSound(SoundEvents.CROSSBOW_SHOOT, 0.8f, 1.6f);
    }

    /** Straight at the target, then a little hop with most of the speed gone, so you land there instead of flying past. */
    private static void zipping(LocalPlayer p) {
        Vec3 to = zipTo.subtract(p.getEyePosition());
        double d = to.length();
        boolean there = d < 1.5 + zipSpeed * 0.8, stuck = zipTicks > 3 && (p.horizontalCollision || p.onGround());
        if (there || stuck || ++zipTicks > 90) {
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
            Tumble.tick(p, null);
            return;
        }
        zipTo = null;
        double momentum = HeroConfig.SWING_MOMENTUM.get(), max = HeroConfig.SWING_MAX_SPEED.get();
        boolean pullMode = pullMode();
        Vec3 eye = p.getEyePosition();
        Vec3 v = p.getDeltaMovement();
        // hardly any air drag on a web, a bit more the faster you go
        if (!p.onGround()) {
            double flat = Math.sqrt(v.x * v.x + v.z * v.z);
            double keep = Mth.lerp(Math.min(1, momentum), Flight.AIR, 0.995 - 0.012 * Math.max(0, flat / max - 0.6));
            v = Flight.drag(v, keep);
        }
        boolean launched = false, hauling = false;
        int count = 0;
        double tension = 0;
        Vec3 pull = Vec3.ZERO;
        for (Line l : LINES) {
            if (!l.on()) continue;
            l.age++;
            if (l.age > 3) wrap(p, l, eye);
            Vec3 d = l.pivot().subtract(eye);
            double dist = d.length(), fixed = caught(l);
            if (dist + fixed > 130 * Math.max(1, reach(p, l.side) * 0.8)) { drop(p, l); continue; }
            Vec3 dir = d.scale(1 / Math.max(dist, 1e-4));
            l.length = Math.max(fixed + 2.5, l.length - (p.input.shiftKeyDown ? 0.7 * fast(p, l.side) : pullMode ? 0 : 0.06));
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
                    if (-out > 0.05) l.used = true;
                }
                v = v.add(dir.scale(Math.min(0.5, (dist - free) * 0.25)));
            }
            double haul = haul(l, dir);
            if (haul > 0) {
                l.length = Math.max(fixed + 1.4, Math.min(l.length, dist + fixed) - haul * 1.8);
                hauling = l.used = true;
            }
            double yank = Math.max(yank(l, dir), helperYank(l, haul));
            if (yank > 0) {
                p.playSound(SoundEvents.CROSSBOW_SHOOT, 0.6f, 1.8f);
                VRClient.rumble(l.side, 0.15f, 1f);
                if (l.zip) {
                    Vec3 at = l.pivot();
                    drop(p, l);
                    launch(p, at, fast(p, l.side));
                    zipSpeed = Math.min(max, zipSpeed * Mth.clamp(0.8 + yank * 3, 0.9, 1.4));
                    continue;
                }
                l.length = Math.max(fixed + 2.5, Math.min(l.length, dist + fixed) - 4);
                // a pull that's going up cancels your fall first, so it always feels like it did something
                if (dir.y > 0 && v.y < 0) v = new Vec3(v.x, v.y * 0.3, v.z);
                v = v.add(dir.scale(Math.min(1.7, 0.6 + yank * 6))).add(0, p.onGround() ? 0.4 : 0.12, 0);
                launched = l.used = true;
            }
            pull = pull.add(dir);
            count++;
        }
        if (count == 0) { Tumble.tick(p, null); return; }
        // standing around with a loose web: it does nothing until you pull
        if (pullMode && p.onGround() && !launched && !hauling && !p.input.shiftKeyDown) {
            lastDir = Vec3.ZERO;
            turnRate *= 0.7f;
            Tumble.tick(p, null);
            return;
        }
        Vec3 up = pull.lengthSqr() > 1e-6 ? pull.normalize() : new Vec3(0, 1, 0);
        if (p.onGround() && !launched) v = v.add(up.scale(0.2)).add(0, 0.25, 0);
        // steer with your head; the bottom of the arc, straight under the anchor, is where a push counts most
        Aim head = VRClient.head();
        Vec3 look = head != null ? head.dir() : Tumble.look(p);
        Vec3 steer = new Vec3(look.x, 0, look.z);
        if (HeroConfig.FLIPPING.get() && up.y < 0.35 && v.length() > 1) {
            // over the top: mostly carried by your speed
            v = v.add(v.normalize().scale(0.05)).add(0, 0.05, 0);
        } else if (steer.lengthSqr() > 1e-4) {
            double push = 0.045 + (up.y > 0.7 ? 0.03 : 0);
            if (up.y > 0.6 && v.y < 0.1) push += 0.035 * momentum;
            v = v.add(steer.normalize().scale(push));
        }
        double sp = v.length();
        if (sp > max) v = v.scale(max / sp);
        p.setDeltaMovement(v);
        p.fallDistance = 0;
        if (Tumble.wild()) turnRate *= 0.7f; else turn(v);
        boolean carried = false;
        for (Line l : LINES) carried |= l.on() && (l.used || !pullMode);
        Tumble.tick(p, carried ? up : null);
        if (tension > 0.15 && p.tickCount % 3 == 0) for (Line l : LINES) if (l.on()) VRClient.rumble(l.side, 0.05f, (float) Math.min(0.7, tension));
    }

    /**
     * VR: how fast you're pulling (blocks per tick) at the moment a pull has gone far enough to launch you, otherwise 0.
     * Only your arm counts, not your body flying through the air, and each launch needs a fresh pull.
     */
    private static double yank(Line l, Vec3 dir) {
        if (!VRClient.standing()) return 0;
        double pull = -VRClient.handVelocity(l.side).dot(dir) / VRClient.worldScale();
        if (--l.yankWait > 0 || pull < 0.012) { l.pulled = 0; return 0; }
        l.pulled += pull;
        VRClient.rumble(l.side, 0.03f, (float) Math.min(0.6, l.pulled * 2)); // the web stretching
        if (l.pulled < HeroConfig.VR_PULL_DISTANCE.get() || pull < 0.03) return 0;
        l.yankWait = 8;
        l.pulled = 0;
        return pull;
    }

    /** How fast a gripping hand is pulling the web in, in blocks per tick. Slow counts too: that's climbing it. */
    private static double haul(Line l, Vec3 dir) {
        if (!VRClient.standing() || l.age < 3) return 0;
        double most = 0;
        for (Side s : Side.values()) {
            if (s == l.side ? !l.held : s != l.helper) continue;
            double pull = -VRClient.handVelocity(s).dot(dir);
            if (pull > 0.008 * VRClient.worldScale()) most = Math.max(most, pull);
        }
        if (most > 0) {
            if (l.held) VRClient.rumble(l.side, 0.03f, 0.25f);
            if (l.helper != null) VRClient.rumble(l.helper, 0.03f, 0.25f);
        }
        return most;
    }

    /** The other hand on the web can throw you along it as well, if it pulls hard. */
    private static double helperYank(Line l, double haul) {
        double pull = haul / VRClient.worldScale();
        if (l.helper == null || l.yankWait > 0 || pull < 0.05) { l.hauled = 0; return 0; }
        l.hauled += pull;
        if (l.hauled < HeroConfig.VR_PULL_DISTANCE.get() * 1.2) return 0;
        l.hauled = 0;
        l.yankWait = 8;
        return pull;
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
        l.helper = null;
        l.held = false;
        sync(l);
    }

    public static void letGo(LocalPlayer p, Side side) {
        Line l = LINES[side.ordinal()];
        if (!l.on()) return;
        if (l.zip) { drop(p, l); return; } // changed your mind
        Vec3 pivot = l.pivot();
        boolean other = LINES[1 - side.ordinal()].on();
        boolean pullMode = pullMode();
        if (l.age < 5 && !pullMode) launch(p, pivot, fast(p, l.side));
        else if (!other && (l.used || !pullMode) && !p.onGround() && p.getDeltaMovement().length() > 0.4) {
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
