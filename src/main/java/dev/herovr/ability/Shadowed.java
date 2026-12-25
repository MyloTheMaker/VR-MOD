package dev.herovr.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.herovr.gear.ModContent;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.UUID;

/**
 * Someone who has been turned into a shadow: a flat black shape on the ground that can't move, act or be hurt, until it
 * wears off. Kept on the creature itself, so it survives leaving and coming back, and every client can draw it.
 *
 * @param from  when it began, in game time
 * @param until when they're back (standing up again takes the last FALL ticks)
 * @param away  the way the shadow falls, in radians
 * @param by    whose doing it was
 */
public record Shadowed(long from, long until, float away, UUID by) {
    public static final int FALL = 14;

    public static final Codec<Shadowed> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.LONG.fieldOf("from").forGetter(Shadowed::from), Codec.LONG.fieldOf("until").forGetter(Shadowed::until),
        Codec.FLOAT.fieldOf("away").forGetter(Shadowed::away), UUIDUtil.CODEC.fieldOf("by").forGetter(Shadowed::by)).apply(i, Shadowed::new));
    public static final StreamCodec<ByteBuf, Shadowed> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, Shadowed::from, ByteBufCodecs.VAR_LONG, Shadowed::until, ByteBufCodecs.FLOAT, Shadowed::away, UUIDUtil.STREAM_CODEC, Shadowed::by, Shadowed::new);

    /** Null if they're themselves. */
    public static Shadowed of(Entity e) {
        Shadowed s = e.getExistingDataOrNull(ModContent.SHADOWED);
        return s == null || e.level().getGameTime() >= s.until ? null : s;
    }

    /** 0 = standing there as usual, 1 = flat on the ground. */
    public float amount(double now) { return (float) Math.min(1, Math.min(Mth.clamp((now - from) / FALL, 0, 1), Mth.clamp((until - now) / FALL, 0, 1))); }

    static void take(ServerPlayer p, LivingEntity e, int ticks) {
        long now = e.level().getGameTime();
        double x = e.getX() - p.getX(), z = e.getZ() - p.getZ();
        e.setData(ModContent.SHADOWED, new Shadowed(now, now + ticks, (float) Math.atan2(x, z), p.getUUID()));
        e.setDeltaMovement(0, 0, 0);
        e.stopRiding();
    }

    /** Begins to stand up now. */
    static void release(LivingEntity e) {
        Shadowed s = of(e);
        long now = e.level().getGameTime();
        if (s != null && s.until > now + FALL) e.setData(ModContent.SHADOWED, new Shadowed(Math.min(s.from, now - FALL), now + FALL, s.away, s.by));
    }

    /** Shadows don't do anything. Players keep ticking (their game would come apart), but can't get anywhere. */
    public static void tick(EntityTickEvent.Pre e) {
        Entity it = e.getEntity();
        if (!(it instanceof LivingEntity l) || !it.hasData(ModContent.SHADOWED)) return;
        if (of(it) == null) {
            if (!it.level().isClientSide) it.removeData(ModContent.SHADOWED);
            return;
        }
        if (!(it instanceof Player)) { e.setCanceled(true); return; }
        if (!it.level().isClientSide && it.tickCount % 5 == 0) {
            l.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 9, false, false));
            l.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
        }
        it.setDeltaMovement(0, Math.min(0, it.getDeltaMovement().y), 0);
    }

    /** Nor can they be hurt. */
    public static boolean spared(LivingIncomingDamageEvent e) {
        return of(e.getEntity()) != null && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
