package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.Rift;
import dev.herovr.gear.Awards;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Two holes in space, one press each. The going through is in entity/Rift. */
final class RiftAbilities {
    private RiftAbilities() {}

    static final int GLOW = 0xFF9C3C;

    static final class Open extends Ability {
        Open() { super(HeroVR.id("rift"), Kind.TAP, 12); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            var hit = p.level().clip(new ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(56)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 at, facing;
            if (hit.getType() == HitResult.Type.MISS) { // in the air, a few steps ahead
                at = aim.pos().add(aim.dir().scale(6));
                facing = ShieldBlock.flat(aim.dir()).scale(-1);
            } else {
                facing = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
                at = hit.getLocation().add(facing.scale(0.06));
                if (facing.y == 0) at = fit(p, at, facing);
            }
            int color = Fx.color(p, side, GLOW);
            Rift r = Rift.open(p, at, facing, color);
            Net.beam(p, aim.pos(), at, 0xC0000000 | r.color(), 0.03f, 6);
            Fx.puff(p, Fx.dust(r.color(), 1.2f), at, 24, 0.5, 0);
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.7f);
            Fx.sound(p, at, SoundEvents.CHORUS_FLOWER_GROW, 1f, 0.7f);
            Awards.give(p, "rift");
        }

        /** Standing on the floor if that's near, rather than half in it, and under the ceiling. */
        private static Vec3 fit(ServerPlayer p, Vec3 at, Vec3 facing) {
            Vec3 c = at.add(facing.scale(0.25));
            var down = p.level().clip(new ClipContext(c, c.add(0, -Rift.RADIUS - 0.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (down.getType() != HitResult.Type.MISS) return new Vec3(at.x, down.getLocation().y + Rift.RADIUS, at.z);
            var up = p.level().clip(new ClipContext(c, c.add(0, Rift.RADIUS, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            return up.getType() == HitResult.Type.MISS ? at : new Vec3(at.x, up.getLocation().y - Rift.RADIUS, at.z);
        }
    }

    static final class Close extends Ability {
        Close() { super(HeroVR.id("close_rifts"), Kind.TAP, 10); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            boolean any = Rift.close(p.getUUID());
            Fx.sound(p, any ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.6f);
            if (!any) p.displayClientMessage(Component.translatable("message.herovr.no_rifts"), true);
        }
    }
}
