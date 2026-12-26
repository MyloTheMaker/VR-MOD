package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/** Ice. Whatever it puts in the world melts by itself (see FrostBlock). */
public final class FrostAbilities {
    private FrostAbilities() {}

    public static final double REACH = 16;

    /** Colder. Frozen through after about two seconds of the beam. */
    static void chill(ServerPlayer p, LivingEntity e, int ticks) {
        e.clearFire();
        e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 120, e.getTicksFrozen() + ticks));
        boolean solid = e.isFullyFrozen();
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dev.herovr.gear.Upgrades.last(solid ? 60 : 20), solid ? 9 : 2, false, false), p);
        if (solid && PowerServer.ready(p, HeroVR.id("frozen/" + e.getId()), 60)) {
            Fx.sound(p, e.position(), SoundEvents.GLASS_PLACE, 1f, 0.6f);
            Fx.puff(p, ParticleTypes.SNOWFLAKE, e.getBoundingBox().getCenter(), 20, 0.4, 0.05);
        }
    }

    /** Drawn by client/HeldLooks. */
    static final class Beam extends Ability {
        Beam() { super(HeroVR.id("ice_beam"), Kind.HOLD, 0); }

        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            Aim aim = PowerServer.aim(p, side);
            Ray hit = Ray.cast(p, aim, REACH, 0.4);
            Fx.puff(p, ParticleTypes.SNOWFLAKE, hit.at(), 3, 0.2, 0.03);
            if (ticks % 5 == 0) { Fx.sound(p, SoundEvents.POWDER_SNOW_STEP, 0.6f, 1.6f); Net.buzz(p, side.ordinal(), 0.1f, 0.3f); }
            if (hit.entity() instanceof LivingEntity e) {
                chill(p, e, 6);
                if (ticks % 10 == 0) Shock.hurt(p, e, 2);
            } else if (ticks % 2 == 0) {
                water(p, aim);
                RiptideAbilities.douse(p, hit.at());
            }
        }
    }

    /** Freezes the water you point at. */
    private static void water(ServerPlayer p, Aim aim) {
        var hit = p.level().clip(new net.minecraft.world.level.ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(REACH * dev.herovr.gear.Upgrades.range())),
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY, p));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || p.level().getFluidState(hit.getBlockPos()).isEmpty()) return;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) lay(p, hit.getBlockPos().offset(x, 0, z));
    }

    /** One block of ice that melts, in air or water only, and only where this player may build. */
    static boolean lay(ServerPlayer p, BlockPos at) {
        BlockState now = p.level().getBlockState(at);
        boolean water = now.getFluidState().is(Fluids.WATER) && now.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock;
        if (!now.isAir() && !water || !p.level().isInWorldBounds(at) || !p.level().mayInteract(p, at) || !p.mayBuild()) return false;
        return p.level().setBlockAndUpdate(at, ModContent.FROST.get().defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, water));
    }

    static final class Burst extends Ability {
        Burst() { super(HeroVR.id("frost_burst"), Kind.TAP, 90); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (LivingEntity e : Fx.living(p, aim.pos(), 8)) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(aim.pos());
                if (to.length() > 1.6 && to.normalize().dot(aim.dir()) < 0.5) continue;
                Shock.hurt(p, e, 5);
                Shock.shove(e, aim.dir().scale(0.4));
                chill(p, e, 400);
            }
            Vec3 from = Fx.nozzle(p, aim);
            for (int i = 0; i < 60; i++) Fx.fly(p, i % 3 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, from, aim.dir().add(Fx.jitter(p.getRandom(), 0.28)).scale(0.35 + p.getRandom().nextDouble() * 0.4));
            Fx.sound(p, SoundEvents.GLASS_BREAK, 1f, 0.7f);
            Fx.sound(p, SoundEvents.PLAYER_HURT_FREEZE, 1f, 0.8f);
            Net.buzz(p, side.ordinal(), 0.3f, 1f);
        }
    }

    /** Ice under your feet wherever you go. Jump to go up a step, sneak to drop. */
    static final class Path extends Ability {
        Path() { super(HeroVR.id("frost_path"), Kind.TOGGLE, 0); }

        @Override public void toggled(ServerPlayer p, boolean on) { Fx.sound(p, on ? SoundEvents.GLASS_PLACE : SoundEvents.GLASS_BREAK, 0.6f, 1.4f); }

        @Override
        public void onTick(ServerPlayer p) {
            if (p.isShiftKeyDown() || p.isPassenger() || p.isUnderWater() || p.getAbilities().flying) return;
            Vec3 v = SetPowers.velocity(p);
            if (v.y > 0.02) return; // on the way up from a jump
            int y = (int) Math.floor(p.getY() - 0.3 + Math.min(0, v.y) * 3); // falling: low enough that your own game hears about it in time
            boolean laid = false;
            // ahead of you too, so it's there before you are
            for (int step = 0; step <= 4; step++) {
                Vec3 at = p.position().add(v.x * step * 2, 0, v.z * step * 2);
                for (double x = -0.7; x <= 0.7; x += 0.7) for (double z = -0.7; z <= 0.7; z += 0.7) laid |= lay(p, BlockPos.containing(at.x + x, y, at.z + z));
            }
            if (!laid) return;
            PowerServer.cushion(p, 40);
            Fx.puff(p, ParticleTypes.SNOWFLAKE, p.position(), 3, 0.4, 0.02);
            if (p.tickCount % 4 == 0) Fx.sound(p, SoundEvents.POWDER_SNOW_STEP, 0.5f, 1.4f);
        }
    }
}
