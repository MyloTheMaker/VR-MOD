package dev.herovr.ability;

import dev.herovr.vr.Aim;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** What a straight shot from a hand hits first: an entity, or a block/nothing (entity null). */
record Ray(@Nullable Entity entity, Vec3 at) {
    static Ray cast(ServerPlayer p, Aim aim, double range, double width) {
        Vec3 from = aim.pos(), to = from.add(aim.dir().scale(range * dev.herovr.gear.Upgrades.range()));
        HitResult block = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        EntityHitResult e = ProjectileUtil.getEntityHitResult(p.level(), p, from, to, new AABB(from, to).inflate(width + 0.5),
            t -> t != p && !t.isSpectator() && t.isAlive() && !(t instanceof Player o && !p.canHarmPlayer(o)), (float) width);
        return e == null ? new Ray(null, to) : new Ray(e.getEntity(), e.getEntity().getBoundingBox().getCenter());
    }
}
