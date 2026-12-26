package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** All kinds of heroes: laser eyes, spirit energy, rubber arms, claws, ninja tricks, things made of light, a grapple. */
public final class HeroAbilities {
    private HeroAbilities() {}

    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }

    /** Where a line stops at blocks. */
    private static Vec3 end(ServerPlayer p, Vec3 from, Vec3 dir, double range) {
        return p.level().clip(new ClipContext(from, from.add(dir.scale(range * dev.herovr.gear.Upgrades.range())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
    }

    private static boolean along(LivingEntity e, Vec3 a, Vec3 b, double wide) { return e.getBoundingBox().inflate(wide).contains(a) || e.getBoundingBox().inflate(wide).clip(a, b).isPresent(); }

    // ---------------------------------------------------------------- laser visor

    /** Drawn by client/HeldLooks. */
    static final class LaserEyes extends Ability {
        LaserEyes() { super(HeroVR.id("laser_eyes"), Kind.HOLD, 4); }

        @Override public void start(ServerPlayer p, Side side, Aim aim) { Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.5f, 2f); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Ray hit = Ray.cast(p, SecondAbilities.eyes(p), LASER, 0.3);
            Fx.puff(p, ticks % 2 == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, hit.at(), 2, 0.05, 0.02);
            if (ticks % 6 == 0) Fx.sound(p, SoundEvents.FIRECHARGE_USE, 0.15f, 2f);
            if (ticks % 5 != 1 || hit.entity() == null) return;
            Shock.hurt(p, hit.entity(), 3);
            hit.entity().igniteForSeconds(3);
        }
    }

    public static final double LASER = 32;

    static final class OpticBlast extends Ability {
        OpticBlast() { super(HeroVR.id("optic_blast"), Kind.TAP, 80); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Aim eyes = SecondAbilities.eyes(p);
            Vec3 to = end(p, eyes.pos(), eyes.dir(), 18);
            int color = Fx.color(p, GearSlot.HEAD, 0xFF3A30);
            Net.beam(p, eyes.pos().add(eyes.dir().scale(Math.min(1.6, eyes.pos().distanceTo(to) / 2))).add(0, -0.12, 0), to, 0xE0000000 | color, 0.2f, 9);
            for (LivingEntity e : Fx.living(p, eyes.pos(), 1 + 18 * dev.herovr.gear.Upgrades.range())) if (along(e, eyes.pos(), to, 0.9)) { Shock.hurt(p, e, 8); Shock.shove(e, eyes.dir().scale(2).add(0, 0.3, 0)); }
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), to.subtract(eyes.dir().scale(0.1)), eyes.dir(), color, 2.5f));
            Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.5f);
            Net.buzz(p, 2, 0.3f, 0.9f);
        }
    }

    // ---------------------------------------------------------------- spirit gauntlet

    public static final int CHARGE = 40;

    /** Gather it for up to two seconds, then let go. The growing ball is drawn by client/HeldLooks. */
    static final class SpiritWave extends Ability {
        SpiritWave() { super(HeroVR.id("spirit_wave"), Kind.HOLD, 25); }

        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            float k = Math.min(1, ticks / (float) CHARGE);
            Vec3 at = PowerServer.aim(p, side).pos();
            if (ticks % 5 == 0) { Vec3 o = Fx.jitter(p.getRandom(), 1).normalize().scale(1 + k); Fx.fly(p, ParticleTypes.END_ROD, at.add(o), o.scale(-0.1)); }
            if (ticks % 5 == 0 && ticks <= CHARGE) { Fx.sound(p, SoundEvents.BEACON_AMBIENT, 0.7f, 0.8f + k); Net.buzz(p, side.ordinal(), 0.2f, 0.15f + 0.4f * k); }
            if (ticks == CHARGE) Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.9f);
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            float k = Math.clamp(ticks / (float) CHARGE, 0.15f, 1);
            int color = Fx.color(p, side, 0x6FC8FF), last = 5 + (int) (15 * k);
            Vec3 to = end(p, aim.pos(), aim.dir(), 20 + 30 * k), from = aim.pos().add(aim.dir().scale(Math.min(aim.pos().distanceTo(to) / 2, dev.herovr.vr.VR.isVR(p) ? 0.4 : 1.5)));
            Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.4f + 0.8f * k, 1.2f - 0.3f * k);
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), from, aim.dir(), color, 1 + 2 * k));
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), to.subtract(aim.dir().scale(0.2)), aim.dir(), color, 2 + 3 * k));
            Net.buzz(p, 2, 0.05f * last, 0.4f + 0.6f * k);
            Later.repeat(p, 1, n -> {
                if (n % 2 == 0) Net.beam(p, from, to, 0xD0000000 | color, (0.12f + 0.5f * k) * (1 + 0.15f * (float) Math.sin(n * 1.7)), 5);
                Fx.puff(p, ParticleTypes.END_ROD, to, 2, 0.3 * k, 0.15);
                if (n % 4 == 0) for (LivingEntity e : Fx.living(p, from.lerp(to, 0.5), from.distanceTo(to) / 2 + 2)) if (along(e, from, to, 0.3 + 0.7 * k)) {
                    Shock.hurt(p, e, 3 + 3 * k);
                    Shock.shove(e, aim.dir().scale(0.5 + 0.5 * k));
                }
                return n < last;
            });
        }
    }

    /** Lots of little ones. */
    static final class SpiritFlurry extends Ability {
        SpiritFlurry() { super(HeroVR.id("spirit_flurry"), Kind.HOLD, 6); }

        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks % 3 != 1) return;
            Aim a = PowerServer.aim(p, side);
            PowerShot.fire(p, PowerShot.Kind.ORB, ModContent.SPIRIT_ORB.toStack(), a.pos().add(a.dir().scale(0.4)), a.dir().add(Fx.jitter(p.getRandom(), 0.045)), 1.9f);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.35f, 1.6f + p.getRandom().nextFloat() * 0.3f);
            Net.buzz(p, side.ordinal(), 0.05f, 0.4f);
        }
    }

    // ---------------------------------------------------------------- elastic gauntlet

    /** Your fist goes over there and comes back (drawn by client/Shows). */
    static final class LongPunch extends Ability {
        LongPunch() { super(HeroVR.id("long_punch"), Kind.TAP, 14); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 16, 0.7);
            Net.show(p, new Net.Show(Net.Show.STRETCH, p.getId(), hit.at(), Vec3.ZERO, 0, side.ordinal()));
            Fx.sound(p, SoundEvents.SLIME_JUMP, 0.8f, 1.5f);
            Later.repeat(p, 1, n -> {
                if (n < 2) return true; // on its way
                if (hit.entity() instanceof LivingEntity e && e.isAlive()) {
                    Shock.hurt(p, e, 8);
                    Shock.shove(e, aim.dir().scale(1.7).add(0, 0.35, 0));
                    Fx.puff(p, ParticleTypes.CRIT, middle(e), 14, 0.2, 0.35);
                } else Fx.puff(p, ParticleTypes.POOF, hit.at(), 4, 0.1, 0.03);
                Fx.sound(p, hit.at(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.8f);
                Net.buzz(p, side.ordinal(), 0.15f, 1f);
                return false;
            });
        }
    }

    /** Pull yourself back like a rubber band and let go. The flying is in client/ClientAbilities. */
    static final class Slingshot extends Ability {
        Slingshot() { super(HeroVR.id("slingshot"), Kind.HOLD, 20); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks % 4 == 0 && ticks <= 24) { Fx.sound(p, SoundEvents.SLIME_SQUISH, 0.5f, 0.6f + ticks * 0.04f); Net.buzz(p, 2, 0.1f, 0.1f + ticks * 0.02f); }
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            PowerServer.cushion(p, 200);
            Fx.sound(p, SoundEvents.SLIME_JUMP, 1f, 0.7f);
            Fx.sound(p, SoundEvents.CROSSBOW_SHOOT, 0.8f, 0.6f);
            Fx.puff(p, ParticleTypes.POOF, p.position(), 10, 0.3, 0.05);
            Set<Integer> hit = new HashSet<>();
            Later.repeat(p, 1, n -> { // whoever is in the way gets bowled over
                if (SetPowers.speed(p) > 0.7) for (LivingEntity e : Fx.living(p, p.position().add(0, 0.9, 0), 1.3)) if (hit.add(e.getId())) { Shock.hurt(p, e, 7); Shock.shove(e, SetPowers.velocity(p).normalize().scale(1.2).add(0, 0.4, 0)); }
                return n < 25;
            });
        }
    }

    // ---------------------------------------------------------------- beast claws

    static final class ClawSlash extends Ability {
        ClawSlash() { super(HeroVR.id("claw_slash"), Kind.TAP, 7); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 f = aim.dir(), r = f.cross(Math.abs(f.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(f), c = aim.pos().add(f.scale(1.7));
            double out = side == Side.RIGHT ? 1 : -1;
            int color = 0xF0000000 | Fx.color(p, side, 0xF2F2F2);
            for (int i = -1; i <= 1; i++) Net.beam(p, c.add(r.scale(out * (i * 0.28 + 0.55))).add(u.scale(0.6)), c.add(r.scale(out * (i * 0.28 - 0.55))).subtract(u.scale(0.6)), color, 0.045f, 6);
            boolean any = false;
            for (LivingEntity e : Fx.living(p, aim.pos(), 3.4)) {
                Vec3 to = middle(e).subtract(aim.pos());
                if (to.length() > 1.3 && to.normalize().dot(f) < 0.55) continue;
                Shock.hurt(p, e, 6);
                Fx.puff(p, ParticleTypes.DAMAGE_INDICATOR, middle(e), 3, 0.2, 0.1);
                any = true;
            }
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
            if (any) { Fx.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.8f); Net.buzz(p, side.ordinal(), 0.12f, 1f); }
        }
    }

    /** The jump is in client/Moves. */
    static final class Pounce extends Ability {
        Pounce() { super(HeroVR.id("pounce"), Kind.TAP, 45); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 120);
            Fx.sound(p, SoundEvents.RAVAGER_ROAR, 0.35f, 1.7f);
            Later.repeat(p, 1, n -> {
                for (LivingEntity e : Fx.living(p, p.position().add(0, 0.7, 0), 1.9)) {
                    Shock.hurt(p, e, 10);
                    Shock.shove(e, ShieldBlock.flat(p.getLookAngle()).scale(0.9).add(0, 0.25, 0));
                    Fx.puff(p, ParticleTypes.CRIT, middle(e), 16, 0.3, 0.3);
                    Fx.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.7f);
                    Net.buzz(p, 2, 0.25f, 1f);
                    return false;
                }
                return n < 30 && (n < 6 || !p.onGround());
            });
        }
    }

    // ---------------------------------------------------------------- ninja bracer

    static final class ThrowingStars extends Ability {
        ThrowingStars() { super(HeroVR.id("throwing_stars"), Kind.TAP, 9); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (int i = -1; i <= 1; i++) PowerShot.fire(p, PowerShot.Kind.BLADE, ModContent.THROWING_STAR.toStack(), aim.pos(), aim.dir().yRot((float) Math.toRadians(i * 5)), 2.1f);
            Fx.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.6f, 1.9f);
        }
    }

    private record Clones(int left, long until) {}
    private static final Map<UUID, Clones> CLONES = new HashMap<>();
    public static final int CLONES_LAST = 240;

    /** Three of you, doing what you do (client/Shows). Each of them takes one hit for you. */
    static final class ShadowClones extends Ability {
        ShadowClones() { super(HeroVR.id("shadow_clones"), Kind.TAP, 400); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            CLONES.put(p.getUUID(), new Clones(3, p.level().getGameTime() + CLONES_LAST));
            show(p, 3, CLONES_LAST);
            for (int i = 0; i < 3; i++) Fx.puff(p, ParticleTypes.POOF, p.position().add(standing(p.yBodyRot, i)).add(0, 0.9, 0), 14, 0.3, 0.03);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 0.7f);
        }
    }

    /** Where clone 0, 1 or 2 stands, from you. */
    public static Vec3 standing(float yaw, int i) { return Vec3.directionFromRotation(0, yaw + (i == 0 ? 58 : i == 1 ? -58 : 180)).scale(i == 2 ? 1.6 : 2.1); }

    private static void show(ServerPlayer p, int n, int ticks) { Net.show(p, new Net.Show(Net.Show.CLONES, p.getId(), new Vec3(ticks, 0, 0), Vec3.ZERO, 0, n)); }

    public static int clones(ServerPlayer p) {
        Clones c = CLONES.get(p.getUUID());
        return c == null || p.level().getGameTime() >= c.until ? 0 : c.left;
    }

    /** A clone gets hit instead. */
    static boolean takes(ServerPlayer p, Entity by) {
        int n = clones(p);
        if (n == 0 || by == null || by == p) return false;
        Clones c = CLONES.get(p.getUUID());
        CLONES.put(p.getUUID(), new Clones(n - 1, c.until));
        show(p, n - 1, (int) (c.until - p.level().getGameTime()));
        Fx.puff(p, ParticleTypes.POOF, p.position().add(standing(p.yBodyRot, n - 1)).add(0, 0.9, 0), 20, 0.3, 0.05);
        Fx.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 1.1f);
        return true;
    }

    // ---------------------------------------------------------------- light ring

    /** A huge fist of light flies ahead (drawn by client/Shows, moved the same way here). */
    static final class LightFist extends Ability {
        LightFist() { super(HeroVR.id("light_fist"), Kind.TAP, 32); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 from = aim.pos().add(aim.dir().scale(1.4));
            double range = Math.max(0.5, end(p, aim.pos(), aim.dir(), FIST_SPEED * FIST_TICKS).distanceTo(aim.pos()) - 1.4);
            int color = Fx.color(p, side, 0x5CFF9A);
            Net.show(p, new Net.Show(Net.Show.FIST, p.getId(), from, aim.dir().scale(range), color, side.ordinal()));
            Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.7f);
            Set<Integer> hit = new HashSet<>();
            Later.repeat(p, 1, n -> {
                double d = Math.min(range, (n + 1) * FIST_SPEED);
                Vec3 at = from.add(aim.dir().scale(d));
                for (Entity e : Shock.near(p, at, 1.6)) {
                    if (!(e instanceof LivingEntity) || !hit.add(e.getId())) continue;
                    Shock.hurt(p, e, 9);
                    Shock.shove(e, aim.dir().scale(1.8).add(0, 0.3, 0));
                    Fx.sound(p, at, SoundEvents.IRON_GOLEM_ATTACK, 1f, 0.8f);
                    Net.buzz(p, side.ordinal(), 0.15f, 1f);
                }
                if (d < range) return true;
                Fx.puff(p, Fx.dust(color, 1.6f), at, 30, 0.6, 0);
                Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_BREAK, 1f, 0.8f);
                return false;
            });
        }
    }

    public static final double FIST_SPEED = 1.25;
    public static final int FIST_TICKS = 16;
    public static final double DOME = 3.3;

    /** A dome around you and whoever is with you (drawn by client/Shows). Monsters and shots stay out. */
    static final class LightDome extends Timed {
        LightDome() { super(HeroVR.id("light_dome"), 200, 300); }

        @Override void changed(ServerPlayer p, boolean on) { Fx.sound(p, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 1f, 1.5f); }

        @Override
        void during(ServerPlayer p) {
            Vec3 c = p.position().add(0, 1, 0);
            for (Entity e : Shock.near(p, c, DOME + 0.8)) {
                Vec3 out = middle(e).subtract(c);
                if (e instanceof Projectile pr) {
                    if (pr.getOwner() == p || pr.getDeltaMovement().dot(out) > 0) continue;
                    pr.setDeltaMovement(out.normalize().scale(0.6));
                    pr.hurtMarked = true;
                    Fx.puff(p, ParticleTypes.END_ROD, pr.position(), 4, 0.05, 0.05);
                    Fx.sound(p, pr.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1f, 1.4f);
                } else if (e instanceof LivingEntity l && BackAbilities.foe(p, l)) Shock.shove(l, ShieldBlock.flat(out).scale(0.45).add(0, 0.05, 0));
            }
        }
    }

    // ---------------------------------------------------------------- grapple launcher

    /** Sticks to a wall or to someone, ticks, and goes off (entity/PowerShot). */
    static final class StickyBomb extends Ability {
        StickyBomb() { super(HeroVR.id("sticky_bomb"), Kind.TAP, 45); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerShot.fire(p, PowerShot.Kind.BOMB, ModContent.STICKY_BOMB.toStack(), aim.pos(), aim.dir(), 1.5f);
            Fx.sound(p, SoundEvents.DISPENSER_LAUNCH, 0.8f, 0.8f);
        }
    }

    static void forget(ServerPlayer p) { CLONES.remove(p.getUUID()); }
}
