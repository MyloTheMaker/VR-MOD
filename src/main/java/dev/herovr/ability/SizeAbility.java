package dev.herovr.ability;

import dev.herovr.HeroVR;
import dev.herovr.gear.Loadout;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/** Shrink and grow. Only one size at a time, changing smoothly; reach, jump, step height and hitting power follow your size. */
final class SizeAbility extends Ability {
    private static final ResourceLocation MOD = HeroVR.id("size");
    final float size;

    SizeAbility(ResourceLocation id, float size) {
        super(id, Kind.TOGGLE, 0);
        this.size = size;
    }

    /** An upgraded belt goes further, either way. */
    private float size(ServerPlayer p) {
        float k = dev.herovr.gear.Upgrades.boost(p, this, dev.herovr.gear.Side.RIGHT).of(dev.herovr.gear.Tree.Stat.AREA);
        return size < 1 ? size / k : 1 + (size - 1) * k;
    }

    @Override
    public boolean canToggle(ServerPlayer p, boolean on) {
        return room(p, on ? size(p) : 1f);
    }

    /** Is there room for you at that size? Says so if not. */
    static boolean room(ServerPlayer p, float to) {
        if (to <= current(p) || p.noPhysics) return true;
        double w = 0.3 * to, h = 1.8 * to;
        AABB box = new AABB(p.getX() - w, p.getY() + 0.05, p.getZ() - w, p.getX() + w, p.getY() + h, p.getZ() + w).deflate(0.05);
        if (p.level().noCollision(p, box)) return true;
        p.displayClientMessage(Component.translatable("message.herovr.no_room"), true);
        return false;
    }

    @Override
    public void toggled(ServerPlayer p, boolean on) {
        if (on) {
            Ability other = this == Abilities.SHRINK ? Abilities.GROW : Abilities.SHRINK;
            Loadout l = Loadout.of(p);
            if (l.isOn(other)) Loadout.set(p, l.withOn(other, false));
        }
        float target = on ? size(p) : 1f;
        p.serverLevel().playSound(null, p.blockPosition(), target < current(p) ? SoundEvents.PUFFER_FISH_BLOW_OUT : SoundEvents.PUFFER_FISH_BLOW_UP,
            SoundSource.PLAYERS, 1f, target < current(p) ? 1.6f : 0.7f);
    }

    static float current(ServerPlayer p) {
        AttributeInstance a = p.getAttribute(Attributes.SCALE);
        AttributeModifier m = a == null ? null : a.getModifier(MOD);
        return m == null ? 1f : (float) (1 + m.amount());
    }

    /** Every tick for everyone: ease towards the size they should be. */
    static void tick(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        float target = l.isOn(Abilities.GIANT_RUSH) ? LeaperAbilities.GiantRush.SIZE : l.isOn(Abilities.SHRINK) ? ((SizeAbility) Abilities.SHRINK).size(p) : l.isOn(Abilities.GROW) ? ((SizeAbility) Abilities.GROW).size(p) : 1f;
        float now = current(p);
        if (now == target) return;
        float next = now + (target - now) * 0.3f;
        if (Math.abs(next - target) < 0.02f) next = target;
        apply(p, Attributes.SCALE, next);
        boolean small = next < 1;
        apply(p, Attributes.STEP_HEIGHT, small ? Math.max(next, 0.6f) : next);
        apply(p, Attributes.BLOCK_INTERACTION_RANGE, small ? 1 : next);
        apply(p, Attributes.ENTITY_INTERACTION_RANGE, small ? 1 : next);
        apply(p, Attributes.JUMP_STRENGTH, small ? 1 : 1 + (next - 1) * 0.35f);
        apply(p, Attributes.MOVEMENT_SPEED, small ? 0.75f + 0.25f * next : 1 + (next - 1) * 0.3f);
        apply(p, Attributes.ATTACK_DAMAGE, small ? 1 : 1 + (next - 1) * 0.8f);
        apply(p, Attributes.SAFE_FALL_DISTANCE, small ? 2f : next);
    }

    private static void apply(ServerPlayer p, Holder<Attribute> attr, float factor) {
        AttributeInstance a = p.getAttribute(attr);
        if (a == null) return;
        a.removeModifier(MOD);
        if (factor != 1f) a.addTransientModifier(new AttributeModifier(MOD, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
