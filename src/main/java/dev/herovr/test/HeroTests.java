package dev.herovr.test;

import com.mojang.authlib.GameProfile;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.Recoil;
import dev.herovr.ability.ShieldBlock;
import dev.herovr.ability.StrengthAbilities;
import dev.herovr.bench.BenchMenu;
import dev.herovr.bench.BenchRecipe;
import dev.herovr.entity.ShieldEntity;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.magic.Spell;
import dev.herovr.magic.Spells;
import dev.herovr.suit.SuitData;
import dev.herovr.suit.SuitItem;
import dev.herovr.suit.SuitMenu;
import dev.herovr.suit.SuitSkins;
import dev.herovr.suit.Suits;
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
        wear(p, GearSlot.LEFT_WRIST, ModContent.REPULSOR.toStack());
        h.assertTrue(Loadout.of(p).selected(Side.LEFT) == Abilities.REPULSOR_BLAST, "a new gadget should be picked");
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
        wear(p, GearSlot.RIGHT_WRIST, ModContent.SHIELD.toStack());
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

    @GameTest(template = "empty")
    public static void shieldLeavesTheBackSlot(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setData(ModContent.LOADOUT, Loadout.EMPTY.withGear(GearSlot.BACK, ModContent.SHIELD.toStack())); // a 0.1 save
        Loadout.fixSlots(p);
        h.assertTrue(Loadout.of(p).gear(GearSlot.BACK).isEmpty() && p.getInventory().contains(ModContent.SHIELD.toStack()), "should be back in the inventory");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void armShieldBlocksFromTheFront(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.SHIELD.toStack());
        var ahead = p.damageSources().mobAttack(target(h, p, 3));
        h.assertFalse(ShieldBlock.blocks(p, ahead), "not without raising it");
        press(p, Side.LEFT, Abilities.SHIELD_THROW, true);
        h.assertTrue(ShieldBlock.blocks(p, ahead), "should block from the front");
        h.assertFalse(ShieldBlock.blocks(p, p.damageSources().mobAttack(target(h, p, -2))), "but not from behind");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void benchMakesAndPaints(GameTestHelper h) {
        ServerPlayer p = player(h);
        var all = BenchRecipe.all(h.getLevel());
        long gear = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> i instanceof GearItem).count();
        h.assertTrue(all.size() >= gear, "every gadget should be makeable, only found " + all.size() + " recipes for " + gear);
        BenchMenu m = new BenchMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.NULL);
        h.assertFalse(m.clickMenuButton(p, 0), "can't make things from nothing");
        for (var s : all.get(0).value().cost()) p.getInventory().add(s.getItems()[0].copyWithCount(s.count()));
        h.assertTrue(m.clickMenuButton(p, 0), "should make it");
        h.assertTrue(p.getInventory().contains(all.get(0).value().result()), "and hand it over");
        h.assertFalse(m.clickMenuButton(p, 0), "and take the materials");
        ItemStack web = ModContent.WEB_SHOOTER.toStack();
        m.getSlot(0).set(web);
        h.assertTrue(m.clickMenuButton(p, BenchMenu.PAINT + 200 + 12), "should paint the webbing");
        h.assertTrue(GearItem.colors(web).glow() == GearColors.palette(12) && GearItem.colors(web).main() == ModContent.WEB_SHOOTER.get().look.main(), "only that part changes");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everySpellHasItsOwnPattern(GameTestHelper h) {
        for (Spell s : Spells.all()) h.assertTrue(Spells.recognize(s.pattern().shape) == s, s.id() + " isn't recognized from its own page");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void spellsNeedTheTomeAndTime(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setHealth(4);
        var mend = HeroVR.id("mend");
        Spells.cast(p, mend, Side.RIGHT, p.getEyePosition(), AHEAD);
        h.assertTrue(p.getHealth() == 4, "no tome, no magic");
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        Spells.cast(p, mend, Side.RIGHT, p.getEyePosition(), AHEAD);
        h.assertTrue(p.getHealth() == 10, "should heal 3 hearts");
        Spells.cast(p, mend, Side.RIGHT, p.getEyePosition(), AHEAD);
        h.assertTrue(p.getHealth() == 10, "not again right away");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void fireBoltHits(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        LivingEntity z = target(h, p, 8);
        Spells.cast(p, HeroVR.id("fire_bolt"), Side.LEFT, p.getEyePosition(), AHEAD);
        h.succeedWhen(() -> h.assertTrue(z.getHealth() < z.getMaxHealth() - 4, "should burn"));
    }

    @GameTest(template = "empty")
    public static void bracersPunch(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 1.6);
        Vec3 fist = p.getEyePosition().add(0, -0.3, 0.5);
        StrengthAbilities.gesture(p, 0, Side.RIGHT, fist, AHEAD, 1);
        h.assertTrue(z.getHealth() == z.getMaxHealth(), "not without bracers");
        wear(p, GearSlot.RIGHT_WRIST, ModContent.BRACERS.toStack());
        StrengthAbilities.gesture(p, 0, Side.RIGHT, fist, AHEAD, 1);
        h.assertTrue(z.getHealth() < z.getMaxHealth() - 6 && z.getDeltaMovement().z > 1, "should hurt and send it flying");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void gravityGloveCarriesAndThrows(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.GRAVITY_GLOVE.toStack());
        LivingEntity z = target(h, p, 6);
        press(p, Side.RIGHT, Abilities.TELEKINESIS, true);
        Vec3 up = new Vec3(0, 0.6, 0.8);
        for (int i = 0; i < 6; i++) {
            PowerServer.track(p, Side.RIGHT, p.getEyePosition(), new Vec3(0, 0.1 * i, 1).normalize());
            PowerServer.tick(p);
        }
        h.assertTrue(z.getDeltaMovement().y > 0.2, "should follow the hand up");
        PowerServer.use(p, Abilities.TELEKINESIS.id, Side.RIGHT, false, p.getEyePosition(), up);
        h.assertTrue(z.getDeltaMovement().length() > 0.3, "and be thrown");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void suitMergesGear(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.WEB_SHOOTER.toStack());
        wear(p, GearSlot.BACK, ModContent.CLOAK.toStack());
        SuitMenu m = new SuitMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.NULL);
        ItemStack suit = ModContent.SUIT.toStack();
        m.getSlot(0).set(suit);
        h.assertTrue(m.mergeWorn(p) && Loadout.of(p).isBare(), "worn gear should move into the suit");
        ItemStack out = m.getSlot(0).remove(1);
        for (int i = 1; i <= SuitMenu.PIECES; i++) h.assertTrue(m.getSlot(i).getItem().isEmpty(), "the pieces go along with the suit, not twice");
        h.assertTrue(SuitItem.data(out).stack(GearSlot.LEFT_WRIST).is(ModContent.WEB_SHOOTER.get()), "and are in it");

        wear(p, GearSlot.SUIT, out);
        Loadout l = Loadout.of(p);
        h.assertTrue(l.suited() && l.selected(Side.LEFT) == Abilities.WEB_SWING && l.wears(ModContent.CLOAK.get()), "suited up, its gear counts as worn");
        h.assertTrue(PowerServer.line(p, Side.LEFT, true), "and works");
        PowerServer.toggle(p, Abilities.LEVITATE);
        PowerServer.toggle(p, Abilities.SUIT_UP);
        l = Loadout.of(p);
        h.assertTrue(!l.suited() && l.selected(Side.LEFT) == null && !l.isOn(Abilities.LEVITATE), "suited down, its powers are gone");
        h.assertTrue(l.own(GearSlot.SUIT).is(ModContent.SUIT.get()) && SuitItem.data(l.own(GearSlot.SUIT)).stack(GearSlot.BACK).is(ModContent.CLOAK.get()), "but nothing is lost");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void suitPiecesComeBackOut(GameTestHelper h) {
        ServerPlayer p = player(h);
        SuitMenu m = new SuitMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.NULL);
        int head = 1 + SuitData.SLOTS.indexOf(GearSlot.HEAD);
        h.assertFalse(m.getSlot(head).mayPlace(ModContent.MASK.toStack()), "nothing to merge into without a suit");
        m.getSlot(0).set(ModContent.SUIT.toStack());
        h.assertTrue(m.getSlot(head).mayPlace(ModContent.MASK.toStack()) && !m.getSlot(head).mayPlace(ModContent.CLOAK.toStack()), "only head gear goes on the head");
        m.getSlot(head).set(ModContent.MASK.toStack());
        h.assertFalse(SuitItem.data(m.suit()).stack(GearSlot.HEAD).isEmpty(), "merged");
        h.assertTrue(m.getSlot(head).remove(1).is(ModContent.MASK.get()) && SuitItem.data(m.suit()).stack(GearSlot.HEAD).isEmpty(), "and taken out again, not copied");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void heroNameOnlyWhileSuited(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack suit = ModContent.SUIT.toStack();
        suit.set(ModContent.SUIT_DATA.get(), SuitData.EMPTY.withName("Captain Test").withSkin("herovr:dusk"));
        wear(p, GearSlot.SUIT, suit);
        h.assertTrue(p.getDisplayName().getString().equals("Captain Test"), "should show the hero name, shows " + p.getDisplayName().getString());
        PowerServer.toggle(p, Abilities.SUIT_UP);
        h.assertTrue(p.getDisplayName().getString().equals("hero"), "and the real one after, shows " + p.getDisplayName().getString());
        h.assertTrue("Bold Name".equals(Suits.cleanName(p, "  \u00a7Bold Name ")), "no color codes in names");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void skinsAreCheckedAndKept(GameTestHelper h) throws java.io.IOException {
        var server = h.getLevel().getServer();
        byte[] real;
        try (var in = HeroTests.class.getResourceAsStream("/assets/herovr/textures/suit/dusk.png")) { real = in.readAllBytes(); }
        String skin = SuitSkins.store(server, real, false);
        h.assertTrue(skin != null && SuitSkins.valid(server, skin), "a 64x64 PNG is fine");
        h.assertTrue(java.util.Arrays.equals(real, SuitSkins.load(server, skin.substring(5, 45))), "and comes back the same");
        h.assertTrue(SuitSkins.store(server, new byte[2000], false) == null, "not a picture");
        byte[] wide = real.clone();
        wide[18] = 16;
        h.assertTrue(SuitSkins.store(server, wide, false) == null, "wrong size");
        for (String bad : new String[]{"file:../../secret", "herovr:nope", "player:a b", "file:" + "0".repeat(40) + ":wide"}) h.assertFalse(SuitSkins.valid(server, bad), bad);
        for (String s : SuitSkins.BUILT_IN) h.assertTrue(HeroTests.class.getResource("/assets/herovr/textures/suit/" + s + ".png") != null, s + " has no picture");
        h.succeed();
    }
}
