package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.gear.Upgrades;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Photokinesis: light goes where you want it. Nothing here does damage. */
public final class LightAbilities {
    private LightAbilities() {}

    private static final int MOST = 10;
    private static final Map<UUID, Deque<GlobalPos>> HUNG = new HashMap<>();

    private static int color(ServerPlayer p) { return Fx.color(p, GearSlot.HEAD, 0xFFF2C0); }

    /** Light goes round you and whoever of yours stands close. */
    static final class BendLight extends Timed {
        BendLight() { super(HeroVR.id("bend_light"), 400, 300); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            if (!on) p.removeEffect(MobEffects.INVISIBILITY);
            for (int i = 0; i < 12; i++) Fx.fly(p, ParticleTypes.END_ROD, p.position().add(Fx.jitter(p.getRandom(), 0.3)).add(0, 1, 0), Fx.jitter(p.getRandom(), 0.06));
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, on ? 1.6f : 1.1f);
            Fx.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.6f, on ? 1.5f : 1f);
        }

        private static void hide(LivingEntity e) {
            MobEffectInstance now = e.getEffect(MobEffects.INVISIBILITY);
            if (now == null || now.getDuration() < 15) e.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false, true));
        }

        @Override
        void during(ServerPlayer p) {
            if (p.tickCount % 5 != 0) return;
            hide(p);
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4 * Upgrades.wide()),
                e -> e instanceof Player o && o != p && !p.canHarmPlayer(o) || e instanceof OwnableEntity t && p.getUUID().equals(t.getOwnerUUID()))) hide(e);
            for (LivingEntity e : Fx.living(p, p.position(), 32)) if (e instanceof Mob m && m.distanceTo(p) > 2.5) DuskAbilities.lose(p, m);
        }
    }

    /** Everybody in front of you who looks is blind for a while. */
    static final class Dazzle extends Ability {
        Dazzle() { super(HeroVR.id("dazzle"), Kind.TAP, 140); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 from = Fx.nozzle(p, aim);
            for (LivingEntity e : Fx.living(p, aim.pos(), 16 * Upgrades.range())) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(aim.pos());
                if (to.length() > 2 && to.normalize().dot(aim.dir()) < 0.5 || !p.hasLineOfSight(e)) continue;
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, Upgrades.last(120), 0), p);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Upgrades.last(70), 2), p);
                if (e instanceof Mob m && m.getMaxHealth() < 150) blind(p, m, Upgrades.last(120));
                Fx.puff(p, ParticleTypes.END_ROD, e.getEyePosition(), 6, 0.2, 0.03);
            }
            Fx.puff(p, ParticleTypes.FLASH, from.add(aim.dir().scale(1.5)), 1, 0, 0);
            for (int i = 0; i < 46; i++) Fx.fly(p, ParticleTypes.END_ROD, from, aim.dir().add(Fx.jitter(p.getRandom(), 0.32)).normalize().scale(0.5 + p.getRandom().nextDouble() * 0.6));
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), from.add(aim.dir().scale(1.2)), aim.dir(), color(p), 5));
            Fx.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8f, 1.9f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.6f);
            Net.buzz(p, 2, 0.2f, 1f);
        }
    }

    /** It can't see anyone, so it stumbles about. */
    private static void blind(ServerPlayer p, Mob m, int ticks) {
        Later.repeat(p, 5, n -> {
            if (!m.isAlive() || n * 5 >= ticks) return false;
            m.setTarget(null);
            if (n % 5 == 0) { Vec3 to = m.position().add(p.getRandom().nextGaussian() * 4, 0, p.getRandom().nextGaussian() * 4); m.getNavigation().moveTo(to.x, to.y, to.z, 0.8); }
            return true;
        });
    }

    /** Three lights go round you, and it's as bright as day wherever you go. They're drawn by client/LightLooks. */
    static final class FollowLights extends Ability {
        FollowLights() { super(HeroVR.id("follow_lights"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, on ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, on ? 1.5f : 0.8f); }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.tickCount % 2 != 0) return;
            BlockPos at = BlockPos.containing(p.getEyePosition());
            if (p.level().getBlockState(at).isAir()) p.level().setBlock(at, ModContent.LUMEN.get().defaultBlockState(), 2);
        }
    }

    /** One stays where you point, for five minutes. */
    static final class HangLight extends Ability {
        HangLight() { super(HeroVR.id("hang_light"), Kind.TAP, 8); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 32, 0);
            BlockPos at = BlockPos.containing(hit.at().subtract(aim.dir().scale(0.35)));
            var there = p.level().getBlockState(at);
            if (!there.isAir() && !there.is(ModContent.LUMEN.get()) || !p.level().mayInteract(p, at)) { Fx.sound(p, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 0.7f); return; }
            p.level().setBlockAndUpdate(at, ModContent.LUMEN.get().defaultBlockState().setValue(Lumen.LEFT, 3));
            Deque<GlobalPos> mine = HUNG.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
            GlobalPos g = GlobalPos.of(p.level().dimension(), at);
            mine.remove(g);
            mine.add(g);
            if (mine.size() > MOST) {
                GlobalPos old = mine.poll();
                var l = p.server.getLevel(old.dimension());
                if (l != null && l.isLoaded(old.pos()) && l.getBlockState(old.pos()).is(ModContent.LUMEN.get())) l.removeBlock(old.pos(), false);
            }
            Vec3 c = Vec3.atCenterOf(at), from = Fx.nozzle(p, aim);
            int n = (int) Math.min(24, c.distanceTo(from) * 1.5);
            for (int i = 0; i < n; i++) Fx.fly(p, ParticleTypes.END_ROD, from.lerp(c, i / (double) n), Vec3.ZERO);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.8f);
            Fx.sound(p, c, SoundEvents.AMETHYST_CLUSTER_PLACE, 1f, 1.4f);
        }
    }

    /** Everything alive around you glows, through walls too, and nobody stays invisible. */
    static final class Reveal extends Ability {
        Reveal() { super(HeroVR.id("reveal"), Kind.TAP, 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (LivingEntity e : Fx.living(p, p.position(), 24)) {
                e.removeEffect(MobEffects.INVISIBILITY);
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, Upgrades.last(300), 0, false, false), p);
            }
            for (int i = 0; i < 3; i++) Net.show(p, new Net.Show(Net.Show.RING, p.getId(), p.position().add(0, 0.2 + i * 0.6, 0), new Vec3(0, 1, 0), color(p), 14 - i * 3));
            for (int i = 0; i < 40; i++) { double a = i * Math.PI / 20; Fx.fly(p, ParticleTypes.END_ROD, p.position().add(0, 1, 0), new Vec3(Math.cos(a) * 0.6, 0.02, Math.sin(a) * 0.6)); }
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.8f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5f, 1.2f);
        }
    }

    static void forget(ServerPlayer p) { HUNG.remove(p.getUUID()); }
}
