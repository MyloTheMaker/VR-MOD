package dev.herovr.ability;

import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.entity.MjolnirEntity;
import dev.herovr.gear.Awards;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.norse.HammerWorld;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Mjölnir, after the old stories. It lies somewhere in the world until someone with the tag "worthy" (/tag Name add worthy)
 * lifts it or calls it. Then lightning strikes and puts armor on them; what they wore in its place is kept and comes back
 * when the hammer goes. Thrown, it doesn't miss, and comes back when called; it can hallow, and shrink to be tucked away.
 */
public final class Hammer {
    private Hammer() {}

    public static final String WORTHY = "worthy";
    static final int SPARK = 0xBFE4FF;

    public static boolean worthy(Player p) { return p.getTags().contains(WORTHY); }

    /** The hand it's in (thrown and tucked away count), or null. */
    public static Side side(Player p) {
        for (Side s : Side.values()) if (Loadout.of(p).own(GearSlot.wrist(s)).is(ModContent.MJOLNIR.get())) return s;
        return null;
    }

    private static boolean here(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        return side(p) != null && !l.isOn(Abilities.HAMMER_THROW) && !l.isOn(Abilities.HAMMER_TUCK);
    }

    /** The iron gloves: it flies faster. */
    public static boolean quick(ServerPlayer p) { return Loadout.of(p).wears(ModContent.JARNGREIPR.get()); }

    public static void heavy(ServerPlayer p) {
        p.displayClientMessage(Component.translatable("message.herovr.not_worthy"), true);
        Fx.sound(p, SoundEvents.ANVIL_HIT, 0.5f, 0.5f);
        Net.buzz(p, 2, 0.15f, 0.6f);
    }

    /** Lightning to look at. */
    public static void bolt(ServerLevel l, Vec3 at) {
        var b = EntityType.LIGHTNING_BOLT.create(l);
        if (b == null) return;
        b.moveTo(at);
        b.setVisualOnly(true);
        l.addFreshEntity(b);
    }

    // ---------------------------------------------------------------- taking it, losing it

    /** Into this hand, in a strike of lightning. The stack given is used up. */
    public static boolean lift(ServerPlayer p, ItemStack stack, Side side) {
        if (!worthy(p) || side(p) != null || stack.isEmpty()) return false;
        Loadout l = Loadout.of(p);
        ItemStack it = stack.copyWithCount(1);
        if (p.containerMenu instanceof dev.herovr.gear.GearMenu || p.containerMenu instanceof dev.herovr.suit.SuitMenu) p.closeContainer(); // it shows what was
        l = Loadout.of(p);
        List<ItemStack> kept = new ArrayList<>(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        kept.set(1 + side.ordinal(), l.own(GearSlot.wrist(side)).copy());
        p.setData(ModContent.KEPT, List.copyOf(kept));
        stack.shrink(1);
        Loadout.set(p, l.withGear(GearSlot.wrist(side), it).withPowers(true));
        if (p.getData(ModContent.AUTO_ARMOR)) { Loadout.set(p, Loadout.of(p).withOn(Abilities.THUNDER_CALL, true)); dress(p); }
        HammerWorld.of(p.server).taken(p.getUUID());
        strike(p);
        Awards.give(p, "worthy");
        return true;
    }

    /** The armor goes on (whatever suit was there is kept for later). */
    private static void dress(ServerPlayer p) {
        ItemStack suit = Loadout.of(p).own(GearSlot.SUIT);
        List<ItemStack> kept = new ArrayList<>(p.getData(ModContent.KEPT));
        while (kept.size() < 3) kept.add(ItemStack.EMPTY);
        if (!kept.getFirst().isEmpty() && !suit.isEmpty()) { if (!p.getInventory().add(suit.copy())) p.drop(suit.copy(), false); }
        else if (!suit.isEmpty()) kept.set(0, suit.copy());
        p.setData(ModContent.KEPT, List.copyOf(kept));
        Loadout.set(p, Loadout.of(p).withGear(GearSlot.SUIT, ModContent.THUNDER_ARMOR.toStack()));
    }

    /** And off: your own suit is back. */
    private static void undress(ServerPlayer p) {
        List<ItemStack> kept = new ArrayList<>(p.getData(ModContent.KEPT));
        ItemStack suit = kept.isEmpty() ? ItemStack.EMPTY : kept.getFirst().copy();
        if (!kept.isEmpty()) { kept.set(0, ItemStack.EMPTY); p.setData(ModContent.KEPT, List.copyOf(kept)); }
        Loadout.set(p, Loadout.of(p).withGear(GearSlot.SUIT, suit));
        Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 30, 0.4, 0.3);
        Fx.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.6f);
    }

    /** The bolt that brings the armor. */
    private static void strike(ServerPlayer p) {
        bolt(p.serverLevel(), p.position());
        Fx.puff(p, ParticleTypes.FLASH, p.position().add(0, 1, 0), 1, 0, 0);
        Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 60, 0.6, 0.6);
        Shock.ring(p, p.position(), 4, 6, 0.8);
        ring(p, 4);
        Net.buzz(p, 2, 0.6f, 1f);
        if (Loadout.of(p).own(GearSlot.SUIT).is(ModContent.THUNDER_ARMOR.get())) Mechs.up(p, Loadout.of(p).own(GearSlot.SUIT).copy());
    }

    private static void ring(ServerPlayer p, double size) { Net.show(p, new Net.Show(Net.Show.RING, p.getId(), p.position().add(0, 0.2, 0), new Vec3(0, 1, 0), SPARK, (float) size)); }

    /** The hammer is gone: the armor too, and what was there before is back. */
    private static void leave(ServerPlayer p) {
        if (p.containerMenu instanceof dev.herovr.gear.GearMenu || p.containerMenu instanceof dev.herovr.suit.SuitMenu) p.closeContainer(); // it shows what was
        List<ItemStack> kept = p.getData(ModContent.KEPT);
        p.setData(ModContent.KEPT, List.of());
        Loadout l = Loadout.of(p);
        if (l.own(GearSlot.SUIT).is(ModContent.THUNDER_ARMOR.get())) l = l.withGear(GearSlot.SUIT, kept.isEmpty() ? ItemStack.EMPTY : kept.getFirst().copy());
        for (Side s : Side.values()) {
            ItemStack back = kept.size() > 1 + s.ordinal() ? kept.get(1 + s.ordinal()).copy() : ItemStack.EMPTY;
            if (back.isEmpty()) continue;
            if (l.own(GearSlot.wrist(s)).isEmpty()) l = l.withGear(GearSlot.wrist(s), back);
            else if (!p.getInventory().add(back)) p.drop(back, false);
        }
        Loadout.set(p, l);
        Away.clear(p, ModContent.MJOLNIR_ENTITY.get(), MjolnirEntity::thrower);
        Away.forget(Abilities.HAMMER_THROW, p);
        UNTUCK.remove(p.getUUID());
        Fx.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.5f);
    }

    /** On the ground here, for whoever comes. */
    public static MjolnirEntity layDown(ServerLevel l, Vec3 at, ItemStack stack) {
        MjolnirEntity e = new MjolnirEntity(ModContent.MJOLNIR_ENTITY.get(), l);
        e.setItem(stack);
        e.setPos(at);
        l.addFreshEntity(e);
        return e;
    }

    private static final Set<UUID> UNTUCK = new HashSet<>();

    public static void tick(ServerPlayer p) {
        wild(p);
        Side side = side(p);
        ItemStack suit = Loadout.of(p).own(GearSlot.SUIT);
        boolean armor = suit.is(ModContent.THUNDER_ARMOR.get());
        if (side == null) { if (armor || !p.getData(ModContent.KEPT).isEmpty()) leave(p); return; }
        if (p.tickCount % 10 == 0 && !worthy(p)) { // not any more
            ItemStack it = Loadout.of(p).own(GearSlot.wrist(side)).copy();
            Loadout.set(p, Loadout.of(p).withGear(GearSlot.wrist(side), ItemStack.EMPTY));
            leave(p);
            layDown(p.serverLevel(), p.position().add(0, 0.8, 0), it);
            heavy(p);
            return;
        }
        boolean want = Loadout.of(p).isOn(Abilities.THUNDER_CALL);
        if (armor && !want) { undress(p); return; }
        if (!armor) {
            if (want) { // just called, or something else was put on over it
                dress(p);
                if (!Loadout.of(p).isOn(Abilities.HAMMER_TUCK)) strike(p);
            } else UNTUCK.remove(p.getUUID());
            return;
        }
        if (Loadout.of(p).isOn(Abilities.HAMMER_TUCK)) {
            if (Loadout.of(p).suited()) Loadout.set(p, Loadout.of(p).withOn(Abilities.SUIT_UP, false));
        } else if (UNTUCK.remove(p.getUUID()) && !Loadout.of(p).suited()) strike(p);
    }

    /** Every entity on the server: nobody drops it like any other item. */
    public static void item(Entity e) {
        if (!(e instanceof ItemEntity i) || !(e.level() instanceof ServerLevel l) || i.isRemoved()) return;
        if (i.getItem().is(ModContent.THUNDER_ARMOR.get())) i.discard();
        else if (i.getItem().is(ModContent.MJOLNIR.get())) {
            MjolnirEntity m = layDown(l, i.position().add(0, 0.2, 0), i.getItem().copyWithCount(1));
            m.setDeltaMovement(i.getDeltaMovement());
            i.discard();
        }
    }

    // ---------------------------------------------------------------- where it is

    /** A thunderstorm brings it, if nobody has it and it isn't lying around already. */
    private static void wild(ServerPlayer p) {
        if ((p.tickCount + p.getId()) % 200 != 0 || !HeroConfig.WILD_HAMMER.get()) return;
        ServerLevel l = p.serverLevel();
        if (l != l.getServer().overworld() || !l.isThundering() || p.getRandom().nextInt(8) != 0) return;
        HammerWorld w = HammerWorld.of(l.getServer());
        if (w.pos == null && w.holder == null) fall(p, 30 + p.getRandom().nextInt(30));
    }

    /** Out of the sky, about this far away. */
    public static boolean fall(ServerPlayer p, double far) {
        ServerLevel l = p.serverLevel();
        for (int tries = 0; tries < 24; tries++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * far), z = (int) Math.floor(p.getZ() + Math.sin(a) * far);
            if (!l.isPositionEntityTicking(new BlockPos(x, p.getBlockY(), z))) continue;
            Vec3 ground = new Vec3(x + 0.5, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5);
            MjolnirEntity e = layDown(l, ground.add(0, 40, 0), ModContent.MJOLNIR.toStack());
            e.setDeltaMovement(0, -1.5, 0);
            Later.repeat(p, 1, n -> {
                if (e.isRemoved() || n > 100) return false;
                Fx.far(p, ParticleTypes.ELECTRIC_SPARK, e.position(), 10, 0.3, 0.2);
                if (!e.onGround()) return true;
                bolt(l, e.position());
                l.playSound(null, e.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.WEATHER, 5f, 0.8f);
                return false;
            });
            for (ServerPlayer o : l.players()) o.sendSystemMessage(Component.translatable("message.herovr.hammer_fell").withStyle(ChatFormatting.AQUA));
            return true;
        }
        return false;
    }

    private static MjolnirEntity appear(ServerPlayer p, Vec3 at) {
        Side side = side(p);
        MjolnirEntity e = MjolnirEntity.thrown(p, side == null ? Side.RIGHT : side, null);
        if (side != null) e.setItem(Loadout.of(p).own(GearSlot.wrist(side)));
        e.setPos(at);
        p.serverLevel().addFreshEntity(e);
        return e;
    }

    /** Back in the hand of whoever threw it. */
    public static void back(ServerPlayer p) {
        Loadout l = Loadout.of(p);
        if (l.isOn(Abilities.HAMMER_THROW)) Loadout.set(p, l.withOn(Abilities.HAMMER_THROW, false));
    }

    /** Nothing on that wrist, of your own or from a suit? */
    public static boolean free(Player p, Side side) { return Loadout.of(p).gear(GearSlot.wrist(side)).isEmpty(); }

    /** Hand held out (only to that wrist), or the key (to whichever wrist is free). It never takes the place of something you wear. asked: they pressed a key for it, so tell them why nothing happens. */
    public static void summon(ServerPlayer p, Side side0, boolean asked) {
        if (!p.isAlive() || p.isSpectator() || !PowerServer.ready(p, HeroVR.id("hammer_call"), 12)) return;
        Loadout l = Loadout.of(p);
        if (side(p) != null) {
            if (l.isOn(Abilities.HAMMER_TUCK)) PowerServer.toggle(p, Abilities.HAMMER_TUCK);
            else if (l.isOn(Abilities.HAMMER_THROW)) recall(p);
            return;
        }
        if (!worthy(p)) { if (asked) heavy(p); return; }
        if (!free(p, side0)) { // something's on that wrist, and you're using it
            if (!asked) return;
            if (!free(p, side0.opposite())) { p.displayClientMessage(Component.translatable("message.herovr.hammer_no_wrist"), true); return; }
        }
        Side side = free(p, side0) ? side0 : side0.opposite();
        PowerServer.setWait(p, HeroVR.id("hammer_call"), 40);
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(ModContent.MJOLNIR.get())) { lift(p, inv.getItem(i), side); return; }
        HammerWorld w = HammerWorld.of(p.server);
        if (w.holder != null && !w.holder.equals(p.getUUID())) {
            ServerPlayer o = p.server.getPlayerList().getPlayer(w.holder);
            if (o == null || side(o) != null || o.getInventory().contains(s -> s.is(ModContent.MJOLNIR.get()))) {
                if (asked) p.displayClientMessage(Component.translatable("message.herovr.hammer_held"), true);
                return;
            }
        }
        Net.acted(p, side, Abilities.HAMMER_STRIKE, false);
        Fx.sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7f, 1.4f);
        Net.buzz(p, side.ordinal(), 0.4f, 0.5f);
        ServerLevel l0 = p.serverLevel();
        for (MjolnirEntity e : l0.getEntitiesOfClass(MjolnirEntity.class, new AABB(p.blockPosition()).inflate(100), e -> e.mode() == MjolnirEntity.REST)) { e.call(p, side); return; }
        // from far away, another world, or (if it has never been seen) the sky
        ItemStack it = w.stack.isEmpty() ? ModContent.MJOLNIR.toStack() : w.stack.copy();
        Vec3 way = w.pos != null && w.dim.equals(l0.dimension()) ? ShieldBlock.flat(w.pos.getCenter().subtract(p.position())) : ShieldBlock.flat(p.getLookAngle());
        w.serial++; // wherever it was, it isn't any more
        w.pos = null;
        w.setDirty();
        double off = 24;
        while (off > 0 && !l0.isPositionEntityTicking(BlockPos.containing(p.position().add(way.scale(off))))) off -= 4;
        layDown(l0, p.position().add(way.scale(off)).add(0, 26, 0), it).call(p, side);
    }

    static void recall(ServerPlayer p) {
        Side s = side(p);
        Away.recall(p, Abilities.HAMMER_THROW, ModContent.MJOLNIR_ENTITY.get(), MjolnirEntity::thrower, e -> e.call(p, s), at -> appear(p, at).call(p, s));
        PowerServer.setWait(p, Abilities.HAMMER_THROW.id.withSuffix("_away"), 12); // so letting go of the button doesn't throw it again
        Fx.sound(p, SoundEvents.TRIDENT_RETURN, 1f, 0.6f);
    }

    // ---------------------------------------------------------------- using it

    /** The belt makes it half as strong again, and giants are what it was made for. */
    private static float strength(ServerPlayer p, Entity e) {
        float f = Loadout.of(p).wears(ModContent.MEGINGJORD.get()) ? 1.5f : 1;
        return e.getBbHeight() > 2.3f || e instanceof LivingEntity l && l.getMaxHealth() >= 80 && !(e instanceof Player) ? f * 1.5f : f;
    }

    public static void struck(ServerPlayer p, Entity e, float damage) { Shock.hurt(p, e, damage * strength(p, e)); }

    /** Where it comes down after a throw. */
    public static void crash(ServerPlayer p, Vec3 at) {
        AxeAbilities.lightning(p, at, 2.8, 6);
        Fx.sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), 2f, 0.9f);
        Fx.sound(p, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.7f);
        Net.buzz(p, 2, 0.2f, 0.7f);
    }

    /** hard: 0 to 1. It only comes back when it's called. */
    static void toss(ServerPlayer p, Side side, Aim aim, float hard) {
        if (!here(p) || side(p) != side || !PowerServer.ready(p, Abilities.HAMMER_THROW.id.withSuffix("_away"), 0)) return;
        LivingEntity best = null;
        double most = 0.93;
        for (LivingEntity e : Fx.living(p, aim.pos().add(aim.dir().scale(20)), 24)) {
            double d = e.getBoundingBox().getCenter().subtract(aim.pos()).normalize().dot(aim.dir());
            if (d > most && p.hasLineOfSight(e)) { most = d; best = e; }
        }
        MjolnirEntity e = MjolnirEntity.thrown(p, side, best);
        e.setItem(Loadout.of(p).own(GearSlot.wrist(side)));
        e.setPos(aim.pos().add(0, -0.3, 0));
        Vec3 v = aim.dir().scale((1.5 + 0.8 * hard) * (quick(p) ? 1.5 : 1));
        e.setDeltaMovement(v);
        e.hasImpulse = true;
        p.serverLevel().addFreshEntity(e);
        Fx.sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.6f);
        Fx.sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5f, 1.4f);
        Net.buzz(p, side.ordinal(), 0.2f, 1f);
        Loadout.set(p, Loadout.of(p).withOn(Abilities.HAMMER_THROW, true));
    }

    static void swing(ServerPlayer p, Vec3 from, Vec3 dir, float hard, boolean real) {
        if (!here(p) || !PowerServer.ready(p, HeroVR.id("hammer_swing"), 9)) return;
        Vec3 look = p.getLookAngle(), c = real ? from.add(dir.scale(0.4)) : from.add(look.scale(1.6));
        Fx.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1f, 0.5f);
        boolean any = false;
        for (LivingEntity e : Fx.living(p, c, (real ? 1.4 : 2.4) * p.getScale())) {
            if (!real && e.getBoundingBox().getCenter().subtract(from).normalize().dot(look) < 0.4) continue;
            struck(p, e, 7 + 7 * hard);
            Shock.shove(e, (real ? dir : look).scale(1.2 * hard).add(0, 0.35, 0));
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, e.getBoundingBox().getCenter(), 18, 0.25, 0.4);
            any = true;
        }
        if (!any) return;
        Fx.sound(p, SoundEvents.MACE_SMASH_AIR, 1f, 0.8f);
        Net.buzz(p, side(p).ordinal(), 0.2f, 1f);
    }

    /** From real hands: 4 = swung it, 5 = called it back, 6 = holds a hand out, 7 = threw it. */
    static void gesture(ServerPlayer p, int kind, Side side, Aim aim, float hard) {
        float s = Float.isFinite(hard) ? Math.clamp(hard, 0f, 1f) : 0;
        switch (kind) {
            case 4 -> { if (Loadout.of(p).powers()) swing(p, aim.pos(), aim.dir(), s, true); }
            case 6 -> summon(p, side, false);
            case 7 -> { if (Loadout.of(p).powers() && PowerServer.ready(p, HeroVR.id("hammer_toss"), 6)) toss(p, side, aim, s); }
            default -> {}
        }
    }

    /** Click = swing, hold and let go = throw. In VR your arm does both (client/Motions sends a gesture instead). */
    static final class Throw extends Ability {
        Throw() { super(HeroVR.id("hammer_throw"), Kind.HOLD, 6); }

        @Override public void start(ServerPlayer p, Side side, Aim aim) { if (Loadout.of(p).isOn(this)) recall(p); }

        @Override
        public void release(ServerPlayer p, Side side, Aim aim, int ticks) {
            if (Loadout.of(p).isOn(this)) return;
            if (ticks < 6 && !VR.isVR(p)) swing(p, p.getEyePosition(), aim.dir(), 1, false);
            else toss(p, side, aim, Math.min(1, ticks / 20f));
        }

        /** Where it landed it stays. */
        @Override public void onTick(ServerPlayer p) { Away.keep(p, this, ModContent.MJOLNIR_ENTITY.get(), MjolnirEntity::thrower, at -> appear(p, at).rests()); }
    }

    static final class Strike extends Ability {
        Strike() { super(HeroVR.id("hammer_strike"), Kind.TAP, 90); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!here(p)) return;
            Vec3 at = Ray.cast(p, aim, 48, 1).at();
            for (LivingEntity e : Fx.living(p, at, 3.5)) struck(p, e, 12);
            AxeAbilities.lightning(p, at, 6, 5);
            Vec3 hand = aim.pos();
            Fx.zigzag(p, hand, at, SPARK);
            Fx.zigzag(p, hand.add(0, 20, 0), hand, SPARK);
            Net.show(p, new Net.Show(Net.Show.RING, p.getId(), at.add(0, 0.2, 0), new Vec3(0, 1, 0), SPARK, 6));
            Fx.sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), 2.5f, 0.7f);
            Net.buzz(p, 2, 0.4f, 1f);
        }
    }

    /** The other half of what it was for: blessings, weddings, and goats. */
    static final class Hallow extends Ability {
        Hallow() { super(HeroVR.id("hallow"), Kind.TAP, 300); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            if (!here(p)) return;
            ServerLevel l = p.serverLevel();
            Fx.sound(p, SoundEvents.BELL_RESONATE, 1.5f, 1.2f);
            Fx.sound(p, SoundEvents.TOTEM_USE, 0.4f, 1.6f);
            ring(p, 7);
            Fx.puff(p, ParticleTypes.END_ROD, p.position().add(0, 1, 0), 50, 2.5, 0.05);
            AABB near = p.getBoundingBox().inflate(7 * dev.herovr.gear.Upgrades.wide());
            var all = new java.util.LinkedHashSet<LivingEntity>(l.getEntitiesOfClass(LivingEntity.class, near));
            all.add(p);
            for (LivingEntity e : all) {
                if (e.isInvertedHealAndHarm()) { Shock.hurt(p, e, 10); e.igniteForTicks(80); continue; }
                if (!(e == p || e instanceof Player o && !p.canHarmPlayer(o) || e instanceof TamableAnimal t && t.isTame() || e instanceof Animal || e instanceof net.minecraft.world.entity.npc.AbstractVillager)) continue;
                e.heal(10);
                for (var fx : List.copyOf(e.getActiveEffects())) if (fx.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) e.removeEffect(fx.getEffect());
                if (e instanceof Player) { e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, dev.herovr.gear.Upgrades.last(600), 1), p); e.addEffect(new MobEffectInstance(MobEffects.LUCK, dev.herovr.gear.Upgrades.last(1200), 0), p); }
                if (e instanceof Animal a && a.getAge() == 0 && a.canFallInLove()) a.setInLove(p); // weddings, too
            }
            int goats = 0;
            for (ItemEntity i : l.getEntitiesOfClass(ItemEntity.class, near, i -> i.getItem().is(Items.BONE))) {
                while (goats < 2 && i.getItem().getCount() >= 4) { // the same two pulled the cart again next morning
                    i.getItem().shrink(4);
                    i.setItem(i.getItem().copy());
                    var g = EntityType.GOAT.spawn(l, i.blockPosition(), MobSpawnType.MOB_SUMMONED);
                    if (g == null) break;
                    goats++;
                    g.setPersistenceRequired();
                    bolt(l, g.position());
                    Fx.puff(p, ParticleTypes.POOF, g.position().add(0, 0.6, 0), 20, 0.4, 0.05);
                }
                if (i.getItem().isEmpty()) i.discard();
            }
            if (goats > 0) Awards.give(p, "goats");
            Net.buzz(p, 2, 0.4f, 0.6f);
        }
    }

    /** Small enough for under a shirt, and the armor off. */
    static final class Tuck extends Ability {
        Tuck() { super(HeroVR.id("hammer_tuck"), Kind.TOGGLE, 0); }
        @Override public boolean canToggle(ServerPlayer p, boolean on) { return !Loadout.of(p).isOn(Abilities.HAMMER_THROW); }

        @Override
        public void toggled(ServerPlayer p, boolean on) {
            Fx.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, on ? 1.6f : 0.8f);
            if (!on && side(p) != null) UNTUCK.add(p.getUUID());
        }
    }

    /** The armor on its own: on in a strike of lightning, or off again. */
    static final class Call extends Ability {
        Call() { super(HeroVR.id("thunder_call"), Kind.TOGGLE, 0); } // Hammer.tick does the rest
        @Override public boolean canToggle(ServerPlayer p, boolean on) { return !on || !Loadout.of(p).isOn(Abilities.HAMMER_TUCK); }
    }

    /** The belt: twice as strong for a while. */
    static final class Might extends Ability {
        Might() { super(HeroVR.id("gods_might"), Kind.TAP, 600); }

        @Override
        public void start(ServerPlayer p, Side side, Aim aim) {
            for (var e : List.of(new MobEffectInstance(MobEffects.DAMAGE_BOOST, dev.herovr.gear.Upgrades.last(240), 2), new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, dev.herovr.gear.Upgrades.last(240), 0), new MobEffectInstance(MobEffects.DIG_SPEED, dev.herovr.gear.Upgrades.last(240), 1))) p.addEffect(e);
            Fx.sound(p, SoundEvents.RAVAGER_ROAR, 0.8f, 0.8f);
            Fx.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.2f);
            ring(p, 3);
            Fx.puff(p, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 1, 0), 40, 0.5, 0.4);
            Net.buzz(p, 2, 0.4f, 1f);
        }
    }

    static void forget(ServerPlayer p) { UNTUCK.remove(p.getUUID()); }
}
