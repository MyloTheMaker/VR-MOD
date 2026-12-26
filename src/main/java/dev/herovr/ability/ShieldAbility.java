package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.ShieldEntity;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

/**
 * Hold it, let go to throw. It bounces off walls and between enemies and comes back. While it's out, the ability counts
 * as "on", so everyone's client hides it from your arm and you can't throw a second one.
 */
final class ShieldAbility extends Ability {
    ShieldAbility() { super(HeroVR.id("shield_throw"), Kind.HOLD, 4); }

    @Override
    public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
        Loadout l = Loadout.of(p);
        if (l.isOn(this) || !l.provides(this, side)) return;
        ShieldEntity e = new ShieldEntity(p, p.serverLevel());
        e.setItem(l.gear(GearSlot.wrist(side)));
        e.setPos(aim.pos());
        e.shoot(aim.dir().x, aim.dir().y, aim.dir().z, dev.herovr.gear.Upgrades.now() ? 2.3f : 1.7f, 0f);
        p.serverLevel().addFreshEntity(e);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 1.2f);
        Loadout.set(p, l.withOn(this, true));
    }

    /** If it got lost (unloaded, removed by a command), it's simply back. */
    @Override
    public void onTick(ServerPlayer p) {
        if (p.tickCount % 20 != 0) return;
        boolean out = !p.serverLevel().getEntitiesOfClass(ShieldEntity.class, new AABB(p.blockPosition()).inflate(128), s -> s.getOwner() == p).isEmpty();
        if (!out) back(p);
    }

    static void back(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        if (l.isOn(Abilities.SHIELD_THROW)) Loadout.set(p, l.withOn(Abilities.SHIELD_THROW, false));
    }
}
