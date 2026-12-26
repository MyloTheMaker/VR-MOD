package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.WebShotEntity;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

final class WebAbilities {
    private WebAbilities() {}

    static final int WEB = 0xFFF2F4FA;

    /** A glob of web: a little damage, and whoever it hits is stuck in place for a few seconds. */
    static final class Shot extends Ability {
        Shot() { super(HeroVR.id("web_shot"), Kind.TAP, 5); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            WebShotEntity e = new WebShotEntity(p, p.serverLevel());
            e.setPos(aim.pos());
            e.shoot(aim.dir().x, aim.dir().y, aim.dir().z, (float) (2.6 * dev.herovr.gear.Upgrades.range()), 0.4f);
            p.serverLevel().addFreshEntity(e);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8f, 1.7f);
        }
    }

    /** Pulls a creature or a dropped item to you. */
    static final class Yank extends Ability {
        Yank() { super(HeroVR.id("web_yank"), Kind.TAP, 12); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Ray hit = Ray.cast(p, aim, 32, 0.6);
            Net.beam(p, aim.pos(), hit.at(), 0xFF000000 | GearItem.glow(Loadout.of(p), GearSlot.wrist(side), WEB), 0.03f, 8);
            Entity e = hit.entity();
            if (e == null) {
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.6f, 1.8f);
                return;
            }
            Vec3 to = p.getEyePosition().subtract(e.position());
            double d = to.length();
            Vec3 v = to.scale(1 / Math.max(d, 0.1)).scale(Math.min(2.4, 0.35 + d * 0.13)).add(0, e instanceof ItemEntity ? 0.15 : 0.3, 0);
            e.setDeltaMovement(v);
            e.hurtMarked = true;
            e.fallDistance = 0;
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1f, 1.3f);
        }
    }
}
