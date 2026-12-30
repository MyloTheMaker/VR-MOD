package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.Bouncer;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.gear.Upgrades;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Jump-and-run heroes: bouncing fire, chained jumps, hopping on heads, clouds and prize boxes. The jumping itself is in client/Moves. */
public final class LeaperAbilities {
    private LeaperAbilities() {}

    /** Throws a player up, and keeps how fast they were going otherwise. Only they know that themselves, so it's what we measured. */
    public static void hop(ServerPlayer p, double up) {
        Vec3 v = SetPowers.velocity(p);
        p.setDeltaMovement(v.x, up, v.z);
        p.hurtMarked = true;
        p.hasImpulse = true;
        p.fallDistance = 0;
        PowerServer.cushion(p, 60);
    }

    /** Coming down on something? The server only knows by watching. */
    public static boolean falling(ServerPlayer p) { return !p.onGround() && SetPowers.velocity(p).y < -0.1 && !p.getAbilities().flying && !p.isInWater(); }

    static final class BounceFire extends Ability {
        BounceFire() { super(HeroVR.id("bounce_fire"), Kind.TAP, 8); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Bouncer.launch(p, Bouncer.Kind.FIRE, ModContent.HOP_FLAME.toStack(), Fx.nozzle(p, aim), aim.dir().scale(0.75));
            Fx.sound(p, SoundEvents.FIRECHARGE_USE, 0.6f, 1.7f);
        }
    }

    static final class SpinDisc extends Ability {
        SpinDisc() { super(HeroVR.id("spin_disc"), Kind.TAP, 50); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 d = ShieldBlock.flat(aim.dir());
            Bouncer.launch(p, Bouncer.Kind.DISC, Loadout.of(p).gear(GearSlot.wrist(side)), Fx.nozzle(p, aim), d.scale(0.8).add(0, Math.min(0.1, aim.dir().y * 0.5), 0));
            Fx.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.5f);
        }
    }

    /** It hangs in the air for a while, and whoever comes down on it is thrown up again. While it's out this counts as on. */
    static final class CapToss extends Ability {
        CapToss() { super(HeroVR.id("cap_toss"), Kind.TAP, 10); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Loadout l = Loadout.of(p);
            if (l.isOn(this)) return;
            Bouncer.launch(p, Bouncer.Kind.CAP, l.gear(GearSlot.HEAD), Fx.nozzle(p, aim), aim.dir().scale(1.1 * Upgrades.range()));
            Loadout.set(p, l.withOn(this, true));
            Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.6f);
        }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.tickCount % 20 == 0 && p.serverLevel().getEntitiesOfClass(Bouncer.class, p.getBoundingBox().inflate(128), b -> b.getOwner() == p && b.kind() == Bouncer.Kind.CAP).isEmpty()) back(p);
        }
    }

    public static void back(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        if (l.isOn(Abilities.CAP_TOSS)) Loadout.set(p, l.withOn(Abilities.CAP_TOSS, false));
    }

    /** The pinwheel takes you up (client/Moves), and then you sail down. */
    static final class WhirlUp extends Ability {
        WhirlUp() { super(HeroVR.id("whirl_up"), Kind.TAP, 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (LivingEntity e : Fx.living(p, p.position(), 3.5)) { Shock.hurt(p, e, 4); Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.6).add(0, 0.5, 0)); }
            PowerServer.cushion(p, 160);
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, Upgrades.last(110), 0, true, false, false));
            for (int i = 0; i < 26; i++) { double a = i * 0.7; Fx.fly(p, ParticleTypes.CLOUD, p.position().add(Math.cos(a) * 0.7, i * 0.05, Math.sin(a) * 0.7), new Vec3(-Math.sin(a) * 0.16, 0.05, Math.cos(a) * 0.16)); }
            Fx.sound(p, SoundEvents.BREEZE_JUMP, 1f, 1.3f);
        }
    }

    /** Three jumps in a row go higher and higher, walls can be kicked off, and heads are for landing on. */
    static final class JumpChain extends Ability {
        JumpChain() { super(HeroVR.id("jump_chain"), Kind.TOGGLE, 0); }

        @Override
        public void onTick(ServerPlayer p) {
            PowerServer.cushion(p, 4);
            if (!falling(p) || p.isShiftKeyDown() || p.isPassenger()) return;
            double fast = -SetPowers.velocity(p).y;
            for (Entity e : Shock.near(p, p.position(), 3 + p.getScale())) {
                if (!(e instanceof LivingEntity)) continue;
                var box = e.getBoundingBox();
                // your feet are over its head, or were a moment ago
                if (!box.inflate(0.25 * p.getScale(), 0, 0.25 * p.getScale()).intersects(p.getBoundingBox().expandTowards(0, -0.35, 0)) || p.getY() + fast * 1.2 < box.maxY - 0.15) continue;
                if (!PowerServer.ready(p, HeroVR.id("stomp"), 4)) return;
                Shock.hurt(p, e, (float) (5 + Math.min(9, fast * 5)));
                Fx.puff(p, ParticleTypes.CRIT, new Vec3(e.getX(), box.maxY, e.getZ()), 14, 0.25, 0.25);
                Fx.sound(p, SoundEvents.SLIME_BLOCK_FALL, 1f, 1.6f);
                Net.show(p, new Net.Show(Net.Show.RING, p.getId(), new Vec3(e.getX(), box.maxY + 0.05, e.getZ()), new Vec3(0, 1, 0), Fx.color(p, GearSlot.BELT, 0xFFB02E), 1.4f));
                Net.buzz(p, 2, 0.1f, 0.8f);
                hop(p, 0.72);
                return;
            }
        }
    }

    /** More than three times your size for twelve seconds. Whoever is in the way gets run over. */
    static final class GiantRush extends Timed {
        static final float SIZE = 3.2f;
        GiantRush() { super(HeroVR.id("giant_rush"), 240, 900); }

        @Override public boolean canToggle(ServerPlayer p, boolean on) { return super.canToggle(p, on) && (!on || SizeAbility.room(p, SIZE)); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            Fx.sound(p, on ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT, 1.5f, on ? 0.6f : 1.2f);
            if (on) Fx.sound(p, SoundEvents.PLAYER_LEVELUP, 0.7f, 0.7f);
        }

        @Override
        void during(ServerPlayer p) {
            if (SetPowers.velocity(p).horizontalDistance() < 0.08 && !falling(p)) return;
            for (Entity e : Shock.near(p, p.getBoundingBox().getCenter(), 1.2 * p.getScale())) {
                if (!(e instanceof LivingEntity) || !e.getBoundingBox().intersects(p.getBoundingBox().inflate(0.35)) || !PowerServer.ready(p, HeroVR.id("trample/" + e.getId()), 10)) continue;
                Shock.hurt(p, e, 8);
                Shock.shove(e, ShieldBlock.flat(SetPowers.velocity(p)).scale(0.9).add(0, 0.55, 0));
                Fx.sound(p, e.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1f, 0.7f);
            }
            if (p.onGround() && p.tickCount % 7 == 0) {
                Fx.sound(p, SoundEvents.MACE_SMASH_GROUND, 0.35f, 0.7f);
                Fx.puff(p, ParticleTypes.CLOUD, p.position().add(0, 0.1, 0), 8, 0.7, 0.04);
            }
        }
    }

    /** For ten seconds nothing hurts you (SetPowers), you're quick, and touching is enough. */
    static final class RainbowRush extends Timed {
        /** A little run up and down, half a second long. */
        private static final float[] TUNE = {1f, 1.335f, 1.498f, 2f, 1.498f, 1.682f, 1.335f, 1.122f};
        RainbowRush() { super(HeroVR.id("rainbow_rush"), 200, 1200); }

        @Override
        void changed(ServerPlayer p, boolean on) {
            if (!on) Fx.modify(p, Attributes.MOVEMENT_SPEED, id, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            Fx.sound(p, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.8f);
        }

        @Override
        void during(ServerPlayer p) {
            Fx.modify(p, Attributes.MOVEMENT_SPEED, id, 0.55, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            p.clearFire();
            for (Entity e : Shock.near(p, p.getBoundingBox().getCenter(), 1 + p.getScale())) {
                if (!(e instanceof LivingEntity) || !e.getBoundingBox().intersects(p.getBoundingBox().inflate(0.3)) || !PowerServer.ready(p, HeroVR.id("rush/" + e.getId()), 10)) continue;
                Shock.hurt(p, e, 9);
                Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.9).add(0, 0.6, 0));
                Fx.puff(p, ParticleTypes.FIREWORK, e.getBoundingBox().getCenter(), 12, 0.2, 0.15);
            }
            for (int i = 0; i < 3; i++) {
                int color = java.awt.Color.HSBtoRGB((p.tickCount * 0.045f + i * 0.12f) % 1, 0.75f, 1) & 0xFFFFFF;
                Vec3 back = ShieldBlock.flat(p.getLookAngle()).scale(-0.55 * p.getScale()); // behind you, so they don't fill your view
                Fx.puff(p, Fx.dust(color, 1.2f), p.position().add(back).add(Fx.jitter(p.getRandom(), 0.12)).add(0, (0.3 + 0.45 * i) * p.getScale(), 0), 1, 0.08, 0);
            }
            if (p.tickCount % 3 == 0) Fx.sound(p, SoundEvents.NOTE_BLOCK_BIT.value(), 0.35f, TUNE[p.tickCount / 3 % TUNE.length]);
        }
    }

    /** In the air: right under your feet, and it stops your fall. On the ground: a step where you point. */
    static final class CloudStep extends Ability {
        CloudStep() { super(HeroVR.id("cloud_step"), Kind.TAP, 12); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            boolean air = !p.onGround();
            BlockPos c = air ? BlockPos.containing(p.getX(), p.getY() - (SetPowers.velocity(p).y < -0.7 ? 2 : 1), p.getZ()) : BlockPos.containing(Ray.cast(p, aim, 7, 0).at().subtract(aim.dir().scale(0.4)));
            int n = 0;
            for (int x = -1; x < 2; x++) for (int z = -1; z < 2; z++) {
                BlockPos at = c.offset(x, 0, z);
                var there = p.level().getBlockState(at);
                if (there.is(ModContent.CLOUD.get())) { p.level().scheduleTick(at, ModContent.CLOUD.get(), 160); n++; continue; }
                if (!there.isAir() || !p.level().mayInteract(p, at) || p.level().isOutsideBuildHeight(at)) continue;
                if (p.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(at))) continue; // not into yourself
                p.level().setBlockAndUpdate(at, ModContent.CLOUD.get().defaultBlockState());
                n++;
            }
            if (n == 0) return;
            if (air) { hop(p, 0.05); PowerServer.cushion(p, 40); }
            Fx.puff(p, ParticleTypes.CLOUD, c.getCenter(), 14, 0.9, 0.03);
            Fx.sound(p, c.getCenter(), SoundEvents.WOOL_PLACE, 1.2f, 1.5f);
            Fx.sound(p, c.getCenter(), SoundEvents.BREEZE_LAND, 0.6f, 1.6f);
        }
    }

    /** A box over your way. Jump against it from below (or punch it), three times. */
    static final class PrizeBoxes extends Ability {
        PrizeBoxes() { super(HeroVR.id("prize_box"), Kind.TAP, 600); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 d = ShieldBlock.flat(p.getLookAngle());
            // within reach of a real hand, or of a jump
            BlockPos at = BlockPos.containing(p.getX() + d.x * 1.3, p.getY() + (VR.isVR(p) ? 2.05 : 3.05), p.getZ() + d.z * 1.3);
            if (!p.level().getBlockState(at).isAir() || !p.level().mayInteract(p, at) || p.level().isOutsideBuildHeight(at)) {
                PowerServer.setWait(p, id.withSuffix("/" + side.ordinal()), 10);
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.herovr.no_room"), true);
                return;
            }
            p.level().setBlockAndUpdate(at, ModContent.PRIZE_BOX.get().defaultBlockState());
            Fx.puff(p, ParticleTypes.FIREWORK, at.getCenter(), 18, 0.3, 0.08);
            Fx.sound(p, at.getCenter(), SoundEvents.CHISELED_BOOKSHELF_INSERT, 1f, 1.4f);
            Fx.sound(p, at.getCenter(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
        }
    }

    /** Leaper set: whoever you beat leaves coins behind. */
    public static void beaten(LivingEntity e, Entity by) {
        if (e instanceof Player || !(by instanceof ServerPlayer p) || !GearSet.LEAPER.worn(p)) return;
        coins(p, e.position().add(0, e.getBbHeight() / 2, 0), 3 + (int) Math.min(5, e.getMaxHealth() / 20));
    }

    static void coins(ServerPlayer p, Vec3 at, int n) {
        double turn = p.getRandom().nextDouble() * 6;
        for (int i = 0; i < n; i++) { // in a ring, so none stays lying on the box
            double a = turn + i * Math.PI * 2 / n;
            ItemEntity c = new ItemEntity(p.level(), at.x, at.y, at.z, ModContent.HERO_COIN.toStack(), Math.cos(a) * 0.13, 0.32 + p.getRandom().nextDouble() * 0.12, Math.sin(a) * 0.13);
            c.setPickUpDelay(12);
            p.level().addFreshEntity(c);
        }
        Fx.sound(p, at, SoundEvents.NOTE_BLOCK_CHIME.value(), 1f, 1.6f);
    }

}
