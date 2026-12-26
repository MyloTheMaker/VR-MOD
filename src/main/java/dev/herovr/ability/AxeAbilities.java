package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.cosmic.Core;
import dev.herovr.entity.AxeEntity;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Skysplitter: an axe for storms. Click = swing, hold and let go = throw, press again = it comes back. In VR you swing
 * and throw it yourself, and raise your open hand to call it. While it's out, AXE_THROW counts as "on".
 */
public final class AxeAbilities {
    private AxeAbilities() {}

    static final int SPARK = 0x9AD0FF;
    /** Who swings it themselves, also where the server has no Vivecraft to ask. */
    static final java.util.Set<java.util.UUID> HANDS = new java.util.HashSet<>();

    static Side side(Loadout l) {
        for (Side s : Side.values()) if (l.gear(GearSlot.wrist(s)).is(dev.herovr.gear.ModContent.STORM_AXE.get())) return s;
        return null;
    }

    /** The one core it can take, or null. */
    public static Core core(ItemStack axe) { return Core.in(axe).isEmpty() ? null : Core.in(axe).getFirst(); }

    /** Real lightning to look at, but only our own damage: it burns nothing down. */
    public static void lightning(ServerPlayer p, Vec3 at, double r, float damage) {
        var bolt = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
        if (bolt != null) { bolt.moveTo(at); bolt.setVisualOnly(true); p.serverLevel().addFreshEntity(bolt); }
        for (LivingEntity e : Fx.living(p, at, r)) { Shock.hurt(p, e, damage); Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, e.getBoundingBox().getCenter(), 12, 0.3, 0.3); }
        Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, at.add(0, 0.3, 0), 30, 0.5, 0.5);
    }

    public static void touch(ServerPlayer p, Core c, Vec3 at) { CoreAbilities.touch(p, c, at); }

    static final class Throw extends Ability {
        Throw() { super(HeroVR.id("axe_throw"), Kind.HOLD, 6); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) { if (Loadout.of(p).isOn(this)) recall(p); }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            Loadout l = Loadout.of(p);
            if (l.isOn(this) || side(l) == null || !PowerServer.ready(p, id.withSuffix("_away"), 0)) return;
            if (ticks < 6 && !VR.isVR(p) && !HANDS.contains(p.getUUID())) { swing(p, p.getEyePosition(), aim.dir(), 1, false); return; }
            AxeEntity e = new AxeEntity(p, p.serverLevel());
            e.setItem(l.gear(GearSlot.wrist(side(l))));
            e.setPos(aim.pos());
            e.shoot(aim.dir().x, aim.dir().y, aim.dir().z, 2f, 0);
            p.serverLevel().addFreshEntity(e);
            Fx.sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.7f);
            Fx.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6f, 1.3f);
            Loadout.set(p, l.withOn(this, true));
        }

        /** Where it got stuck it stays. */
        @Override public void onTick(ServerPlayer p) { Away.keep(p, this, dev.herovr.gear.ModContent.THROWN_AXE.get(), AxeEntity::thrower, at -> appear(p, at).stick()); }
    }

    private static AxeEntity appear(ServerPlayer p, Vec3 at) {
        AxeEntity e = new AxeEntity(p, p.serverLevel());
        Loadout l = Loadout.of(p);
        if (side(l) != null) e.setItem(l.gear(GearSlot.wrist(side(l))));
        e.setPos(at);
        p.serverLevel().addFreshEntity(e);
        return e;
    }

    public static void back(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        if (l.isOn(Abilities.AXE_THROW)) Loadout.set(p, l.withOn(Abilities.AXE_THROW, false));
    }

    static void recall(ServerPlayer p) {
        Away.recall(p, Abilities.AXE_THROW, dev.herovr.gear.ModContent.THROWN_AXE.get(), AxeEntity::thrower, AxeEntity::call, at -> appear(p, at).call());
        // so letting go of the button that called it doesn't throw it again
        PowerServer.setWait(p, Abilities.AXE_THROW.id.withSuffix("_away"), 12);
        Fx.sound(p, SoundEvents.TRIDENT_RETURN, 1f, 0.7f);
    }

    /** From a real swing in VR (from: your hand, dir: where it was going) or a click. */
    static void swing(ServerPlayer p, Vec3 from, Vec3 dir, float strength, boolean real) {
        Loadout l = Loadout.of(p);
        Side side = side(l);
        if (side == null || l.isOn(Abilities.AXE_THROW) || !PowerServer.ready(p, HeroVR.id("axe_swing"), 8)) return;
        Vec3 look = p.getLookAngle(), c = real ? from.add(dir.scale(0.5)) : from.add(look.scale(1.6));
        int color = Fx.color(p, side, SPARK);
        if (!real) { // the arc it cuts, for those who don't swing themselves
            Vec3 r = ShieldBlock.flat(look).cross(new Vec3(0, 1, 0));
            for (int i = 0; i < 8; i++) {
                double a = (i - 4) * 0.23, b = a + 0.23;
                Net.beam(p, from.add(look.scale(Math.cos(a) * 3)).add(r.scale(-Math.sin(a) * 3)).add(0, 0.5 - i * 0.12, 0), from.add(look.scale(Math.cos(b) * 3)).add(r.scale(-Math.sin(b) * 3)).add(0, 0.38 - i * 0.12, 0), 0xC0000000 | color, 0.08f, 5);
            }
        }
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
        boolean any = false;
        for (LivingEntity e : Fx.living(p, c, (real ? 1.5 : 2.7) * p.getScale())) {
            if (!real && e.getBoundingBox().getCenter().subtract(from).normalize().dot(look) < 0.3) continue;
            Shock.hurt(p, e, 6 + 6 * strength);
            Shock.shove(e, (real ? dir : look).scale(0.6 * strength).add(0, 0.25, 0));
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, e.getBoundingBox().getCenter(), 12, 0.25, 0.3);
            any = true;
        }
        if (!any) return;
        Fx.sound(p, SoundEvents.TRIDENT_HIT, 1f, 0.6f);
        Net.buzz(p, side.ordinal(), 0.18f, 1f);
    }

    /** Lightning, chained to everyone near. */
    static final class Strike extends Ability {
        Strike() { super(HeroVR.id("axe_strike"), Kind.TAP, 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 48, 1).at();
            int color = Fx.color(p, GearSlot.wrist(side), SPARK);
            lightning(p, at, 3, 14);
            var all = Fx.living(p, at, 9);
            Vec3 last = at.add(0, 1, 0);
            for (int i = 0; i < Math.min(6, all.size()); i++) { Vec3 c = all.get(i).getBoundingBox().getCenter(); Fx.zigzag(p, last, c, color); Shock.hurt(p, all.get(i), 5); last = c; }
            Loadout l = Loadout.of(p);
            Core k = side(l) == null ? null : core(l.gear(GearSlot.wrist(side(l))));
            if (k != null) CoreAbilities.touch(p, k, at);
            Fx.sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), 2f, 1f);
            Net.buzz(p, 2, 0.3f, 1f);
        }
    }

    /** It pulls you along; the pull itself is in client/Flight. Whoever is in the way finds out. */
    static final class Ride extends Ability {
        Ride() { super(HeroVR.id("axe_ride"), Kind.HOLD, 10); }
        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (Loadout.of(p).isOn(Abilities.AXE_THROW)) return;
            PowerServer.cushion(p, 60);
            Aim a = PowerServer.aim(p, side);
            Vec3 tip = a.pos().add(a.dir().scale(0.6));
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, tip, 2, 0.15, 0.15);
            if (ticks % 3 == 0) Fx.puff(p, ParticleTypes.CLOUD, p.position(), 1, 0.2, 0.01);
            if (ticks % 12 == 1) Fx.sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.35f, 1.3f);
            if (p.getDeltaMovement().length() < 0.1 && ticks < 5) return;
            for (LivingEntity e : Fx.living(p, p.position().add(0, 1, 0), 2.2)) if (PowerServer.ready(p, id.withSuffix("/" + e.getId()), 15)) { Shock.hurt(p, e, 8); Shock.shove(e, a.dir().scale(0.9).add(0, 0.4, 0)); Net.buzz(p, side.ordinal(), 0.15f, 1f); }
        }
    }
}
