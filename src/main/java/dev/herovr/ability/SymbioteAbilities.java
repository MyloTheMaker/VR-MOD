package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.suit.MechItem;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Two powers each for the other symbiotes, and what a jar of the stuff does. */
public final class SymbioteAbilities {
    private SymbioteAbilities() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    private abstract static class Tap extends Ability { Tap(String id, int cooldown) { super(HeroVR.id(id), Kind.TAP, cooldown); } }
    private abstract static class Hold extends Ability { Hold(String id, int cooldown) { super(HeroVR.id(id), Kind.HOLD, cooldown); } @Override public boolean tracked() { return true; } }

    private static int slime(ServerPlayer p) { return GearItem.colors(Loadout.of(p).own(GearSlot.SUIT)).main(); }
    private static int glow(ServerPlayer p) { return Fx.color(p, GearSlot.SUIT, 0xFFFFFF); }
    private static Vec3 middle(LivingEntity e) { return e.getBoundingBox().getCenter(); }
    private static void show(ServerPlayer p, int kind, Vec3 a, Vec3 b, int color, double size) { Net.show(p, new Net.Show(kind, p.getId(), a, b, color, (float) size)); }
    private static void effect(ServerPlayer p, LivingEntity e, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what, int ticks, int level) { e.addEffect(new MobEffectInstance(what, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), p); }

    private static Vec3 ground(ServerPlayer p, Vec3 at) {
        var hit = p.level().clip(new ClipContext(at.add(0, 1.4, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }

    private static List<LivingEntity> cone(ServerPlayer p, Vec3 from, Vec3 dir, double range, double wide) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : Fx.living(p, from, range)) { Vec3 to = middle(e).subtract(from); if ((to.length() < 1.7 || to.normalize().dot(dir) > wide) && p.hasLineOfSight(e)) out.add(e); }
        return out;
    }

    // ---------------------------------------------------------------- a jar of it

    public static boolean oneOfThem(Player p) { return Loadout.of(p).armored() && Loadout.of(p).own(GearSlot.SUIT).getItem() instanceof MechItem m && m.mode.symbiote(); }

    /** Puts one on a creature, on your side. At most five at a time. */
    public static boolean give(ServerPlayer p, LivingEntity to, int ticks) {
        if (!(to instanceof Mob m) || to.getMaxHealth() >= 100 || Infected.of(to) != null && Infected.of(to).owner().isEmpty() || Infected.allied(to, p)) return false;
        if (allies(p).size() >= 5) { p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.herovr.enough_allies"), true); return false; }
        Infected.infect(m, p, oneOfThem(p) ? slime(p) : Symbiotes.COLORS[p.getRandom().nextInt(Symbiotes.COLORS.length)], ticks);
        return true;
    }

    static List<Mob> allies(ServerPlayer p) { return p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48), m -> m.isAlive() && Infected.allied(m, p)); }

    /** Twenty wild seconds, and then you're hungry. */
    public static void rush(ServerPlayer p) {
        effect(p, p, MobEffects.DAMAGE_BOOST, 400, 1);
        effect(p, p, MobEffects.MOVEMENT_SPEED, 400, 1);
        effect(p, p, MobEffects.JUMP, 400, 1);
        effect(p, p, MobEffects.REGENERATION, 200, 1);
        p.causeFoodExhaustion(16);
        PowerServer.cushion(p, 400);
        Fx.sound(p, SoundEvents.SLIME_SQUISH, 1f, 0.5f);
        Fx.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 1.2f);
        Fx.puff(p, Fx.dust(0x14181C, 1.6f), p.position().add(0, 1, 0), 40, 0.4, 0);
    }

    // ---------------------------------------------------------------- rampage

    /** Its arms turn into blades. Cuts keep bleeding. */
    static final class BladeArms extends Tap {
        BladeArms() { super("blade_arms", 24); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.7f);
            Fx.sound(p, SoundEvents.SLIME_ATTACK, 0.6f, 1.3f);
            Vec3 from = p.getEyePosition(), d = p.getLookAngle(), r = ShieldBlock.flat(d).cross(UP);
            int color = slime(p), way = side == Side.RIGHT ? -1 : 1;
            for (int i = 0; i < 7; i++) { // the arc it cuts
                double a = (i - 3) * 0.24, b = a + 0.24;
                Vec3 u = d.scale(Math.cos(a)).add(r.scale(Math.sin(a) * way)).add(0, -0.12 * i * 0.3, 0), w = d.scale(Math.cos(b)).add(r.scale(Math.sin(b) * way)).add(0, -0.12 * (i + 1) * 0.3, 0);
                Net.beam(p, from.add(u.scale(3.6)), from.add(w.scale(3.6)), 0xE0000000 | color, 0.16f, 5);
                Net.beam(p, from.add(u.scale(4)), from.add(w.scale(4)), 0xC0000000 | glow(p), 0.03f, 5);
            }
            var all = cone(p, from, d, 4.8 * p.getScale(), 0.35);
            for (LivingEntity e : all) Shock.hurt(p, e, 9);
            if (all.isEmpty()) return;
            Net.buzz(p, side.ordinal(), 0.15f, 0.9f);
            Later.repeat(p, 12, n -> {
                for (LivingEntity e : all) if (e.isAlive()) { Shock.hurt(p, e, 2); Fx.puff(p, Fx.dust(0xB01020, 1), middle(e), 5, 0.2, 0); }
                return n < 3;
            });
        }
    }

    /** Spikes out of every bit of you. */
    static final class SpikeBurst extends Tap {
        SpikeBurst() { super("spike_burst", 110); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position().add(0, 0.9 * p.getScale(), 0);
            for (int i = 0; i < 26; i++) { // evenly round a ball
                double y = 1 - (i + 0.5) * 2 / 26, a = i * 2.399963, r = Math.sqrt(1 - y * y);
                Vec3 d = new Vec3(Math.cos(a) * r, y * 0.8 + 0.1, Math.sin(a) * r).normalize();
                if (d.y > 0.55) continue; // you want to see something
                show(p, Net.Show.SPIKE, c.add(d.scale(1.15 * p.getScale())).add(0, -0.45, 0), d, slime(p), 1.5 + p.getRandom().nextDouble() * 1.3);
            }
            for (LivingEntity e : Fx.living(p, c, 5)) { Shock.hurt(p, e, 13); Shock.shove(e, middle(e).subtract(c).normalize().scale(0.8).add(0, 0.35, 0)); }
            Fx.sound(p, SoundEvents.TRIDENT_HIT, 1f, 0.5f);
            Fx.sound(p, SoundEvents.SLIME_SQUISH, 1f, 0.4f);
            Net.buzz(p, 2, 0.3f, 1f);
        }
    }

    // ---------------------------------------------------------------- blight

    static final class AcidSpit extends Tap {
        AcidSpit() { super("acid_spit", 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.LLAMA_SPIT, 1f, 0.6f);
            PowerShot.spell(p, new ItemStack(Items.SLIME_BALL), aim.pos(), aim.dir(), 1.7f, at -> pool(p, at));
        }

        /** Where it lands it stays for a while and eats at whoever stands in it. */
        private static void pool(ServerPlayer p, Vec3 at) {
            Fx.sound(p, at, SoundEvents.SLIME_BLOCK_BREAK, 1f, 0.6f);
            for (LivingEntity e : Fx.living(p, at, 2.4)) { Shock.hurt(p, e, 7); effect(p, e, MobEffects.POISON, 80, 1); effect(p, e, MobEffects.WEAKNESS, 120, 0); }
            Vec3 g = ground(p, at);
            if (g == null) return;
            var dust = Fx.dust(glow(p), 1.5f);
            Later.repeat(p, 4, n -> {
                for (int i = 0; i < 5; i++) { double a = p.getRandom().nextDouble() * 6.28, r = Math.sqrt(p.getRandom().nextDouble()) * 2.4; Fx.puff(p, i == 0 ? ParticleTypes.ITEM_SLIME : dust, g.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), 1, 0.05, 0.01); }
                if (n % 3 == 0) { for (LivingEntity e : Fx.living(p, g, 2.2)) Shock.hurt(p, e, 2); Fx.sound(p, g, SoundEvents.FIRE_EXTINGUISH, 0.12f, 1.8f); }
                return n < 25;
            });
        }
    }

    /** A breath that eats armor: it does damage as if they wore none. */
    static final class Corrode extends Hold {
        Corrode() { super("corrode", 30); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 70) return;
            Aim a = SecondAbilities.eyes(p);
            Vec3 from = a.pos().add(a.dir().scale(0.6)).add(0, -0.15, 0);
            var dust = Fx.dust(glow(p), 1.2f);
            for (int i = 0; i < 4; i++) { double far = 1 + p.getRandom().nextDouble() * 5.5; Fx.puff(p, dust, from.add(a.dir().scale(far)).add(Fx.jitter(p.getRandom(), 0.09 * far)), 1, 0.05, 0); }
            if (ticks % 2 == 0) Fx.fly(p, ParticleTypes.ITEM_SLIME, from, a.dir().scale(0.5));
            if (ticks % 5 != 0) return;
            Fx.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.35f, 0.6f);
            Net.buzz(p, 2, 0.06f, 0.35f);
            for (LivingEntity e : cone(p, a.pos(), a.dir(), 7, 0.78)) { e.invulnerableTime = 0; e.hurt(p.damageSources().indirectMagic(p, p), 3 * dev.herovr.gear.Upgrades.power()); PerkEffects.hit(p, e, 3 * dev.herovr.gear.Upgrades.power()); effect(p, e, MobEffects.POISON, 60, 0); }
        }
    }

    // ---------------------------------------------------------------- brute

    /** Both arms, one hammer. */
    static final class HammerArms extends Tap {
        HammerArms() { super("hammer_arms", 55); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 d = ShieldBlock.flat(p.getLookAngle());
            Vec3 at = p.position().add(d.scale(2.6 * p.getScale())), g = ground(p, at);
            Vec3 c = g == null ? at : g;
            show(p, Net.Show.TENDRIL, c.add(0, 0.2, 0), Vec3.ZERO, slime(p), 9);
            show(p, Net.Show.TENDRIL, c.add(d.cross(UP).scale(0.5)).add(0, 0.2, 0), Vec3.ZERO, slime(p), 9);
            Later.repeat(p, 1, n -> {
                if (n < 4) return true;
                Shock.ring(p, c, 4.4, 16, 0.75);
                show(p, Net.Show.RING, c.add(0, 0.15, 0), UP, glow(p), 4.4);
                Fx.puff(p, ParticleTypes.EXPLOSION, c.add(0, 0.5, 0), 2, 0.6, 0);
                Fx.sound(p, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.6f);
                Net.buzz(p, 2, 0.3f, 1f);
                return false;
            });
        }
    }

    /** It wraps round you: almost nothing gets through. Let go, and it bursts outwards, harder the longer you held. */
    static final class GooShield extends Hold {
        GooShield() { super("goo_shield", 120); }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 100) return;
            effect(p, p, MobEffects.DAMAGE_RESISTANCE, 6, 3);
            effect(p, p, MobEffects.MOVEMENT_SLOWDOWN, 6, 1);
            Vec3 c = p.position().add(0, p.getBbHeight() / 2, 0);
            var dust = Fx.dust(slime(p), 1.9f);
            for (int i = 0; i < 7; i++) { double a = ticks * 0.3 + i * 0.9, y = Math.sin(ticks * 0.17 + i * 2.1); Fx.puff(p, dust, c.add(Math.cos(a) * p.getBbWidth() * 1.25, y * p.getBbHeight() * 0.55, Math.sin(a) * p.getBbWidth() * 1.25), 1, 0.05, 0); }
            if (ticks % 12 == 1) Fx.sound(p, SoundEvents.SLIME_BLOCK_PLACE, 0.6f, 0.5f);
        }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            float k = Math.min(1, ticks / 60f);
            Vec3 c = p.position().add(0, 1, 0);
            for (LivingEntity e : Fx.living(p, c, 3 + 2.5 * k)) { Shock.hurt(p, e, 4 + 10 * k); Shock.shove(e, middle(e).subtract(c).normalize().scale(0.7 + 0.8 * k).add(0, 0.35, 0)); }
            Fx.puff(p, Fx.dust(slime(p), 2.4f), c, 40, 1.2, 0);
            show(p, Net.Show.RING, c, UP, glow(p), 3 + 2.5 * k);
            Fx.sound(p, SoundEvents.SLIME_BLOCK_BREAK, 1.3f, 0.5f);
            Net.buzz(p, 2, 0.2f, 0.4f + 0.6f * k);
        }
    }

    // ---------------------------------------------------------------- hive

    /** Whoever you point at is yours for a minute. */
    static final class Infect extends Tap {
        Infect() { super("infect", 80); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 18, 0.9);
            show(p, Net.Show.TENDRIL, hit.at(), Vec3.ZERO, slime(p), 14);
            Fx.sound(p, SoundEvents.SLIME_ATTACK, 0.9f, 0.7f);
            if (hit.entity() instanceof LivingEntity e && !give(p, e, 20 * 60)) Shock.hurt(p, e, 7);
        }
    }

    /** Four little ones that hunt for you. */
    static final class CallSpawn extends Tap {
        CallSpawn() { super("call_spawn", 260); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Fx.sound(p, SoundEvents.SLIME_SQUISH, 1.2f, 1.4f);
            for (int i = 0; i < 4; i++) {
                Mob m = EntityType.SILVERFISH.create(p.serverLevel());
                if (m == null) return;
                double a = i * Math.PI / 2 + 0.7;
                m.moveTo(p.getX() + Math.cos(a) * 0.9, p.getY() + 0.3, p.getZ() + Math.sin(a) * 0.9, p.getYRot(), 0);
                m.addTag(Symbiotes.SPAWNLING);
                p.serverLevel().addFreshEntity(m);
                Infected.infect(m, p, slime(p), 20 * 25);
                m.setDeltaMovement(Math.cos(a) * 0.25, 0.35, Math.sin(a) * 0.25);
            }
        }
    }

    // ---------------------------------------------------------------- remedy

    /** Heals you and your friends and takes bad effects away. The undead and wild symbiotes can't stand it. */
    static final class Cleanse extends Tap {
        Cleanse() { super("cleanse", 200); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 c = p.position();
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), e -> e == p || e instanceof Player o && !p.canHarmPlayer(o) || e instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(p) || Infected.allied(e, p))) {
                e.heal(9);
                for (var x : List.copyOf(e.getActiveEffects())) if (x.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(x.getEffect());
                e.clearFire();
                Fx.puff(p, ParticleTypes.HEART, e == p ? p.position().add(p.getLookAngle().multiply(1.6, 0, 1.6)).add(0, 0.4, 0) : middle(e), 5, 0.5, 0); // not in your own face
            }
            for (LivingEntity e : Fx.living(p, c, 8)) if (e.getType().is(EntityTypeTags.UNDEAD) || Infected.of(e) != null) { Shock.hurt(p, e, 12); Shock.shove(e, ShieldBlock.flat(e.position().subtract(c)).scale(0.6).add(0, 0.3, 0)); }
            for (int i = 0; i < 3; i++) show(p, Net.Show.RING, c.add(0, 0.2 + i * 0.5, 0), UP, glow(p), 8 - i * 2);
            Fx.sound(p, SoundEvents.BEACON_ACTIVATE, 1f, 1.5f);
            Fx.sound(p, SoundEvents.PLAYER_LEVELUP, 0.5f, 1.6f);
            Net.buzz(p, 2, 0.3f, 0.6f);
        }
    }

    /** Pulls a symbiote off whoever has one, jar and all. On anyone else it takes their strength and gives it to you. */
    static final class Purge extends Tap {
        Purge() { super("purge", 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 20, 0.8);
            show(p, Net.Show.TENDRIL, hit.at(), Vec3.ZERO, slime(p), 14);
            Fx.sound(p, SoundEvents.SLIME_ATTACK, 0.8f, 1.4f);
            if (!(hit.entity() instanceof LivingEntity e)) return;
            Infected i = Infected.of(e);
            if (i != null && i.color() >= 0) {
                boolean wild = i.owner().isEmpty();
                Infected.cure((Mob) e);
                if (wild) e.spawnAtLocation(new ItemStack(dev.herovr.gear.ModContent.SAMPLE.get(), 2));
                Fx.puff(p, Fx.dust(i.color(), 2), middle(e), 40, 0.5, 0);
                Fx.sound(p, e.position(), SoundEvents.SLIME_BLOCK_BREAK, 1f, 0.6f);
                return;
            }
            float was = e.getHealth();
            Shock.hurt(p, e, 9);
            effect(p, e, MobEffects.WEAKNESS, 100, 1);
            p.heal(Math.max(0, was - e.getHealth()) * 0.6f);
        }
    }
}
