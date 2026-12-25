package dev.herovr.magic;

import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.Shock;
import dev.herovr.entity.FireBoltEntity;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Every spell. A new one is a line here plus its name and description in the language file; the tome shows it by itself. */
public final class Spells {
    private Spells() {}

    private static final List<Spell> ALL = new ArrayList<>();

    static {
        add("fire_bolt", Pattern.strokes(true, -1, 0, 0, 1.5, 1, 0), 20, Spells::fireBolt);
        add("lightning", Pattern.strokes(true, -1, 1, 1, 1, -1, -1, 1, -1).forgiving(0.21), 80, Spells::lightning);
        add("ward", Pattern.circle(), 300, Spells::ward);
        add("gust", Pattern.strokes(true, -1, 0, 1, 0), 30, Spells::gust);
        add("lift", Pattern.strokes(false, 0, -1, 0, 1), 80, Spells::lift);
        add("quake", Pattern.strokes(false, 0, 1, 0, -1), 80, Spells::quake);
        add("mend", Pattern.strokes(true, -1, 1.5, 0, 0, 1, 1.5), 240, Spells::mend);
        add("blink", Pattern.spiral(), 60, Spells::blink);
        add("slow", Pattern.infinity(), 240, Spells::slow);
    }

    private static void add(String name, Pattern pattern, int cooldown, Spell.Effect effect) { register(new Spell(HeroVR.id(name), pattern, cooldown, effect)); }

    /** Other mods can add theirs too (from their constructor). */
    public static synchronized void register(Spell s) { ALL.add(s); }

    public static List<Spell> all() { return Collections.unmodifiableList(ALL); }

    @Nullable
    public static Spell get(ResourceLocation id) { return ALL.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null); }

    /** The spell a drawing looks most like, or null if it isn't close to any. */
    @Nullable
    public static Spell recognize(double[][] drawing) {
        Spell best = null;
        double bad = 1;
        for (Spell s : ALL) {
            double b = s.pattern().badness(drawing);
            if (b < bad) { bad = b; best = s; }
        }
        return best;
    }

    /** From the network. */
    public static void cast(ServerPlayer p, ResourceLocation id, Side side, Vec3 pos, Vec3 dir) {
        Spell s = get(id);
        if (s == null || !p.isAlive() || p.isSpectator() || !Loadout.of(p).provides(Abilities.CAST, side)) return;
        ResourceLocation key = id.withPrefix("spell/");
        int wait = PowerServer.waitLeft(p, key);
        if (wait > 0) {
            p.displayClientMessage(Component.translatable("message.herovr.spell_wait", s.displayName(), (wait + 19) / 20), true);
            return;
        }
        Aim aim = PowerServer.checkedAim(p, pos, dir);
        if (!s.effect().cast(p, side, aim)) {
            p.displayClientMessage(Component.translatable("message.herovr.spell_fizzle", s.displayName()), true);
            sound(p, SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.5f);
            return;
        }
        PowerServer.ready(p, key, s.cooldown());
        dev.herovr.gear.Awards.give(p, "cast");
        dev.herovr.gear.Awards.give(p, "archmage", id.getPath());
        p.displayClientMessage(s.displayName(), true);
        // around a real hand; without one, far enough ahead not to fill the screen
        boolean hand = dev.herovr.vr.VR.isVR(p);
        Vec3 puff = hand ? aim.pos() : aim.pos().add(aim.dir().scale(2));
        p.serverLevel().sendParticles(dust(p, hand ? 0.5f : 0.8f), puff.x, puff.y, puff.z, 12, 0.15, 0.15, 0.15, 0);
        Net.buzz(p, side.ordinal(), 0.2f, 1f);
    }

    // ---------------------------------------------------------------- bits

    private static int color(ServerPlayer p) { return GearItem.glow(Loadout.of(p), GearSlot.TOME, 0xBE78FF); }
    private static DustParticleOptions dust(ServerPlayer p, float size) { return new DustParticleOptions(Vec3.fromRGB24(color(p)).toVector3f(), size); }
    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) { p.serverLevel().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, volume, pitch); }

    /** What the aim hits: a creature's middle or a block. Null if it's only sky. */
    @Nullable
    private static Vec3 target(ServerPlayer p, Aim aim, double range) {
        Vec3 from = aim.pos(), to = from.add(aim.dir().scale(range));
        HitResult h = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 end = h.getLocation();
        var e = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, from, end, new AABB(from, end).inflate(1.5),
            t -> t instanceof LivingEntity && t.isAlive() && t != p, 0.8f);
        return e != null ? e.getEntity().getBoundingBox().getCenter() : h.getType() == HitResult.Type.MISS ? null : end;
    }

    private static List<LivingEntity> living(ServerPlayer p, Vec3 at, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : Shock.near(p, at, radius)) if (e instanceof LivingEntity l) out.add(l);
        return out;
    }

    // ---------------------------------------------------------------- the spells

    private static boolean fireBolt(ServerPlayer p, Side side, Aim aim) {
        FireBoltEntity e = new FireBoltEntity(p, p.serverLevel());
        e.setPos(aim.pos());
        e.shoot(aim.dir().x, aim.dir().y, aim.dir().z, 1.9f, 0f);
        p.serverLevel().addFreshEntity(e);
        sound(p, SoundEvents.BLAZE_SHOOT, 0.7f, 1.2f);
        return true;
    }

    private static boolean lightning(ServerPlayer p, Side side, Aim aim) {
        Vec3 at = target(p, aim, 48);
        if (at == null) return false;
        var bolt = EntityType.LIGHTNING_BOLT.create(p.serverLevel());
        if (bolt == null) return false;
        bolt.moveTo(at);
        bolt.setVisualOnly(true); // no fires
        p.serverLevel().addFreshEntity(bolt);
        for (LivingEntity e : living(p, at, 2.5)) Shock.hurt(p, e, 10);
        return true;
    }

    private static final Map<UUID, Long> WARDS = new HashMap<>();

    private static boolean ward(ServerPlayer p, Side side, Aim aim) {
        WARDS.put(p.getUUID(), p.level().getGameTime() + 160);
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1, false, false));
        sound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
        return true;
    }

    private static boolean gust(ServerPlayer p, Side side, Aim aim) {
        Shock.cone(p, aim.pos(), aim.dir(), 10, 1, 2);
        sound(p, SoundEvents.BREEZE_SHOOT, 1f, 0.9f);
        return true;
    }

    private static boolean lift(ServerPlayer p, Side side, Aim aim) {
        Vec3 at = target(p, aim, 32);
        List<LivingEntity> all = at == null ? List.of() : living(p, at, 3.5);
        if (all.isEmpty()) return false;
        for (LivingEntity e : all) {
            e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 50, 2), p);
            p.serverLevel().sendParticles(dust(p, 1.2f), e.getX(), e.getY(), e.getZ(), 12, 0.4, 0.1, 0.4, 0);
        }
        sound(p, SoundEvents.SHULKER_SHOOT, 0.8f, 1.3f);
        return true;
    }

    private static boolean quake(ServerPlayer p, Side side, Aim aim) {
        Shock.ring(p, p.position(), 7, 6, 0.8);
        sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.7f);
        return true;
    }

    private static boolean mend(ServerPlayer p, Side side, Aim aim) {
        p.heal(6);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false));
        p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.4, p.getZ(), 6, 0.4, 0.4, 0.4, 0);
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        return true;
    }

    private static boolean blink(ServerPlayer p, Side side, Aim aim) { return blink(p, aim, 24); }

    /** Teleports that way, as far as there's room. */
    public static boolean blink(ServerPlayer p, Aim aim, double range) {
        Vec3 from = p.getEyePosition(), to = from.add(aim.dir().scale(range));
        HitResult h = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double d = h.getLocation().distanceTo(from);
        // back along the way until there's room to stand
        for (double at = d - 0.4; at > 1.5; at -= 0.4) {
            Vec3 feet = from.add(aim.dir().scale(at)).subtract(0, p.getBbHeight() * 0.5, 0);
            for (double up = 0; up <= 1.2; up += 0.3) {
                AABB box = p.getBoundingBox().move(feet.add(0, up, 0).subtract(p.position()));
                if (!p.level().noCollision(p, box)) continue;
                p.serverLevel().sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 40, 0.3, 0.6, 0.3, 0.4);
                PowerServer.cushion(p, 60);
                p.teleportTo(feet.x, feet.y + up, feet.z);
                p.serverLevel().sendParticles(dust(p, 1.4f), p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.6, 0.3, 0);
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.2f);
                return true;
            }
        }
        return false;
    }

    private static boolean slow(ServerPlayer p, Side side, Aim aim) {
        for (LivingEntity e : living(p, p.position(), 12)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 4), p);
        for (Entity e : Shock.near(p, p.position(), 12)) if (e instanceof Projectile) { e.setDeltaMovement(e.getDeltaMovement().scale(0.1)); e.hurtMarked = true; }
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            p.serverLevel().sendParticles(dust(p, 1.5f), p.getX() + Math.cos(a) * 6, p.getY() + 0.3, p.getZ() + Math.sin(a) * 6, 1, 0, 0.1, 0, 0);
        }
        sound(p, SoundEvents.BELL_RESONATE, 1f, 0.6f);
        return true;
    }

    /** Wards turn away anything flying at you. */
    public static void tick(ServerPlayer p) {
        Long until = WARDS.get(p.getUUID());
        if (until == null) return;
        if (p.level().getGameTime() > until) { WARDS.remove(p.getUUID()); return; }
        Vec3 c = p.getBoundingBox().getCenter();
        for (Entity e : p.level().getEntities(p, new AABB(c, c).inflate(3.5), e -> e instanceof Projectile pr && pr.getOwner() != p)) {
            Vec3 away = e.position().subtract(c).normalize(), v = e.getDeltaMovement();
            if (v.dot(away) >= 0) continue;
            e.setDeltaMovement(away.scale(Math.max(0.6, v.length())));
            e.hurtMarked = true;
            sound(p, SoundEvents.SHIELD_BLOCK, 0.6f, 1.8f);
        }
        if (p.tickCount % 2 == 0) for (int i = 0; i < 5; i++) {
            double a = p.tickCount * 0.25 + i * Math.PI * 0.4, y = Math.sin(p.tickCount * 0.1 + i) * 0.8;
            p.serverLevel().sendParticles(dust(p, 0.9f), c.x + Math.cos(a) * 1.4, c.y + y, c.z + Math.sin(a) * 1.4, 1, 0, 0, 0, 0);
        }
    }

    public static void forget(ServerPlayer p) { WARDS.remove(p.getUUID()); }
}
