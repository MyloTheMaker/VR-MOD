package dev.herovr.test;

import com.mojang.authlib.GameProfile;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.Recoil;
import dev.herovr.entity.ShieldEntity;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Server-side checks, run by the build (gradlew runGameTestServer). They do nothing in a normal game. */
@GameTestHolder(HeroVR.ID)
@PrefixGameTestTemplate(false)
public final class HeroTests {
    private HeroTests() {}

    private static final Vec3 AHEAD = new Vec3(0, 0, 1);

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "hero")); // swallows packets
        p.setGameMode(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2, 2.5));
        p.moveTo(at.x, at.y, at.z, 0, 0);
        h.setBlock(new BlockPos(4, 1, 2), Blocks.STONE);
        return p;
    }

    private static void wear(ServerPlayer p, GearSlot slot, ItemStack stack) { Loadout.set(p, Loadout.of(p).withGear(slot, stack)); }

    private static void press(ServerPlayer p, Side side, Ability a, boolean down) {
        PowerServer.use(p, a.id, side, down, p.getEyePosition(), AHEAD);
    }

    private static LivingEntity target(GameTestHelper h, ServerPlayer p, double ahead) {
        var e = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 10));
        e.setNoGravity(true);
        e.moveTo(p.getX(), p.getY(), p.getZ() + ahead);
        return e;
    }

    @GameTest(template = "empty")
    public static void gearGivesAndTakesAbilities(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.WEB_SHOOTER.toStack());
        Loadout l = Loadout.of(p);
        h.assertTrue(l.selected(Side.LEFT) == Abilities.WEB_SWING, "left wrist should pick swinging by itself");
        h.assertTrue(l.selected(Side.RIGHT) == null, "right wrist has nothing");
        h.assertTrue(PowerServer.line(p, Side.LEFT, true) && !PowerServer.line(p, Side.RIGHT, true), "only the left can fire a web");
        wear(p, GearSlot.BACK, ModContent.CLOAK.toStack());
        PowerServer.toggle(p, Abilities.LEVITATE);
        h.assertTrue(Loadout.of(p).isOn(Abilities.LEVITATE), "levitate on");
        wear(p, GearSlot.BACK, ItemStack.EMPTY);
        h.assertFalse(Loadout.of(p).isOn(Abilities.LEVITATE), "taking the cloak off should end levitation");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void loadoutSaves(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.REPULSOR.toStack());
        Loadout.set(p, Loadout.of(p).withSelected(Side.RIGHT, Abilities.REPULSOR_THRUST));
        var ops = RegistryOps.create(NbtOps.INSTANCE, h.getLevel().registryAccess());
        Loadout back = Loadout.CODEC.parse(ops, Loadout.CODEC.encodeStart(ops, Loadout.of(p)).getOrThrow()).getOrThrow();
        h.assertTrue(back.item(GearSlot.RIGHT_WRIST) == ModContent.REPULSOR.get() && back.selected(Side.RIGHT) == Abilities.REPULSOR_THRUST, "should load back the same");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void blastHurtsMoreWhenCharged(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.REPULSOR.toStack());
        LivingEntity z = target(h, p, 8);
        press(p, Side.RIGHT, Abilities.REPULSOR_BLAST, true);
        h.runAfterDelay(25, () -> {
            press(p, Side.RIGHT, Abilities.REPULSOR_BLAST, false);
            h.assertTrue(z.getMaxHealth() - z.getHealth() > 8, "a full charge should do over 8 damage, did " + (z.getMaxHealth() - z.getHealth()));
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void blastDownLaunchesUp(GameTestHelper h) {
        Vec3 down = new Vec3(0, -1, 0);
        h.assertTrue(Recoil.push(AHEAD, down, 1).y > 1.5, "blasting the floor should throw you up");
        h.assertTrue(Recoil.push(AHEAD, AHEAD.reverse(), 1).z > 1.5, "blasting behind you should throw you forward");
        h.assertTrue(Recoil.push(AHEAD, AHEAD, 1).length() < 0.3, "blasting an enemy ahead should barely move you");
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.REPULSOR.toStack());
        PowerServer.use(p, Abilities.REPULSOR_BLAST.id, Side.RIGHT, true, p.getEyePosition(), down);
        PowerServer.use(p, Abilities.REPULSOR_BLAST.id, Side.RIGHT, false, p.getEyePosition(), down);
        h.assertTrue(PowerServer.cushioned(p), "and you should land safely");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void webShotSticks(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.WEB_SHOOTER.toStack());
        LivingEntity z = target(h, p, 8);
        press(p, Side.LEFT, Abilities.WEB_SHOT, true);
        h.succeedWhen(() -> h.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "should be webbed"));
    }

    @GameTest(template = "empty")
    public static void yankPulls(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.WEB_SHOOTER.toStack());
        LivingEntity z = target(h, p, 9);
        press(p, Side.LEFT, Abilities.WEB_YANK, true);
        h.assertTrue(z.getDeltaMovement().z < -0.5, "should fly towards the player");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void shieldHitsAndComesBack(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BACK, ModContent.SHIELD.toStack());
        LivingEntity z = target(h, p, 8);
        press(p, Side.RIGHT, Abilities.SHIELD_THROW, true);
        press(p, Side.RIGHT, Abilities.SHIELD_THROW, false);
        h.assertTrue(Loadout.of(p).isOn(Abilities.SHIELD_THROW), "shield should be out");
        h.succeedWhen(() -> {
            h.assertTrue(z.getHealth() < z.getMaxHealth(), "should have hit");
            h.assertFalse(Loadout.of(p).isOn(Abilities.SHIELD_THROW), "should be back");
            h.assertTrue(h.getLevel().getEntitiesOfClass(ShieldEntity.class, p.getBoundingBox().inflate(40), s -> s.getOwner() == p).isEmpty(), "entity should be gone");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void beltChangesSizeAndBack(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BELT, ModContent.SIZE_BELT.toStack());
        PowerServer.toggle(p, Abilities.SHRINK);
        for (int i = 0; i < 40; i++) PowerServer.tick(p);
        h.assertTrue(Math.abs(p.getScale() - 0.3f) < 0.01f, "should be small, is " + p.getScale());
        PowerServer.toggle(p, Abilities.GROW);
        for (int i = 0; i < 40; i++) PowerServer.tick(p);
        h.assertTrue(Math.abs(p.getScale() - 2.5f) < 0.01f && !Loadout.of(p).isOn(Abilities.SHRINK), "should be big, is " + p.getScale());
        wear(p, GearSlot.BELT, ItemStack.EMPTY);
        for (int i = 0; i < 40; i++) PowerServer.tick(p);
        h.assertTrue(Math.abs(p.getScale() - 1f) < 0.01f, "should be normal again, is " + p.getScale());
        h.succeed();
    }
}
