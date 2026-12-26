package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Construct gauntlet, size blaster, magnet gauntlet, vine bracer, sand gauntlet and psychic crown. */
final class GadgetAbilities {
    private GadgetAbilities() {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    private abstract static class Tap extends Ability { Tap(String id, int cooldown) { super(HeroVR.id(id), Kind.TAP, cooldown); } }

    private static Vec3 middle(LivingEntity e) { return e.getBoundingBox().getCenter(); }
    private static void effect(ServerPlayer p, LivingEntity e, Holder<MobEffect> what, int ticks, int level) { e.addEffect(new MobEffectInstance(what, dev.herovr.gear.Upgrades.last(ticks), level, false, false, true), p); }
    private static void ring(ServerPlayer p, Vec3 at, Vec3 facing, int color, double size) { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at, facing, color, (float) size)); }

    // ---------------------------------------------------------------- construct gauntlet

    /** Blocks of light, two wide, sixteen long, the way you look. They only fill air and go away by themselves. */
    static final class LightBridge extends Tap {
        LightBridge() { super("light_bridge", 60); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!p.mayBuild()) return;
            Vec3 d = ShieldBlock.flat(p.getLookAngle()), r = d.cross(UP), feet = p.position();
            double steep = Math.clamp(p.getLookAngle().y, -0.6, 0.6);
            PowerServer.cushion(p, 80);
            Later.repeat(p, 1, n -> {
                for (int w = 0; w < 2; w++) {
                    BlockPos at = BlockPos.containing(feet.x + d.x * (n - 1) + r.x * (w - 0.5), feet.y - 0.6 + steep * (n - 1), feet.z + d.z * (n - 1) + r.z * (w - 0.5));
                    if (p.level().getBlockState(at).isAir() && p.level().mayInteract(p, at)) p.level().setBlockAndUpdate(at, ModContent.HARD_LIGHT.get().defaultBlockState());
                    Fx.puff(p, ParticleTypes.END_ROD, at.getCenter(), 1, 0.3, 0.01);
                }
                if (n % 2 == 0) Fx.sound(p, feet.add(d.scale(n)), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 0.8f + n * 0.05f);
                return n < 17;
            });
        }
    }

    /** A hammer the size of a house, made of light. */
    static final class LightHammer extends Tap {
        LightHammer() { super("light_hammer", 110); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 26, 0.8).at(), r = ShieldBlock.flat(p.getLookAngle()).cross(UP), f = r.cross(UP);
            int color = Fx.color(p, side, 0x7FE9FF);
            Fx.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 0.8f);
            Later.repeat(p, 1, n -> {
                double y = n < 8 ? 7 : Math.max(1.1, 7 - (n - 8) * 2.1);
                Vec3 c = at.add(0, y, 0);
                if (n % 2 == 0 || y <= 1.1) { // a box, and its handle
                    double w = 1.7, h = 1.1, q = 1.1;
                    for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) {
                        Net.beam(p, c.add(r.scale(-w)).add(f.scale(q * i)).add(0, h * j, 0), c.add(r.scale(w)).add(f.scale(q * i)).add(0, h * j, 0), 0xD0000000 | color, 0.07f, 3);
                        Net.beam(p, c.add(r.scale(w * i)).add(f.scale(-q)).add(0, h * j, 0), c.add(r.scale(w * i)).add(f.scale(q)).add(0, h * j, 0), 0xD0000000 | color, 0.07f, 3);
                        Net.beam(p, c.add(r.scale(w * i)).add(f.scale(q * j)).add(0, -h, 0), c.add(r.scale(w * i)).add(f.scale(q * j)).add(0, h, 0), 0xD0000000 | color, 0.07f, 3);
                    }
                    Net.beam(p, c, c.add(f.scale(4.4)).add(0, 1.2, 0), 0xE0FFFFFF, 0.12f, 3);
                }
                if (y > 1.1) return true;
                Shock.ring(p, at, 4, 18, 0.6);
                ring(p, at.add(0, 0.2, 0), UP, color, 4.5);
                Fx.puff(p, ParticleTypes.END_ROD, at.add(0, 0.5, 0), 40, 1.2, 0.15);
                Fx.sound(p, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.3f, 0.9f);
                Fx.sound(p, at, SoundEvents.AMETHYST_BLOCK_BREAK, 1.3f, 0.6f);
                Net.buzz(p, 2, 0.3f, 1f);
                return false;
            });
        }
    }

    // ---------------------------------------------------------------- size blaster

    private static final ResourceLocation SIZED = HeroVR.id("sized");
    private static void set(LivingEntity e, Holder<Attribute> what, double by) {
        var a = e.getAttribute(what);
        if (a == null) return;
        a.removeModifier(SIZED);
        if (by != 0) a.addTransientModifier(new AttributeModifier(SIZED, by, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private static final Map<Integer, Integer> SIZES = new HashMap<>();
    private static int sizes;

    /** by: -0.7 = tiny, 1 = twice as big. Wears off after fifteen seconds, or when they're hit again. */
    private static void size(ServerPlayer p, LivingEntity e, double by) {
        int mine = ++sizes;
        SIZES.put(e.getId(), mine);
        Later.repeat(p, 1, n -> { // it takes a moment
            if (!e.isAlive() || SIZES.getOrDefault(e.getId(), 0) != mine) return false;
            if (n <= 8) { set(e, Attributes.SCALE, by * n / 8); return true; }
            if (n == 9) { set(e, Attributes.ATTACK_DAMAGE, by < 0 ? -0.75 : 0.5); set(e, Attributes.MOVEMENT_SPEED, by < 0 ? 0 : 0.1); }
            if (n < 300) return true;
            for (var a : List.of(Attributes.SCALE, Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED)) set(e, a, 0);
            SIZES.remove(e.getId());
            Fx.sound(p, e.position(), SoundEvents.PUFFER_FISH_BLOW_OUT, 1f, 1f);
            return false;
        });
        Fx.sound(p, e.position(), by < 0 ? SoundEvents.PUFFER_FISH_BLOW_OUT : SoundEvents.PUFFER_FISH_BLOW_UP, 1.2f, by < 0 ? 1.7f : 0.6f);
    }

    private static LivingEntity zap(ServerPlayer p, Side side, Aim aim, int color) {
        Ray hit = Ray.cast(p, aim, 30, 0.6);
        Vec3 from = Fx.nozzle(p, aim);
        Net.beam(p, from, hit.at(), 0xD0000000 | color, 0.06f, 7);
        for (int i = 1; i < 5; i++) ring(p, from.lerp(hit.at(), i / 5.0), aim.dir(), color, 0.35 + (i % 2) * 0.25);
        Fx.sound(p, SoundEvents.GUARDIAN_ATTACK, 0.7f, 1.8f);
        Net.buzz(p, side.ordinal(), 0.12f, 0.6f);
        return hit.entity() instanceof LivingEntity e && e.getMaxHealth() < 200 ? e : null;
    }

    static final class ShrinkRay extends Tap {
        ShrinkRay() { super("shrink_ray", 50); }
        @Override public void start(ServerPlayer p, Side side, Aim aim) {
            LivingEntity e = zap(p, side, aim, Fx.color(p, side, 0xFF4A5A));
            if (e == null || e instanceof Player o && !p.canHarmPlayer(o)) return;
            Shock.hurt(p, e, 2);
            size(p, e, -0.7);
        }
    }

    /** Your friends and pets hit harder; anything else just gets a bigger target (and a bigger fall). */
    static final class GrowRay extends Tap {
        GrowRay() { super("grow_ray", 90); }
        @Override public void start(ServerPlayer p, Side side, Aim aim) {
            LivingEntity e = zap(p, side, aim, 0x5A9CFF);
            if (e != null) { size(p, e, 1); e.heal(8); }
        }
    }

    // ---------------------------------------------------------------- magnet gauntlet

    private static boolean metal(ItemStack s) {
        String n = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return n.startsWith("iron") || n.startsWith("gold") || n.startsWith("netherite") || n.startsWith("chainmail") || n.contains("bucket") || n.equals("crossbow") || n.equals("trident") || n.equals("mace") || n.equals("shield") || n.equals("shears");
    }

    /** Everything lying around comes, and so does whatever metal your enemies hold. */
    static final class MetalPull extends Tap {
        MetalPull() { super("metal_pull", 70); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 me = p.position().add(0, 0.8, 0);
            int color = Fx.color(p, side, 0xFF5A5A);
            for (LivingEntity e : Fx.living(p, me, 14)) {
                if (!(e instanceof Mob m)) continue;
                boolean any = e.getType() == net.minecraft.world.entity.EntityType.IRON_GOLEM;
                for (EquipmentSlot s : EquipmentSlot.values()) if (metal(m.getItemBySlot(s))) {
                    any = true;
                    if (s.getType() != EquipmentSlot.Type.HAND) continue;
                    ItemEntity it = m.spawnAtLocation(m.getItemBySlot(s).copy(), 1);
                    m.setItemSlot(s, ItemStack.EMPTY);
                    if (it != null) it.setDeltaMovement(me.subtract(it.position()).scale(0.12).add(0, 0.25, 0));
                }
                if (!any) continue;
                Fx.zigzag(p, me, middle(e), color);
                Shock.hurt(p, e, 4);
                Shock.shove(e, me.subtract(e.position()).normalize().scale(1.1).add(0, 0.3, 0));
            }
            for (ItemEntity i : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16))) { i.setDeltaMovement(me.subtract(i.position()).scale(0.13).add(0, 0.18, 0)); i.hurtMarked = true; }
            for (int i = 0; i < 3; i++) ring(p, me, UP, color, 9 - i * 3);
            Fx.sound(p, SoundEvents.BEACON_DEACTIVATE, 1f, 1.7f);
            Fx.sound(p, SoundEvents.CHAIN_PLACE, 1f, 0.6f);
            Net.buzz(p, 2, 0.25f, 0.7f);
        }
    }

    /** A handful of scrap, thrown very hard. */
    static final class ScrapShot extends Tap {
        ScrapShot() { super("scrap_shot", 30); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Map<LivingEntity, Integer> hits = new HashMap<>();
            Vec3 from = Fx.nozzle(p, aim);
            for (int i = 0; i < 9; i++) {
                Ray r = Ray.cast(p, new Aim(aim.pos(), aim.dir().add(Fx.jitter(p.getRandom(), 0.075)).normalize()), 22, 0.15);
                Net.beam(p, from, r.at(), 0xD0A8B0B8, 0.02f, 3);
                Fx.puff(p, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), r.at(), 2, 0.05, 0.05);
                if (r.entity() instanceof LivingEntity e) hits.merge(e, 1, Integer::sum);
            }
            hits.forEach((e, n) -> { Shock.hurt(p, e, 2.2f * n); Shock.shove(e, aim.dir().scale(0.12 * n).add(0, 0.1, 0)); });
            Fx.sound(p, SoundEvents.CROSSBOW_SHOOT, 1f, 0.7f);
            Fx.sound(p, SoundEvents.CHAIN_BREAK, 1f, 0.8f);
            Net.buzz(p, side.ordinal(), 0.12f, 0.8f);
        }
    }

    // ---------------------------------------------------------------- vine bracer

    static final class VineSnare extends Tap {
        VineSnare() { super("vine_snare", 100); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 at = Ray.cast(p, aim, 24, 0.8).at();
            var all = Fx.living(p, at, 4.5);
            var leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.VINE.defaultBlockState());
            Fx.sound(p, at, SoundEvents.CAVE_VINES_PLACE, 1.5f, 0.6f);
            Fx.sound(p, at, SoundEvents.AZALEA_LEAVES_BREAK, 1.5f, 0.6f);
            for (int i = 0; i < 10; i++) { double a = i * 0.63, r = 1 + (i % 3) * 1.3; Net.show(p, new Net.Show(Net.Show.SPIKE, p.getId(), at.add(Math.cos(a) * r, -0.1, Math.sin(a) * r), new Vec3(-Math.cos(a) * 0.7, 1, -Math.sin(a) * 0.7), i % 2 == 0 ? 0x3E7A2A : 0x5A9A3A, 1.2f + (i % 4) * 0.25f)); }
            Later.repeat(p, 5, n -> {
                for (LivingEntity e : all) if (e.isAlive()) {
                    effect(p, e, MobEffects.MOVEMENT_SLOWDOWN, 12, 9);
                    if (e.getMaxHealth() < 100) { e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0); e.hurtMarked = true; }
                    Fx.puff(p, leaf, middle(e), 3, 0.35, 0);
                    if (n % 3 == 0) { Shock.hurt(p, e, 2); p.heal(0.7f); }
                }
                return n < 16;
            });
        }
    }

    /** A hedge of thorns across the way you look. Whoever touches it regrets it. */
    static final class ThornWall extends Tap {
        ThornWall() { super("thorn_wall", 130); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Vec3 d = ShieldBlock.flat(p.getLookAngle()), r = d.cross(UP), c = p.position().add(d.scale(3.4));
            List<Vec3> feet = new ArrayList<>();
            for (int i = -6; i <= 6; i++) {
                Vec3 at = c.add(r.scale(i * 0.6)).subtract(d.scale(Math.abs(i) * 0.12));
                var hit = p.level().clip(new ClipContext(at.add(0, 1.5, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                if (hit.getType() != HitResult.Type.MISS) feet.add(hit.getLocation());
            }
            Fx.sound(p, c, SoundEvents.SWEET_BERRY_BUSH_PLACE, 1.6f, 0.5f);
            Later.repeat(p, 5, n -> {
                if (n % 8 == 1) for (Vec3 f : feet) for (int k = 0; k < 2; k++) Net.show(p, new Net.Show(Net.Show.SPIKE, p.getId(), f.add(Fx.jitter(p.getRandom(), 0.08).multiply(1, 0, 1)), new Vec3(p.getRandom().nextGaussian() * 0.25, 1, p.getRandom().nextGaussian() * 0.25), k == 0 ? 0x2F5A22 : 0x6A4A2A, 2 + p.getRandom().nextFloat() * 0.7f));
                for (LivingEntity e : Fx.living(p, c, 5)) if (feet.stream().anyMatch(f -> Math.abs(e.getY() - f.y) < 2.4 && Math.hypot(e.getX() - f.x, e.getZ() - f.z) < 0.8 + e.getBbWidth() / 2)) {
                    Shock.hurt(p, e, 4);
                    Shock.shove(e, d.scale(d.dot(e.position().subtract(c)) >= 0 ? 0.7 : -0.7).add(0, 0.2, 0));
                    effect(p, e, MobEffects.POISON, 40, 0);
                }
                return n < 34;
            });
        }
    }

    // ---------------------------------------------------------------- sand gauntlet

    static final class SandBlast extends Ability {
        SandBlast() { super(HeroVR.id("sand_blast"), Kind.HOLD, 15); }
        @Override public boolean tracked() { return true; }

        @Override
        public void hold(ServerPlayer p, Side side, int ticks) {
            if (ticks > 100) return;
            Aim a = PowerServer.aim(p, side);
            Vec3 from = Fx.nozzle(p, a);
            var sand = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
            for (int i = 0; i < 7; i++) { double far = 0.5 + p.getRandom().nextDouble() * 8; Fx.puff(p, sand, from.add(a.dir().scale(far)).add(Fx.jitter(p.getRandom(), 0.07 * far)), 1, 0.08, 0); }
            if (ticks % 4 != 0) return;
            Fx.sound(p, SoundEvents.SAND_BREAK, 0.8f, 0.6f + p.getRandom().nextFloat() * 0.2f);
            Net.buzz(p, side.ordinal(), 0.06f, 0.4f);
            for (LivingEntity e : Fx.living(p, a.pos(), 9 * dev.herovr.gear.Upgrades.range())) {
                Vec3 to = middle(e).subtract(a.pos());
                if (to.length() > 1.6 && to.normalize().dot(a.dir()) < 0.86 || !p.hasLineOfSight(e)) continue;
                Shock.hurt(p, e, 2.5f);
                Shock.shove(e, a.dir().scale(0.4).add(0, 0.06, 0));
                effect(p, e, MobEffects.BLINDNESS, 50, 0);
            }
        }
    }

    /** It goes round you for six seconds, and takes everyone near along. */
    static final class Sandstorm extends Tap {
        Sandstorm() { super("sandstorm", 260); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            var sand = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
            Later.repeat(p, 1, n -> {
                Vec3 c = p.position();
                for (int i = 0; i < 12; i++) { double y = p.getRandom().nextDouble() * 4, r = 1.8 + y * 0.7 + p.getRandom().nextDouble() * 0.8, a = n * 0.45 + i * 0.52 + y; Fx.puff(p, sand, c.add(Math.cos(a) * r, y, Math.sin(a) * r), 1, 0.1, 0); }
                if (n % 5 == 0) {
                    Fx.sound(p, SoundEvents.SAND_FALL, 1f, 0.6f);
                    if (n % 20 == 0) Fx.sound(p, SoundEvents.ELYTRA_FLYING, 0.25f, 0.8f);
                    for (LivingEntity e : Fx.living(p, c.add(0, 1, 0), 5)) {
                        Vec3 o = ShieldBlock.flat(e.position().subtract(c));
                        if (n % 10 == 0) Shock.hurt(p, e, 3);
                        Shock.shove(e, new Vec3(-o.z, 0, o.x).scale(0.6).add(o.scale(0.12)).add(0, 0.16, 0));
                        effect(p, e, MobEffects.BLINDNESS, 40, 0);
                    }
                }
                return n < 120;
            });
        }
    }

    // ---------------------------------------------------------------- psychic crown

    static final class MindBlast extends Tap {
        MindBlast() { super("mind_blast", 60); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Aim a = SecondAbilities.eyes(p);
            int color = Fx.color(p, GearSlot.HEAD, 0xFF6AE0);
            Later.repeat(p, 1, n -> { ring(p, a.pos().add(a.dir().scale(n * 1.6)), a.dir(), color, 0.5 + n * 0.45); return n < 6; });
            for (LivingEntity e : Fx.living(p, a.pos(), 11)) {
                Vec3 to = middle(e).subtract(a.pos());
                if (to.length() > 1.6 && to.normalize().dot(a.dir()) < 0.62 || !p.hasLineOfSight(e)) continue;
                Shock.hurt(p, e, 7);
                Shock.shove(e, a.dir().scale(1.2).add(0, 0.35, 0));
                effect(p, e, MobEffects.CONFUSION, 100, 0);
                effect(p, e, MobEffects.WEAKNESS, 100, 1);
                if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
            }
            Fx.sound(p, SoundEvents.WARDEN_SONIC_CHARGE, 0.7f, 2f);
            Fx.sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 0.8f);
        }
    }

    /** It thinks it was its own idea. */
    static final class MindControl extends Tap {
        MindControl() { super("mind_control", 160); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            Aim a = SecondAbilities.eyes(p);
            Ray hit = Ray.cast(p, a, 24, 1);
            int color = Fx.color(p, GearSlot.HEAD, 0xFF6AE0);
            for (int i = 1; i < 7; i++) ring(p, a.pos().lerp(hit.at(), i / 7.0), a.dir(), color, 0.3);
            Fx.sound(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1f, 1.3f);
            if (!(hit.entity() instanceof Mob m) || m.getMaxHealth() >= 100 || Infected.of(m) != null) return;
            if (SymbioteAbilities.allies(p).size() >= 5) { p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.herovr.enough_allies"), true); return; }
            Infected.infect(m, p, -1, 20 * 45);
            Fx.puff(p, Fx.dust(color, 1.2f), m.getEyePosition().add(0, 0.4, 0), 14, 0.3, 0);
        }
    }
}
