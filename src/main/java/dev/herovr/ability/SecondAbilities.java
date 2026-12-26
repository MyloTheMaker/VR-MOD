package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** The second power of gadgets whose first one lives elsewhere, so every gadget has something for both buttons. All of them are one press. */
final class SecondAbilities {
    private SecondAbilities() {}

    /** Where the eyes look, for powers that come out of a mask. */
    static Aim eyes(ServerPlayer p) {
        Vec3 d = p.getLookAngle();
        return new Aim(p.getEyePosition().add(0, -0.1 * p.getScale(), 0).add(d.scale(0.4)), d);
    }

    private static Vec3 middle(Entity e) { return e.getBoundingBox().getCenter(); }

    // ---------------------------------------------------------------- arms

    /** Shield first, through whoever is in the way. The running is in client/Moves. */
    static final class ShieldCharge extends Ability {
        ShieldCharge() { super(HeroVR.id("shield_charge"), Kind.TAP, 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (Loadout.of(p).isOn(Abilities.SHIELD_THROW)) return; // it isn't here
            Fx.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1f, 0.8f);
            PowerServer.cushion(p, 40);
            Later.repeat(p, 1, n -> {
                Vec3 d = ShieldBlock.flat(p.getLookAngle()), at = p.position().add(0, 0.9 * p.getScale(), 0).add(d.scale(0.9));
                for (LivingEntity e : Fx.living(p, at, 1.5)) {
                    if (!PowerServer.ready(p, id.withSuffix("/" + e.getId()), 20)) continue;
                    Shock.hurt(p, e, 7);
                    Shock.shove(e, d.scale(1.4).add(0, 0.4, 0));
                    Fx.puff(p, ParticleTypes.CRIT, middle(e), 12, 0.2, 0.3);
                    Fx.sound(p, SoundEvents.SHIELD_BLOCK, 1f, 0.7f);
                    Net.buzz(p, side.ordinal(), 0.2f, 1f);
                }
                Fx.puff(p, ParticleTypes.CLOUD, p.position().add(0, 0.1, 0), 2, 0.15, 0.01);
                return n < 9;
            });
        }
    }

    static final class ForcePush extends Ability {
        ForcePush() { super(HeroVR.id("force_push"), Kind.TAP, 30); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            TelekinesisAbility.drop(p, side);
            Shock.cone(p, aim.pos(), aim.dir(), 13, 3, 2.4);
            var dust = Fx.dust(Fx.color(p, side, 0xA06EFF), 1.2f);
            Vec3 r = ShieldBlock.flat(aim.dir()).cross(new Vec3(0, 1, 0)), u = r.cross(aim.dir());
            Later.repeat(p, 1, n -> { // rings getting wider
                Vec3 c = aim.pos().add(aim.dir().scale(1 + n * 1.5));
                double q = 0.3 + n * 0.3;
                for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; Fx.puff(p, dust, c.add(r.scale(Math.cos(a) * q)).add(u.scale(Math.sin(a) * q)), 1, 0, 0); }
                return n < 6;
            });
            Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.7f);
            Net.buzz(p, side.ordinal(), 0.2f, 1f);
        }
    }

    // ---------------------------------------------------------------- backs

    /** The cloak whips round you. */
    static final class CloakSweep extends Ability {
        CloakSweep() { super(HeroVR.id("cloak_sweep"), Kind.TAP, 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position().add(0, 0.9 * p.getScale(), 0);
            for (Entity e : Shock.near(p, c, 3.8)) {
                Vec3 out = ShieldBlock.flat(e.position().subtract(p.position()));
                if (e instanceof Projectile pr) {
                    if (pr.getOwner() == p) continue;
                    pr.setOwner(p);
                    pr.setDeltaMovement(out.scale(Math.max(0.8, pr.getDeltaMovement().length())));
                    pr.hurtMarked = true;
                } else if (e instanceof LivingEntity) {
                    Shock.hurt(p, e, 5);
                    Shock.shove(e, out.scale(1.2).add(0, 0.35, 0));
                }
            }
            var dust = Fx.dust(Fx.color(p, GearSlot.BACK, 0xB0304A), 1.4f);
            Later.repeat(p, 1, n -> {
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(p.getYRot()) + (n * 6 + i) * Math.PI / 15;
                    Vec3 at = p.position().add(Math.cos(a) * 2.2, 0.9 + 0.2 * Math.sin(a * 2), Math.sin(a) * 2.2);
                    Fx.puff(p, dust, at, 1, 0.05, 0);
                    if (i == 0) Fx.puff(p, ParticleTypes.SWEEP_ATTACK, at, 1, 0, 0);
                }
                return n < 4;
            });
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
            Fx.sound(p, SoundEvents.ENDER_DRAGON_FLAP, 0.5f, 1.4f);
        }
    }

    /** The helper arms fetch whoever you point at, hold them up in front of you and throw them where you look then. */
    static final class GrabToss extends Ability {
        GrabToss() { super(HeroVR.id("grab_toss"), Kind.TAP, 60); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!Loadout.of(p).isOn(Abilities.HELPER_ARMS)) PowerServer.toggle(p, Abilities.HELPER_ARMS);
            Ray hit = Ray.cast(p, aim, 12, 0.8);
            if (!(hit.entity() instanceof LivingEntity e) || Shadowed.of(e) != null || e.getMaxHealth() >= 100 && !(e instanceof Player)) {
                BackAbilities.Arms.strike(p, 0, hit.at());
                BackAbilities.Arms.strike(p, 1, hit.at());
                Fx.sound(p, SoundEvents.PISTON_EXTEND, 0.6f, 1.6f);
                return;
            }
            e.stopRiding();
            Fx.sound(p, SoundEvents.IRON_GOLEM_ATTACK, 0.7f, 1.2f);
            Later.repeat(p, 1, n -> {
                if (!e.isAlive() || e.level() != p.level() || e.distanceTo(p) > 24) return false;
                if (n % 4 == 0) { BackAbilities.Arms.strike(p, 0, middle(e)); BackAbilities.Arms.strike(p, 1, middle(e)); }
                if (n < 18) {
                    Vec3 want = p.getEyePosition().add(ShieldBlock.flat(p.getLookAngle()).scale(2 + e.getBbWidth() / 2)).add(0, 0.9, 0), v = want.subtract(middle(e)).scale(0.4);
                    e.setDeltaMovement(v.length() > 1.6 ? v.normalize().scale(1.6) : v);
                    e.hurtMarked = true;
                    e.fallDistance = 0;
                    return true;
                }
                Shock.hurt(p, e, 6);
                e.setDeltaMovement(p.getLookAngle().scale(1.9).add(0, 0.3, 0));
                e.hurtMarked = true;
                Fx.sound(p, SoundEvents.IRON_GOLEM_ATTACK, 1f, 0.8f);
                Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
                return false;
            });
        }
    }

    /** A fan of burning feathers from both wings. */
    static final class EmberFeathers extends Ability {
        EmberFeathers() { super(HeroVR.id("ember_feathers"), Kind.TAP, 45); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            int color = Fx.color(p, GearSlot.BACK, 0xFF8A2C);
            for (int i = -4; i <= 4; i++) {
                Vec3 from = BackAbilities.shoulder(p, i * 0.22, 1.4, 0.1), d = aim.dir().yRot((float) Math.toRadians(-i * 7));
                Ray hit = Ray.cast(p, new Aim(from, d), 18, 0.45);
                Net.beam(p, from.add(d.scale(0.8)), hit.at(), 0xE0000000 | color, 0.035f, 7);
                Fx.puff(p, ParticleTypes.FLAME, hit.at(), 5, 0.1, 0.03);
                if (hit.entity() instanceof LivingEntity e) { Shock.hurt(p, e, 4); e.igniteForSeconds(4); }
            }
            Fx.sound(p, SoundEvents.BLAZE_SHOOT, 0.8f, 1.3f);
            Fx.sound(p, SoundEvents.PHANTOM_FLAP, 1f, 1.2f);
        }
    }

    /** Their own shadows hold them down. */
    static final class ShadowBind extends Ability {
        ShadowBind() { super(HeroVR.id("shadow_bind"), Kind.TAP, 80); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 26, 0.7).at();
            Net.beam(p, aim.pos(), at, 0xD0140A20, 0.04f, 7);
            var bound = Fx.living(p, at, 3);
            for (LivingEntity e : bound) {
                Shock.hurt(p, e, 2);
                e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(80), 9, false, false), p);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dev.herovr.gear.Upgrades.last(80), 1, false, false), p);
            }
            Fx.sound(p, at, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.6f);
            Later.repeat(p, 4, n -> {
                for (LivingEntity e : bound) if (e.isAlive()) for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3 + n * 0.3, r = 0.4 + e.getBbWidth() * 0.6;
                    Fx.puff(p, ParticleTypes.SQUID_INK, e.position().add(Math.cos(a) * r, 0.1 + (n * 0.13 + i * 0.1) % 0.8, Math.sin(a) * r), 1, 0.02, 0);
                }
                return n < 18;
            });
        }
    }

    /** Straight down. The higher you were, the harder it hits. */
    static final class GroundPound extends Ability {
        GroundPound() { super(HeroVR.id("ground_pound"), Kind.TAP, 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.cushion(p, 120);
            double top = p.getY();
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f, 0.5f);
            Later.repeat(p, 1, n -> {
                if (p.isInWater() || p.isPassenger()) return false;
                if (!p.onGround() && n < 80) { Fx.puff(p, ParticleTypes.CLOUD, p.position().add(0, 1.8, 0), 3, 0.2, 0.01); return true; }
                if (!p.onGround()) return false;
                PowerServer.ready(p, PowerServer.LANDING, 10); // this is the landing
                double h = Math.clamp(top - p.getY(), 0, 24);
                BulwarkAbilities.slam(p, p.position(), 3 + h * 0.17, (float) (5 + h * 0.6), 0.6 + h * 0.02);
                return false;
            });
        }
    }

    static final class Supernova extends Ability {
        Supernova() { super(HeroVR.id("supernova"), Kind.TAP, 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            var dust = Fx.dust(Fx.color(p, GearSlot.BACK, 0xBFD4FF), 1.4f);
            Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1f, 1.6f);
            Later.repeat(p, 1, n -> {
                Vec3 c = p.position().add(0, p.getScale(), 0);
                if (n < 14) { // drawing in
                    for (int i = 0; i < 8; i++) { Vec3 o = Fx.jitter(p.getRandom(), 1).normalize().scale(3 - n * 0.15); Fx.fly(p, ParticleTypes.END_ROD, c.add(o), o.scale(-0.1)); }
                    return true;
                }
                for (LivingEntity e : Fx.living(p, c, 7)) {
                    double k = 1 - Math.min(0.6, middle(e).distanceTo(c) / 7 * 0.6);
                    Shock.hurt(p, e, (float) (11 * k));
                    Shock.shove(e, middle(e).subtract(c).normalize().scale(1.5 * k).add(0, 0.35, 0));
                }
                for (int i = 0; i < 90; i++) { Vec3 o = Fx.jitter(p.getRandom(), 1).normalize(); Fx.fly(p, ParticleTypes.END_ROD, c.add(o.scale(0.5)), o.scale(0.45)); }
                Fx.puff(p, dust, c, 40, 1.6, 0);
                Fx.puff(p, ParticleTypes.FLASH, c, 1, 0, 0);
                Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.5f, 0.6f);
                Net.buzz(p, 2, 0.4f, 1f);
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- heads

    static final ResourceLocation SAFE = HeroVR.id("quick_dodge/safe");

    /** Out of the way, whichever way you're walking, and nothing hits you meanwhile (SetPowers.hurt). The step is in client/Moves. */
    static final class QuickDodge extends Ability {
        QuickDodge() { super(HeroVR.id("quick_dodge"), Kind.TAP, 35); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            PowerServer.setWait(p, SAFE, 12);
            Fx.puff(p, ParticleTypes.POOF, p.position().add(0, 0.6, 0), 8, 0.25, 0.02);
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.7f);
        }
    }

    static boolean dodging(ServerPlayer p) { return PowerServer.waitLeft(p, SAFE) > 0; }

    /** Lightning out of the goggles that leaves someone standing there twitching. */
    static final class StaticGaze extends Ability {
        StaticGaze() { super(HeroVR.id("static_gaze"), Kind.TAP, 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Aim eyes = eyes(p);
            Ray hit = Ray.cast(p, eyes, 28, 0.6);
            int color = Fx.color(p, GearSlot.HEAD, 0xFFE94A);
            Fx.zigzag(p, eyes.pos(), hit.at(), color);
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.8f);
            if (!(hit.entity() instanceof LivingEntity e)) return;
            Shock.hurt(p, e, 5);
            e.setDeltaMovement(Vec3.ZERO);
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(50), 9, false, false), p);
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dev.herovr.gear.Upgrades.last(50), 3, false, false), p);
            Later.repeat(p, 3, n -> { Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, middle(e), 5, 0.35, 0.1); return e.isAlive() && n < 15; });
        }
    }

    static final class FireBreath extends Ability {
        FireBreath() { super(HeroVR.id("fire_breath"), Kind.TAP, 90); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.ENDER_DRAGON_SHOOT, 0.4f, 1.5f);
            Later.repeat(p, 1, n -> {
                Aim m = eyes(p);
                for (int i = 0; i < 7; i++) Fx.fly(p, i == 0 ? ParticleTypes.SMOKE : ParticleTypes.FLAME, Fx.nozzle(p, m).add(0, -0.15, 0), m.dir().add(Fx.jitter(p.getRandom(), 0.13)).scale(0.35 + p.getRandom().nextDouble() * 0.25));
                if (n % 4 == 0) {
                    Fx.sound(p, SoundEvents.FIRECHARGE_USE, 0.4f, 0.8f);
                    for (LivingEntity e : Fx.living(p, m.pos(), 7)) {
                        Vec3 to = middle(e).subtract(m.pos());
                        if (to.length() > 1.4 && to.normalize().dot(m.dir()) < 0.8 || !p.hasLineOfSight(e)) continue;
                        Shock.hurt(p, e, 2.5f);
                        e.igniteForSeconds(5);
                    }
                }
                return n < 19;
            });
        }
    }

    /** Lifts them off the ground in a ball of water, and drops them. */
    static final class BubbleTrap extends Ability {
        BubbleTrap() { super(HeroVR.id("bubble_trap"), Kind.TAP, 110); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 26, 0.8).at();
            var dust = Fx.dust(Fx.color(p, GearSlot.HEAD, 0x5AD8FF), 0.8f);
            Net.beam(p, aim.pos(), at, 0x90000000 | Fx.color(p, GearSlot.HEAD, 0x5AD8FF), 0.04f, 6);
            Fx.sound(p, at, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.5f, 1.4f);
            var in = Fx.living(p, at, 2.2);
            for (LivingEntity e : in) {
                e.clearFire();
                e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, dev.herovr.gear.Upgrades.last(60), 1, false, false), p);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(60), 5, false, false), p);
            }
            if (in.isEmpty()) Fx.puff(p, ParticleTypes.SPLASH, at, 30, 0.4, 0.1);
            else Later.repeat(p, 2, n -> {
                for (LivingEntity e : in) if (e.isAlive()) {
                    double r = Math.max(e.getBbWidth(), e.getBbHeight()) * 0.65;
                    for (int i = 0; i < 12; i++) Fx.puff(p, dust, middle(e).add(Fx.jitter(p.getRandom(), 1).normalize().scale(r)), 1, 0, 0);
                    Fx.puff(p, ParticleTypes.BUBBLE_POP, middle(e), 3, r * 0.4, 0);
                }
                if (n < 30) return true;
                Fx.sound(p, at, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 2f, 0.7f);
                return false;
            });
        }
    }

    /** They forget about you and run. */
    static final class Dread extends Ability {
        Dread() { super(HeroVR.id("dread"), Kind.TAP, 260); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.WARDEN_ROAR, 0.7f, 1.3f);
            Fx.puff(p, ParticleTypes.SQUID_INK, p.getEyePosition(), 40, 0.6, 0.12);
            var all = Fx.living(p, p.position(), 13);
            all.removeIf(e -> !(e instanceof Mob) || !BackAbilities.foe(p, e) || e.getMaxHealth() >= 100);
            for (LivingEntity e : all) e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, dev.herovr.gear.Upgrades.last(120), 1, false, false), p);
            Later.repeat(p, 5, n -> {
                for (LivingEntity e : all) if (e instanceof Mob m && m.isAlive()) {
                    Vec3 to = m.position().add(ShieldBlock.flat(m.position().subtract(p.position())).scale(9));
                    m.setTarget(null);
                    m.getNavigation().moveTo(to.x, to.y, to.z, 1.5);
                    if (n % 3 == 0) Fx.puff(p, ParticleTypes.SMOKE, m.getEyePosition(), 3, 0.15, 0.01);
                }
                return n < 22;
            });
        }
    }

    static final class BattleCry extends Ability {
        BattleCry() { super(HeroVR.id("battle_cry"), Kind.TAP, 500); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.RAVAGER_ROAR, 1f, 1.1f);
            Fx.sound(p, SoundEvents.BELL_RESONATE, 0.7f, 1.4f);
            for (ServerPlayer o : p.serverLevel().players()) {
                if (o.distanceTo(p) > 14 * dev.herovr.gear.Upgrades.wide() || !o.isAlive()) continue;
                o.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, dev.herovr.gear.Upgrades.last(240), 0), p);
                o.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, dev.herovr.gear.Upgrades.last(240), 1), p);
                o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, dev.herovr.gear.Upgrades.last(240), 0), p);
                Fx.puff(p, ParticleTypes.HAPPY_VILLAGER, o.position().add(0, 1, 0), 14, 0.5, 0.1);
            }
            var dust = Fx.dust(Fx.color(p, GearSlot.HEAD, 0x8CF0A8), 1.4f);
            Later.repeat(p, 1, n -> { ring(p, p.position().add(0, 0.2, 0), 1 + n * 1.2, dust); return n < 9; });
        }
    }

    /** For you, everyone beside you and your pets. The undead don't like it at all. */
    static final class HealingLight extends Ability {
        HealingLight() { super(HeroVR.id("healing_light"), Kind.TAP, 340); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            p.heal(8);
            Fx.puff(p, ParticleTypes.HEART, p.position().add(0, 2, 0), 4, 0.4, 0);
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8 * dev.herovr.gear.Upgrades.wide()), e -> e != p && e.isAlive())) {
                boolean friend = e instanceof Player || e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
                if (friend) { e.heal(8); Fx.puff(p, ParticleTypes.HEART, e.position().add(0, e.getBbHeight(), 0), 4, 0.4, 0); }
                else if (e.isInvertedHealAndHarm()) { Shock.hurt(p, e, 8); Fx.puff(p, ParticleTypes.END_ROD, middle(e), 10, 0.2, 0.1); }
            }
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 1f, 1.8f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
            Later.repeat(p, 1, n -> { for (int i = 0; i < 5; i++) { double a = n * 0.5 + i * Math.PI * 0.4; Fx.fly(p, ParticleTypes.END_ROD, p.position().add(Math.cos(a) * 1.3, 0.1, Math.sin(a) * 1.3), new Vec3(0, 0.16, 0)); } return n < 16; });
        }
    }

    // ---------------------------------------------------------------- belts

    static final class Discharge extends Ability {
        Discharge() { super(HeroVR.id("discharge"), Kind.TAP, 110); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position().add(0, 0.9 * p.getScale(), 0);
            int color = Fx.color(p, GearSlot.BELT, 0xFFE94A), n = 0;
            for (LivingEntity e : Fx.living(p, c, 6)) {
                if (n++ < 10) Fx.zigzag(p, c, middle(e), color);
                Shock.hurt(p, e, 6);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(30), 3, false, false), p);
            }
            for (int i = 0; i < 5; i++) { double a = i * Math.PI * 0.4 + p.getRandom().nextDouble(); Fx.zigzag(p, c, p.position().add(Math.cos(a) * 3.5, 0.1, Math.sin(a) * 3.5), color); }
            Later.repeat(p, 1, k -> { ring(p, p.position().add(0, 0.2, 0), 1 + k * 1.2, ParticleTypes.ELECTRIC_SPARK); return k < 4; });
            Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7f, 1.6f);
            Net.buzz(p, 2, 0.3f, 1f);
        }
    }

    /** A column of water bursts out of the ground. Whoever stands there goes up, you too. */
    static final class Geyser extends Ability {
        Geyser() { super(HeroVR.id("geyser"), Kind.TAP, 100); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 there = Ray.cast(p, aim, 30, 0.6).at();
            Vec3 at = p.level().clip(new ClipContext(there.add(0, 0.5, 0), there.add(0, -30, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p)).getLocation();
            Fx.sound(p, at, SoundEvents.GENERIC_SPLASH, 1.5f, 0.7f);
            RiptideAbilities.douse(p, at);
            Later.repeat(p, 1, n -> {
                for (int i = 0; i < 10; i++) {
                    Vec3 o = new Vec3(p.getRandom().nextGaussian() * 0.45, p.getRandom().nextDouble() * Math.min(7, 1 + n), p.getRandom().nextGaussian() * 0.45);
                    Fx.fly(p, i < 6 ? ParticleTypes.SPLASH : i < 9 ? ParticleTypes.FALLING_WATER : ParticleTypes.CLOUD, at.add(o), new Vec3(o.x * 0.2, 0.5, o.z * 0.2));
                }
                for (Entity e : p.level().getEntities((Entity) null, new net.minecraft.world.phys.AABB(at, at).inflate(1.4, 0, 1.4).expandTowards(0, 6, 0), e -> e.isAlive() && !e.isSpectator() && !(e instanceof Player o && o != p && !p.canHarmPlayer(o)))) {
                    if (n == 0 && e instanceof LivingEntity && e != p) Shock.hurt(p, e, 4);
                    if (e == p) PowerServer.cushion(p, 100);
                    e.clearFire();
                    e.setDeltaMovement(e.getDeltaMovement().x * 0.6, 0.85, e.getDeltaMovement().z * 0.6);
                    e.hurtMarked = true;
                    e.fallDistance = 0;
                }
                if (n % 5 == 0) Fx.sound(p, at, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f, 0.9f);
                return n < 14;
            });
        }
    }

    private static void ring(ServerPlayer p, Vec3 c, double r, net.minecraft.core.particles.ParticleOptions what) {
        int n = (int) (8 + r * 5);
        for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n; Fx.puff(p, what, c.add(Math.cos(a) * r, 0, Math.sin(a) * r), 1, 0.02, 0); }
    }
}
