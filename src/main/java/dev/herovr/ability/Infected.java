package dev.herovr.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.herovr.HeroVR;
import dev.herovr.gear.ModContent;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

/**
 * A creature with a symbiote on it (or under somebody's mind control). Wild ones are stronger and leap at you; one that
 * belongs to somebody fights for them. The rest of it is in {@link Symbiotes}, how it looks in client/InfectedLooks.
 *
 * @param owner whose side it's on; nobody's = wild
 * @param color of the slime, or -1: none to be seen
 * @param until game time it wears off, 0 = never
 */
public record Infected(Optional<UUID> owner, int color, long until) {
    public static final Codec<Infected> CODEC = RecordCodecBuilder.create(i -> i.group(
        UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(Infected::owner), Codec.INT.fieldOf("color").forGetter(Infected::color), Codec.LONG.fieldOf("until").forGetter(Infected::until)).apply(i, Infected::new));
    public static final StreamCodec<ByteBuf, Infected> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Infected::owner, ByteBufCodecs.INT, Infected::color, ByteBufCodecs.VAR_LONG, Infected::until, Infected::new);

    private static final ResourceLocation BOOST = HeroVR.id("infected");

    /** Null if it isn't. */
    public static Infected of(Entity e) { return e instanceof Mob ? e.getExistingDataOrNull(ModContent.INFECTED) : null; }
    public static boolean allied(Entity a, Entity b) { return serves(a, b) || serves(b, a); }
    private static boolean serves(Entity e, Entity to) { Infected i = of(e); return i != null && i.owner.isPresent() && (i.owner.get().equals(to.getUUID()) || of(to) != null && of(to).owner.equals(i.owner)); }

    private static void set(LivingEntity e, Holder<Attribute> what, double by, AttributeModifier.Operation op) {
        var a = e.getAttribute(what);
        if (a == null) return;
        a.removeModifier(BOOST);
        if (by != 0) a.addPermanentModifier(new AttributeModifier(BOOST, by, op));
    }

    /** ticks 0 = for good. */
    public static void infect(Mob e, ServerPlayer owner, int color, int ticks) {
        e.setData(ModContent.INFECTED, new Infected(Optional.ofNullable(owner).map(Entity::getUUID), color, ticks == 0 ? 0 : e.level().getGameTime() + ticks));
        if (color >= 0) {
            set(e, Attributes.MAX_HEALTH, 14, AttributeModifier.Operation.ADD_VALUE);
            set(e, Attributes.ATTACK_DAMAGE, 3, AttributeModifier.Operation.ADD_VALUE);
            set(e, Attributes.MOVEMENT_SPEED, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            e.heal(14);
        }
        e.setTarget(null);
        if (owner == null) e.setPersistenceRequired();
        var l = (ServerLevel) e.level();
        l.playSound(null, e.blockPosition(), color < 0 ? SoundEvents.ILLUSIONER_MIRROR_MOVE : SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1f, 0.6f);
        if (color >= 0) l.sendParticles(new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), 1.6f), e.getX(), e.getY(0.5), e.getZ(), 24, e.getBbWidth() * 0.5, e.getBbHeight() * 0.3, e.getBbWidth() * 0.5, 0);
    }

    static void cure(Mob e) {
        e.removeData(ModContent.INFECTED);
        set(e, Attributes.MAX_HEALTH, 0, AttributeModifier.Operation.ADD_VALUE);
        set(e, Attributes.ATTACK_DAMAGE, 0, AttributeModifier.Operation.ADD_VALUE);
        set(e, Attributes.MOVEMENT_SPEED, 0, AttributeModifier.Operation.ADD_VALUE);
        if (e.getHealth() > e.getMaxHealth()) e.setHealth(e.getMaxHealth());
        e.setTarget(null);
    }

    /** On the server, before a creature's own tick. */
    public static void tick(Entity it) {
        if (it.level().isClientSide || !(it instanceof Mob e) || !e.isAlive()) return;
        Infected i = of(e);
        if (i == null) return;
        ServerLevel l = (ServerLevel) e.level();
        if (i.until != 0 && l.getGameTime() >= i.until) {
            if (e.getTags().contains(Symbiotes.SPAWNLING)) { l.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, e.getX(), e.getY(0.5), e.getZ(), 8, 0.2, 0.1, 0.2, 0.01); e.discard(); } else cure(e);
            return;
        }
        if (e.tickCount % 12 == 0 && i.color >= 0) l.sendParticles(new DustParticleOptions(Vec3.fromRGB24(i.color).toVector3f(), 1f), e.getX(), e.getY(0.6), e.getZ(), 2, e.getBbWidth() * 0.4, e.getBbHeight() * 0.25, e.getBbWidth() * 0.4, 0);
        LivingEntity t = e.getTarget();
        if (i.owner.isPresent()) t = fight(e, i, l);
        // slime legs: it leaps
        if (i.color >= 0 && t != null && e.onGround() && e.tickCount % 30 == 0 && e.distanceToSqr(t) > 12 && e.distanceToSqr(t) < 140 && e.getRandom().nextInt(3) > 0) {
            Vec3 d = t.position().subtract(e.position());
            e.setDeltaMovement(d.x * 0.13, 0.5 + Math.clamp(d.y * 0.08, 0, 0.3), d.z * 0.13);
            e.hurtMarked = true;
            l.playSound(null, e.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.HOSTILE, 0.8f, 0.7f);
        }
    }

    /** For its owner, with its bare hands if it has no other way (cows and the like). */
    private static LivingEntity fight(Mob e, Infected i, ServerLevel l) {
        ServerPlayer o = l.getServer().getPlayerList().getPlayer(i.owner.get());
        LivingEntity t = e.getTarget();
        if (e.tickCount % 10 == 0 || t != null && !t.isAlive()) {
            LivingEntity mark = o == null ? null : o.getLastHurtMob() != null && o.tickCount - o.getLastHurtMobTimestamp() < 100 ? o.getLastHurtMob() : o.getLastHurtByMob();
            if (mark == null || !mark.isAlive() || mark == o || mark.level() != l || allied(e, mark) || mark.distanceToSqr(e) > 30 * 30)
                mark = l.getEntitiesOfClass(Mob.class, e.getBoundingBox().inflate(14), m -> m != e && m instanceof Enemy && m.isAlive() && !allied(e, m)).stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(e))).orElse(null);
            if (mark != t) e.setTarget(t = mark);
            if (t != null) e.getNavigation().moveTo(t, 1.25);
            else if (o != null && o.level() == l && e.distanceToSqr(o) > 36) e.getNavigation().moveTo(o, 1.2);
        }
        if (t != null && t.isAlive() && e.tickCount % 20 == 0 && e.distanceTo(t) < 1.6 + (e.getBbWidth() + t.getBbWidth()) / 2) {
            t.invulnerableTime = 0;
            t.hurt(e.damageSources().mobAttack(e), i.color >= 0 ? 6 : 4);
            e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        return t;
    }
}
