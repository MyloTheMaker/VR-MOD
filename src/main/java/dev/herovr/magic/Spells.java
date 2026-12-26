package dev.herovr.magic;

import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.HeroMeter;
import dev.herovr.ability.Shock;
import dev.herovr.ability.SpellEffects;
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
import net.minecraft.world.entity.player.Player;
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
import java.util.function.Consumer;

/** Every spell. A new one is a line here plus its name, description and two name parts (for merging) in the language file; the tome shows it by itself. */
public final class Spells {
    private Spells() {}

    private static final List<Spell> ALL = new ArrayList<>();

    static {
        add("fire_bolt", Pattern.strokes(true, -1, 0, 0, 1.5, 1, 0), 20, Spells::fireBolt, Spell.Kind.BOLT);
        add("lightning", Pattern.strokes(true, -1, 1, 1, 1, -1, -1, 1, -1).forgiving(0.21), 80, Spells::lightning);
        add("ward", Pattern.circle(), 300, Spells::ward, Spell.Kind.SELF);
        add("gust", Pattern.strokes(true, -1, 0, 1, 0), 30, Spells::gust);
        add("lift", Pattern.strokes(false, 0, -1, 0, 1), 80, Spells::lift);
        add("quake", Pattern.strokes(false, 0, 1, 0, -1), 80, Spells::quake);
        add("mend", Pattern.strokes(true, -1, 1.5, 0, 0, 1, 1.5), 240, Spells::mend, Spell.Kind.SELF);
        add("blink", Pattern.spiral(), 60, Spells::blink, Spell.Kind.MOVE);
        add("slow", Pattern.infinity(), 240, Spells::slow);
        // what these do is in ability/SpellEffects
        add("ice_lance", Pattern.strokes(true, -1, 0, 1, 0, 0.3, 0.6, 1, 0, 0.3, -0.6), 40, SpellEffects::iceLance, Spell.Kind.BOLT);
        add("meteor", Pattern.strokes(true, 0, 1, 0, -1, -0.6, -0.3, 0, -1, 0.6, -0.3), 260, SpellEffects::meteor, Spell.Kind.BOLT);
        add("arcane_missiles", Pattern.star().forgiving(0.17), 120, SpellEffects::missiles, Spell.Kind.PLACE);
        add("chain_spark", Pattern.strokes(true, -1, -1, -1, 1, 1, -1, 1, 1).forgiving(0.17), 80, SpellEffects::chainSpark, Spell.Kind.PLACE);
        add("fangs", Pattern.strokes(true, -1, 1, -0.5, -1, 0, 0.6, 0.5, -1, 1, 1), 100, SpellEffects::fangs, Spell.Kind.PLACE);
        add("black_hole", Pattern.loop(-1, 1, 1, 1, -1, -1, 1, -1).forgiving(0.17), 360, SpellEffects::blackHole, Spell.Kind.PLACE);
        add("tornado", Pattern.strokes(true, 0.4, -1, 0.4, 1, -0.6, -0.2, 0.8, -0.2), 300, SpellEffects::tornado, Spell.Kind.PLACE);
        add("tide", Pattern.strokes(true, 1, 1, 1, -1, -1, -1), 140, SpellEffects::tide, Spell.Kind.PLACE);
        add("ice_wall", Pattern.strokes(true, -1, 1, 1, 1, 1, -1), 120, SpellEffects::iceWall, Spell.Kind.PLACE);
        add("sunburst", Pattern.strokes(true, -1, 1, 1, 1, 0, 1, 0, -1), 240, SpellEffects::sunburst, Spell.Kind.PLACE);
        add("drain", Pattern.strokes(true, 1, 1, -1, 0, 1, -1), 100, SpellEffects::drain, Spell.Kind.PLACE);
        add("transmute", Pattern.strokes(true, -0.5, -1, -0.5, 1, 0.5, 1, 0.5, 0, -0.5, 0), 200, SpellEffects::transmute, Spell.Kind.PLACE);
        add("growth", Pattern.strokes(true, -1, 1, -1, 0, 0, 0, 0, -1, 0, 1, 0, 0, 1, 0, 1, 1), 100, SpellEffects::growth, Spell.Kind.PLACE);
        add("swap", Pattern.strokes(true, 1, 1, -1, 1, -1, 0, 1, 0, 1, -1, -1, -1).forgiving(0.17), 80, SpellEffects::swap, Spell.Kind.MOVE);
        add("skybound", Pattern.strokes(true, 0, -1, 0, 1, -0.6, 0.3, 0, 1, 0.6, 0.3), 100, SpellEffects::skybound, Spell.Kind.MOVE);
        add("haste", Pattern.strokes(true, -1, 1, 1, 0, -1, -1), 400, SpellEffects::haste, Spell.Kind.SELF);
        add("stone_skin", Pattern.strokes(true, 1, 1, -1, 1, -1, -1), 400, SpellEffects::stoneSkin, Spell.Kind.SELF);
        add("gather", Pattern.strokes(true, -1, 1, -1, -1, 1, -1), 60, SpellEffects::gather, Spell.Kind.SELF);
        add("phoenix", Pattern.strokes(true, -1, -1, -0.5, 1, 0, -0.6, 0.5, 1, 1, -1), 3600, SpellEffects::phoenix, Spell.Kind.SELF);
        add("echo", Pattern.strokes(true, -1, 1, 1, 1, 0, 0, 1, -1, -1, -1), 200, Spells::echo, Spell.Kind.SELF);
    }

    private static void add(String name, Pattern pattern, int cooldown, Spell.Effect effect) { add(name, pattern, cooldown, effect, Spell.Kind.PLACE); }
    private static void add(String name, Pattern pattern, int cooldown, Spell.Effect effect, Spell.Kind kind) { register(new Spell(HeroVR.id(name), pattern, cooldown, effect, kind)); }

    /** Other mods can add theirs too (from their constructor). */
    public static synchronized void register(Spell s) { ALL.add(s); }

    public static List<Spell> all() { return Collections.unmodifiableList(ALL); }

    @Nullable
    public static Spell get(ResourceLocation id) { return ALL.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null); }

    /** One of these or one of the player's own sigils. */
    @Nullable
    public static Spell get(Player p, ResourceLocation id) {
        Spell s = get(id);
        if (s != null) return s;
        for (Spell own : Sigils.of(p).spells()) if (own != null && own.id().equals(id)) return own;
        return null;
    }

    /** The spell a drawing looks most like, the player's own sigils included, or null if it isn't close to any. */
    @Nullable
    public static Spell recognize(Player p, double[][] drawing) {
        Spell best = recognize(drawing);
        double bad = best == null ? 1 : best.pattern().badness(drawing);
        for (Spell s : Sigils.of(p).spells()) {
            if (s == null) continue;
            double b = s.pattern().badness(drawing);
            if (b < bad) { bad = b; best = s; }
        }
        return best;
    }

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
        dev.herovr.gear.Upgrades.run(dev.herovr.gear.Upgrades.boost(p, Abilities.CAST, side), () -> drawn(p, id, side, pos, dir));
    }

    private static void drawn(ServerPlayer p, ResourceLocation id, Side side, Vec3 pos, Vec3 dir) {
        Spell s = get(p, id);
        if (s == null || !p.isAlive() || p.isSpectator() || !Loadout.of(p).provides(Abilities.CAST, side)) return;
        // a sigil recharges by what's in it, so drawing the same thing twice doesn't help
        List<Spell> parts = s.parts().isEmpty() ? List.of(s) : s.parts();
        ResourceLocation key = parts.size() == 1 ? parts.get(0).id().withPrefix("spell/")
            : HeroVR.id("spell/" + String.join(".", parts.stream().map(x -> x.id().getPath()).sorted().toList()));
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
        PowerServer.ready(p, key, HeroMeter.surging(p) ? s.cooldown() / 2 : s.cooldown());
        if (parts.stream().noneMatch(x -> x.id().equals(ECHO)) && ECHOES.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime()) {
            ECHOES.remove(p.getUUID());
            SpellEffects.again(p, () -> { s.effect().cast(p, side, new Aim(p.getEyePosition().add(0, -0.2, 0), aim.dir())); rune(p, s, aim); });
        }
        rune(p, s, aim);
        dev.herovr.gear.Awards.give(p, "cast");
        for (Spell x : parts) dev.herovr.gear.Awards.give(p, "archmage", x.id().getPath());
        p.displayClientMessage(s.displayName(), true);
        // around a real hand; without one, far enough ahead not to fill the screen
        boolean hand = dev.herovr.vr.VR.isVR(p);
        Vec3 puff = hand ? aim.pos() : aim.pos().add(aim.dir().scale(2));
        p.serverLevel().sendParticles(dust(p, hand ? 0.5f : 0.8f), puff.x, puff.y, puff.z, 12, 0.15, 0.15, 0.15, 0);
        Net.buzz(p, side.ordinal(), 0.2f, 1f);
    }

    /** Its pattern lights up in the air. */
    private static void rune(ServerPlayer p, Spell s, Aim aim) {
        boolean hand = dev.herovr.vr.VR.isVR(p);
        Net.rune(p, new Net.Rune(aim.pos().add(aim.dir().scale(hand ? 0.4 : 2.4)), aim.dir(), color(p), hand ? 0.45f : 1.1f, Pattern.pack(s.pattern().shape)));
    }

    // ---------------------------------------------------------------- merging

    /** Set while a spell goes off where another one landed. */
    private static boolean landed;
    @Nullable private static Consumer<Vec3> landing;

    public static boolean landed() { return landed; }

    /** For spells that fly: what to do on landing, if they carry anything. Ask once, when cast. */
    @Nullable
    public static Consumer<Vec3> takeLanding() { Consumer<Vec3> l = landing; landing = null; return l; }

    /** The middle of a spell that happens around you, or around where it landed. */
    public static Vec3 spot(ServerPlayer p, Aim aim) { return landed ? aim.pos().add(aim.dir().scale(0.8)) : p.position(); }

    /**
     * Several spells at once. If one of them flies, those that happen somewhere happen where it lands; otherwise they
     * all happen where you aim. What moves you comes last.
     */
    static boolean merged(ServerPlayer p, Side side, Aim aim, List<Spell> parts) {
        boolean any = false, carried = false;
        List<Spell> places = parts.stream().filter(s -> s.kind() == Spell.Kind.PLACE).toList();
        for (Spell s : parts) if (s.kind() == Spell.Kind.SELF) any |= s.effect().cast(p, side, aim);
        for (Spell s : parts) if (s.kind() == Spell.Kind.BOLT) {
            if (!carried && !places.isEmpty()) landing = at -> {
                if (!p.isAlive() || p.hasDisconnected()) return;
                Aim there = new Aim(at.subtract(aim.dir().scale(0.8)), aim.dir());
                landed = true;
                try { for (Spell x : places) x.effect().cast(p, side, there); } finally { landed = false; }
            };
            boolean flew = s.effect().cast(p, side, aim);
            landing = null;
            carried |= flew;
            any |= flew;
        }
        if (!carried) for (Spell s : places) any |= s.effect().cast(p, side, aim);
        for (Spell s : parts) if (s.kind() == Spell.Kind.MOVE) any |= s.effect().cast(p, side, aim);
        return any;
    }

    private static final ResourceLocation ECHO = HeroVR.id("echo");
    private static final Map<UUID, Long> ECHOES = new HashMap<>();

    /** The next spell happens twice. */
    private static boolean echo(ServerPlayer p, Side side, Aim aim) {
        ECHOES.put(p.getUUID(), p.level().getGameTime() + 600);
        sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.3f);
        return true;
    }

    // ---------------------------------------------------------------- bits

    private static int color(ServerPlayer p) { return GearItem.glow(Loadout.of(p), GearSlot.TOME, 0xBE78FF); }
    private static DustParticleOptions dust(ServerPlayer p, float size) { return new DustParticleOptions(Vec3.fromRGB24(color(p)).toVector3f(), size); }
    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) { p.serverLevel().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, volume, pitch); }

    /** What the aim hits: a creature's middle or a block. Null if it's only sky. */
    @Nullable
    private static Vec3 target(ServerPlayer p, Aim aim, double range) {
        if (landed) return spot(p, aim);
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
        e.landed = takeLanding();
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
        Shock.ring(p, spot(p, aim), 7, 6, 0.8);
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
        Vec3 c = spot(p, aim);
        for (LivingEntity e : living(p, c, 12)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 4), p);
        for (Entity e : Shock.near(p, c, 12)) if (e instanceof Projectile) { e.setDeltaMovement(e.getDeltaMovement().scale(0.1)); e.hurtMarked = true; }
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            p.serverLevel().sendParticles(dust(p, 1.5f), c.x + Math.cos(a) * 6, c.y + 0.3, c.z + Math.sin(a) * 6, 1, 0, 0.1, 0, 0);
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

    public static void forget(ServerPlayer p) { WARDS.remove(p.getUUID()); ECHOES.remove(p.getUUID()); SpellEffects.forget(p); }
}
