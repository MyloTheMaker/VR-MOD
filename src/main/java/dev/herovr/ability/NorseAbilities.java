package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.entity.PowerShot;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.gear.Upgrades;
import dev.herovr.net.Net;
import dev.herovr.norse.RainbowBlock;
import dev.herovr.vr.Aim;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** From the old stories, besides the hammer: the horn that watches over the rainbow bridge, two ravens, and a ring that drips more rings. */
public final class NorseAbilities {
    private NorseAbilities() {}

    /** Red to violet. */
    public static final int[] RAINBOW = {0xFF5A4A, 0xFF9A3C, 0xFFE24A, 0x5AE06A, 0x4AD0F0, 0x5A7CFF, 0xB86AFF};
    private static final Vec3 UP = new Vec3(0, 1, 0);

    // ---------------------------------------------------------------- the bridge

    /** Ticks until it takes you, and how long the light stays. */
    private static final int WAIT = 16, LIGHT = 34;

    private static void light(ServerPlayer near, Vec3 at) {
        Net.show(near, new Net.Show(Net.Show.BIFROST, near.getId(), at, UP, 0xFFFFFF, LIGHT));
        for (int i = 0; i < RAINBOW.length; i++) Fx.puff(near, Fx.dust(RAINBOW[i], 1.6f), at.add(Math.cos(i * 0.9) * 1.2, 0.3, Math.sin(i * 0.9) * 1.2), 6, 0.3, 0);
        Fx.sound(near, at, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.6f);
        Fx.sound(near, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 2f, 0.6f);
    }

    private record Goal(ServerLevel level, Vec3 at) {}

    /** Room to stand at or just above this place, or null. */
    private static Vec3 room(ServerPlayer p, ServerLevel l, Vec3 at) {
        double w = p.getBbWidth() / 2 + 0.02, h = p.getBbHeight();
        for (double up = 0; up <= 3; up += 0.25) for (Vec3 o : new Vec3[]{Vec3.ZERO, new Vec3(0.5, 0, 0), new Vec3(-0.5, 0, 0), new Vec3(0, 0, 0.5), new Vec3(0, 0, -0.5)}) {
            Vec3 q = at.add(o.x, up + 0.01, o.z);
            if (l.noCollision(p, new AABB(q.x - w, q.y, q.z - w, q.x + w, q.y + h, q.z + w))) return q;
        }
        return null;
    }

    private static void say(ServerPlayer p, String what) { p.displayClientMessage(Component.translatable("message.herovr." + what).withStyle(ChatFormatting.AQUA), true); }

    /** Where your bed is, or where everybody starts. */
    private static Goal home(ServerPlayer p) {
        ServerLevel l = p.getRespawnPosition() == null ? null : p.server.getLevel(p.getRespawnDimension());
        BlockPos at = l == null ? null : p.getRespawnPosition();
        if (at == null) { l = p.server.overworld(); at = l.getSharedSpawnPos(); at = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at); }
        Vec3 q = room(p, l, at.getBottomCenter());
        return q == null ? null : new Goal(l, q);
    }

    /** Along your aim; at the sky: home, and from home back to where you came from. */
    private static Goal goal(ServerPlayer p, Aim aim) {
        if (aim.dir().y > 0.8) {
            Goal home = home(p);
            List<GlobalPos> from = p.getData(ModContent.BIFROST_FROM);
            if (home != null && home.level == p.level() && home.at.distanceTo(p.position()) < 24) {
                ServerLevel l = from.isEmpty() ? null : p.server.getLevel(from.getFirst().dimension());
                Vec3 q = l == null ? null : room(p, l, from.getFirst().pos().getBottomCenter());
                if (q == null) { say(p, "bifrost_nowhere"); return null; }
                p.setData(ModContent.BIFROST_FROM, List.of());
                return new Goal(l, q);
            }
            if (home == null) { say(p, "bifrost_no_room"); return null; }
            p.setData(ModContent.BIFROST_FROM, List.of(GlobalPos.of(p.level().dimension(), p.blockPosition())));
            return home;
        }
        // as far as there's a world to see
        double range = Math.min(110 * Upgrades.range(), Math.max(32, p.server.getPlayerList().getViewDistance() * 16 - 8));
        var hit = p.level().clip(new ClipContext(aim.pos(), aim.pos().add(aim.dir().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
        if (hit.getType() == HitResult.Type.MISS) { say(p, "bifrost_nothing"); return null; }
        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal()), at = hit.getLocation().add(n.scale(n.y == 0 ? 0.5 : n.y < 0 ? p.getBbHeight() + 0.1 : 0));
        Vec3 q = room(p, p.serverLevel(), at);
        if (q == null || !p.level().getWorldBorder().isWithinBounds(q)) { say(p, "bifrost_no_room"); return null; }
        return new Goal(p.serverLevel(), q);
    }

    static final class Bifrost extends Ability {
        Bifrost() { super(HeroVR.id("bifrost"), Kind.TAP, 120); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Goal to = goal(p, aim);
            if (to == null) { PowerServer.setWait(p, id.withSuffix("/" + side.ordinal()), 10); return; }
            Vec3 from = p.position();
            ServerLevel l0 = p.serverLevel();
            light(p, from);
            Net.buzz(p, 2, 0.8f, 0.5f);
            PowerServer.cushion(p, 80);
            Later.repeat(p, 1, n -> {
                if (!p.isAlive()) return false;
                if (n < WAIT) {
                    if (n % 4 == 0) Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.6f + n * 0.08f);
                    return true;
                }
                // whoever crouches beside you comes along, and so do your animals
                List<Entity> along = new ArrayList<>();
                for (Entity e : l0.getEntities(p, p.getBoundingBox().inflate(3), e -> e instanceof LivingEntity && e.isAlive() && !e.isPassenger()))
                    if (e instanceof Player o ? o.isShiftKeyDown() && !o.isSpectator() : e instanceof OwnableEntity own && p.getUUID().equals(own.getOwnerUUID())) along.add(e);
                Shock.ring(p, p.position(), 3, 3, 0.6);
                p.stopRiding();
                p.teleportTo(to.level, to.at.x, to.at.y, to.at.z, p.getYRot(), p.getXRot());
                SetPowers.jumped(p);
                PowerServer.cushion(p, 80);
                for (Entity e : along) {
                    e.teleportTo(to.level, to.at.x, to.at.y, to.at.z, Set.of(), e.getYRot(), e.getXRot());
                    e.resetFallDistance();
                    if (e instanceof ServerPlayer o) PowerServer.cushion(o, 80);
                }
                arrive(p, to.at);
                return false;
            });
        }

        private static void arrive(ServerPlayer p, Vec3 at) {
            light(p, at);
            Shock.ring(p, at, 4, 6, 0.8);
            for (int i = 0; i < RAINBOW.length; i++) Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at.add(0, 0.12 + i * 0.05, 0), UP, RAINBOW[i], 2 + i * 0.7f));
            Fx.sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), 0.8f, 1.6f);
            Net.buzz(p, 2, 0.4f, 1f);
            Awards.give(p, "bifrost");
        }
    }

    /** A road of it under your feet, wherever you look. The red in it burns, which keeps monsters off. */
    static final class RainbowRoad extends Ability {
        RainbowRoad() { super(HeroVR.id("rainbow_road"), Kind.TOGGLE, 0); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            buff(p, on);
            Fx.sound(p, on ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_BLOCK_BREAK, 1f, 1.2f);
        }

        private void buff(ServerPlayer p, boolean on) {
            boolean there = on && p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.4, p.getZ())).is(ModContent.RAINBOW.get());
            Fx.modify(p, Attributes.STEP_HEIGHT, id, on ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
            Fx.modify(p, Attributes.MOVEMENT_SPEED, id, there ? 0.6 * Upgrades.speed(p, this) : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }

        @Override
        public void onTick(ServerPlayer p) {
            buff(p, true);
            if (p.isShiftKeyDown() || p.getAbilities().flying || p.isPassenger() || !p.mayBuild()) return; // crouch to get off
            PowerServer.cushion(p, 30);
            Vec3 look = p.getLookAngle(), d = ShieldBlock.flat(look);
            double steep = Math.abs(look.y) < 0.25 ? 0 : Math.clamp(look.y * 0.9, -0.7, 0.7);
            boolean alongX = Math.abs(d.x) > Math.abs(d.z);
            double floor = Math.floor(p.getY() - 0.55);
            int fresh = 0;
            for (int i = -1; i <= 5; i++) {
                int y = (int) (floor + (i <= 1 ? 0 : Math.round(steep * (i - 1))));
                BlockPos mid = BlockPos.containing(p.getX() + d.x * i, y, p.getZ() + d.z * i);
                for (int w = -1; w <= 1; w++) {
                    BlockPos at = alongX ? mid.offset(0, 0, w) : mid.offset(w, 0, 0);
                    if (!p.level().getBlockState(at).isAir() || !p.level().mayInteract(p, at) || p.level().isOutsideBuildHeight(at)) continue;
                    p.level().setBlock(at, ModContent.RAINBOW.get().defaultBlockState().setValue(RainbowBlock.ALONG_X, alongX).setValue(RainbowBlock.PART, w + 1), 2);
                    fresh++;
                }
            }
            if (fresh > 0 && p.tickCount % 5 == 0) Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 0.8f + p.getRandom().nextFloat() * 0.8f);
        }
    }

    /** They hear it in all the worlds. In VR you put your hand to your mouth. */
    static final class HornCall extends Ability {
        HornCall() { super(HeroVR.id("horn_call"), Kind.TAP, 400); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            var horns = SoundEvents.GOAT_HORN_SOUND_VARIANTS;
            Fx.sound(p, horns.get(0).value(), 3f, 0.8f);
            Later.repeat(p, 6, n -> { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), p.position().add(0, 1.2, 0), UP, RAINBOW[2], 7 + n * 5)); return n < 2; });
            for (LivingEntity e : Fx.living(p, p.position(), 24)) {
                if (!BackAbilities.foe(p, e)) continue;
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, Upgrades.last(300), 0), p);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Upgrades.last(200), 0), p);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Upgrades.last(60), 2), p);
                Shock.shove(e, ShieldBlock.flat(e.position().subtract(p.position())).scale(0.6).add(0, 0.2, 0));
            }
            var friends = new java.util.LinkedHashSet<>(p.serverLevel().players());
            friends.add(p);
            for (ServerPlayer o : friends) {
                if (o != p && (o.distanceTo(p) > 24 * Upgrades.wide() || p.canHarmPlayer(o) && o.getTeam() == null)) continue;
                o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, Upgrades.last(300), 0, false, false, true), p);
                o.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, Upgrades.last(300), 0, false, false, true), p);
                o.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, Upgrades.last(600), 1, false, false, true), p);
            }
            Net.buzz(p, 2, 1f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- Huginn and Muninn

    /** Thought flies out and looks: everything around there glows for you and stays seen. The birds are drawn by client/NorseLooks. */
    static final class RavenScout extends Ability {
        RavenScout() { super(HeroVR.id("raven_scout"), Kind.TAP, 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 56, 1).at().subtract(aim.dir().scale(1.5));
            Net.show(p, new Net.Show(Net.Show.RAVEN, p.getId(), at, new Vec3(0, -1, 0), 0, 70));
            Fx.sound(p, SoundEvents.PARROT_FLY, 1f, 0.7f);
            Later.repeat(p, 1, n -> {
                if (n < 12) return true;
                if (n == 12) {
                    Fx.sound(p, at, SoundEvents.PARROT_IMITATE_PHANTOM, 1.5f, 0.6f);
                    int seen = 0;
                    for (LivingEntity e : Fx.living(p, at, 16)) { e.addEffect(new MobEffectInstance(MobEffects.GLOWING, Upgrades.last(240), 0, false, false), p); if (BackAbilities.foe(p, e)) seen++; }
                    p.displayClientMessage(Component.translatable("message.herovr.raven_saw", seen).withStyle(ChatFormatting.AQUA), true);
                    Net.buzz(p, 2, 0.1f, 0.4f);
                }
                return false;
            });
        }
    }

    /** Both of them go for someone's eyes. */
    static final class RavenHarry extends Ability {
        RavenHarry() { super(HeroVR.id("raven_harry"), Kind.TAP, 140); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            LivingEntity best = null;
            double most = 0.9;
            for (LivingEntity e : Fx.living(p, aim.pos(), 32 * Upgrades.range())) {
                double d = e.getBoundingBox().getCenter().subtract(aim.pos()).normalize().dot(aim.dir());
                if (d > most && p.hasLineOfSight(e)) { most = d; best = e; }
            }
            if (best == null) { PowerServer.setWait(p, id.withSuffix("/" + side.ordinal()), 10); Fx.sound(p, SoundEvents.PARROT_AMBIENT, 1f, 0.6f); return; }
            LivingEntity e = best;
            Net.show(p, new Net.Show(Net.Show.RAVEN, p.getId(), e.getBoundingBox().getCenter(), new Vec3(1, e.getId(), 0), 0, 100));
            Fx.sound(p, SoundEvents.PARROT_IMITATE_VEX, 1f, 0.6f);
            Later.repeat(p, 10, n -> {
                if (!e.isAlive() || n > 8) return false;
                if (n == 0) return true;
                Shock.hurt(p, e, 2);
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0), p);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1), p);
                if (e instanceof net.minecraft.world.entity.Mob m && n % 2 == 0 && m.getMaxHealth() < 100) m.setTarget(null); // can't see you for feathers
                Fx.puff(p, ParticleTypes.CRIT, e.getEyePosition(), 5, 0.2, 0.1);
                if (n % 3 == 0) Fx.sound(p, e.position(), SoundEvents.PARROT_HURT, 0.7f, 0.6f);
                return true;
            });
        }
    }

    // ---------------------------------------------------------------- Draupnir

    static final class NineRings extends Ability {
        NineRings() { super(HeroVR.id("nine_rings"), Kind.TAP, 40); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 r = aim.dir().cross(Math.abs(aim.dir().y) > 0.98 ? new Vec3(1, 0, 0) : UP).normalize(), u = r.cross(aim.dir());
            for (int i = 0; i < 9; i++) { // eight new ones, round the first
                double a = i * Math.PI / 4, k = i == 8 ? 0 : 0.075;
                PowerShot.fire(p, PowerShot.Kind.BLADE, ModContent.GOLD_RING.toStack(), aim.pos().add(aim.dir().scale(0.5)).add(r.scale(Math.cos(a) * k * 3)).add(u.scale(Math.sin(a) * k * 3)), aim.dir().add(r.scale(Math.cos(a) * k)).add(u.scale(Math.sin(a) * k)).normalize(), 1.7f);
            }
            Fx.sound(p, SoundEvents.TRIDENT_THROW.value(), 0.8f, 1.5f);
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f);
            Net.buzz(p, side.ordinal(), 0.15f, 0.8f);
        }
    }

    /** One of them grows, drops round somebody and closes. */
    static final class RingBind extends Ability {
        RingBind() { super(HeroVR.id("ring_bind"), Kind.TAP, 120); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!(Ray.cast(p, aim, 28, 0.9).entity() instanceof LivingEntity e)) { PowerServer.setWait(p, id.withSuffix("/" + side.ordinal()), 10); return; }
            int color = Fx.color(p, side, 0xFFD166), lasts = Upgrades.last(70);
            Fx.sound(p, e.position(), SoundEvents.ANVIL_PLACE, 0.5f, 1.8f);
            Shock.hurt(p, e, 3);
            Later.repeat(p, 1, n -> {
                if (!e.isAlive() || n > lasts) return false;
                Vec3 v = e.getDeltaMovement();
                if (e.getMaxHealth() < 200) { e.setDeltaMovement(0, Math.min(0, v.y), 0); e.hurtMarked = true; }
                if (n % 10 == 0) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 6, false, false), p);
                if (n % 2 == 0) for (int k = 0; k < 2; k++) {
                    double y = e.getY() + e.getBbHeight() * (k == 0 ? 0.35 : 0.7) + (n < 6 ? (6 - n) * 0.3 : 0), w = e.getBbWidth() * 0.75 + (n < 6 ? (6 - n) * 0.12 : 0);
                    Vec3 last = null;
                    for (int i = 0; i <= 10; i++) { double a = i * Math.PI / 5; Vec3 q = new Vec3(e.getX() + Math.cos(a) * w, y, e.getZ() + Math.sin(a) * w); if (last != null) Net.beam(p, last, q, 0xF0000000 | color, 0.045f, 3); last = q; }
                }
                return true;
            });
        }
    }

    /** Every ninth night the ring drips eight more of its weight. */
    static void tick(ServerPlayer p) {
        if (p.tickCount % 20 != 0 || !Loadout.of(p).wears(ModContent.DRAUPNIR.get())) return;
        long t = p.server.overworld().getDayTime();
        if (t / 24000 % 9 != 8 || t % 24000 < 18000 || t % 24000 >= 18020) return;
        drip(p);
    }

    public static void drip(ServerPlayer p) {
        ItemStack gold = new ItemStack(Items.GOLD_INGOT, 8);
        if (!p.getInventory().add(gold)) p.drop(gold, false);
        p.sendSystemMessage(Component.translatable("message.herovr.draupnir").withStyle(ChatFormatting.GOLD));
        Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.8f);
    }
}
