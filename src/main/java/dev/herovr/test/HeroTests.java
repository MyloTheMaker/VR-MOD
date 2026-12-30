package dev.herovr.test;

import com.mojang.authlib.GameProfile;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.ability.ChronoAbilities;
import dev.herovr.ability.DuskAbilities;
import dev.herovr.ability.HeroMeter;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.Recoil;
import dev.herovr.ability.SetPowers;
import dev.herovr.ability.ShieldBlock;
import dev.herovr.ability.Shadowed;
import dev.herovr.ability.StrengthAbilities;
import dev.herovr.ability.UmbralAbilities;
import dev.herovr.bench.BenchMenu;
import dev.herovr.bench.BenchRecipe;
import dev.herovr.entity.PowerShot;
import dev.herovr.entity.Rift;
import dev.herovr.entity.ShieldEntity;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSet;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.client.wii.FakePad;
import dev.herovr.client.wii.Held;
import dev.herovr.gear.Side;
import dev.herovr.magic.Sigil;
import dev.herovr.magic.Sigils;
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
        var e = h.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 10)); // zombies burn in daylight, now and then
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
        long gear = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> i instanceof GearItem && i != ModContent.MJOLNIR.get() && i != ModContent.THUNDER_ARMOR.get()).count(); // those two are found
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

    /** Lets a player's powers run for a while (fake players don't tick by themselves). */
    private static void run(ServerPlayer p, int ticks) {
        for (int i = 0; i < ticks; i++) { SetPowers.tick(p); PowerServer.tick(p); }
    }

    private static float lost(LivingEntity e) { return e.getMaxHealth() - e.getHealth(); }

    @GameTest(template = "empty")
    public static void everySetIsComplete(GameTestHelper h) {
        for (GearSet set : GearSet.values()) {
            ServerPlayer p = player(h);
            int pieces = 0;
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                if (!(item instanceof GearItem g) || g.set() != set) continue;
                h.assertFalse(set.worn(p), set + " shouldn't be complete with " + pieces);
                GearSlot slot = java.util.Arrays.stream(GearSlot.values()).filter(s -> s.type == g.type).findFirst().orElseThrow();
                wear(p, slot, item.getDefaultInstance());
                pieces++;
                h.assertTrue(BenchRecipe.all(h.getLevel()).stream().anyMatch(r -> r.value().result().is(item)), item + " has no recipe");
                for (Ability a : g.abilities) for (String f : new String[]{"textures/ability/" + a.id.getPath() + ".png", "models/worn/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath() + ".json"})
                    h.assertTrue(HeroTests.class.getResource("/assets/herovr/" + f) != null, "missing " + f);
            }
            h.assertTrue(pieces == 3 && set.worn(p), set + " should be complete with 3, has " + pieces);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void headGearLeavesHandsAlone(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BACK, ModContent.SHADOW_CAPE.toStack());
        h.assertTrue(Loadout.of(p).selected(Side.RIGHT) == null, "a cape alone shouldn't take over clicks");
        Loadout.set(p, Loadout.of(p).withSelected(Side.RIGHT, Abilities.SHADOW_STEP));
        h.assertTrue(Loadout.of(p).selected(Side.RIGHT) == Abilities.SHADOW_STEP, "but can be picked");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void lightningJumps(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.SHOCK_GAUNTLET.toStack());
        LivingEntity a = target(h, p, 5), b = target(h, p, 9);
        press(p, Side.RIGHT, Abilities.CHAIN_LIGHTNING, true);
        h.assertTrue(lost(a) > 0 && lost(b) > 0 && lost(a) > lost(b), "both hit, the first one harder: " + lost(a) + " and " + lost(b));
        float before = lost(a);
        press(p, Side.RIGHT, Abilities.CHAIN_LIGHTNING, true);
        h.assertTrue(lost(a) == before, "and then it has to recharge");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void superSpeedComesAndGoes(GameTestHelper h) {
        ServerPlayer p = player(h);
        var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        double normal = p.getAttributeValue(speed);
        wear(p, GearSlot.BELT, ModContent.DYNAMO_BELT.toStack());
        PowerServer.toggle(p, Abilities.SUPER_SPEED);
        h.assertTrue(p.getAttributeValue(speed) > normal * 2, "faster");
        wear(p, GearSlot.BELT, ItemStack.EMPTY);
        h.assertTrue(Math.abs(p.getAttributeValue(speed) - normal) < 1e-6, "taking the belt off ends it");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void emberIsFireproof(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.HEAD, ModContent.EMBER_MASK.toStack());
        var e = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().lava(), 4));
        SetPowers.hurt(e);
        h.assertTrue(e.isCanceled(), "lava shouldn't hurt");
        wear(p, GearSlot.RIGHT_WRIST, ModContent.FLAME_GAUNTLET.toStack());
        LivingEntity z = target(h, p, 3), far = target(h, p, 14);
        press(p, Side.RIGHT, Abilities.FLAME_NOVA, true);
        h.assertTrue(lost(z) > 0 && z.isOnFire() && lost(far) == 0, "the nova burns what's near");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void waterJetPushes(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.TIDE_GAUNTLET.toStack());
        LivingEntity z = target(h, p, 5);
        z.igniteForSeconds(10);
        press(p, Side.RIGHT, Abilities.WATER_JET, true);
        run(p, 3);
        h.assertTrue(z.getDeltaMovement().z > 0.2 && !z.isOnFire(), "pushed away and put out");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void duskHitsFromBehind(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.HEAD, ModContent.DUSK_HOOD.toStack());
        wear(p, GearSlot.BACK, ModContent.SHADOW_CAPE.toStack());
        wear(p, GearSlot.RIGHT_WRIST, ModContent.MOON_LAUNCHER.toStack());
        LivingEntity z = target(h, p, 6);
        z.setYRot(180); z.setXRot(0); // looking at the player
        Vec3 to = DuskAbilities.behind(p, z);
        h.assertTrue(to != null && to.z > z.getZ() + 0.5, "should step behind it, goes to " + to); // fake players can't be teleported
        p.moveTo(to);
        var src = p.damageSources().playerAttack(p);
        var e = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(z, new net.neoforged.neoforge.common.damagesource.DamageContainer(src, 4));
        SetPowers.hurt(e);
        h.assertTrue(e.getAmount() == 8, "double from behind, was " + e.getAmount());
        PowerServer.toggle(p, Abilities.VANISH);
        run(p, 1);
        h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "vanished");
        SetPowers.hurt(new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(z, new net.neoforged.neoforge.common.damagesource.DamageContainer(src, 4)));
        h.assertFalse(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY) || Loadout.of(p).isOn(Abilities.VANISH), "attacking gives you away");
        PowerServer.toggle(p, Abilities.VANISH);
        h.assertFalse(Loadout.of(p).isOn(Abilities.VANISH), "and it has to recharge");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void barrierStopsHits(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.BARRIER_GAUNTLET.toStack());
        LivingEntity z = target(h, p, 2);
        press(p, Side.RIGHT, Abilities.BARRIER, true);
        PowerServer.track(p, Side.RIGHT, p.getEyePosition(), AHEAD);
        var front = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().mobAttack(z), 4));
        SetPowers.hurt(front);
        z.moveTo(p.getX(), p.getY(), p.getZ() - 2);
        var back = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().mobAttack(z), 4));
        SetPowers.hurt(back);
        h.assertTrue(front.isCanceled() && !back.isCanceled(), "stops what's in front, not what's behind");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void gravityWellPullsAndStarsFall(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.NEBULA_GLOVE.toStack());
        LivingEntity z = target(h, p, 8);
        double from = z.getZ();
        PowerServer.use(p, Abilities.STAR_SHOT.id, Side.RIGHT, true, p.getEyePosition(), AHEAD);
        h.runAfterDelay(40, () -> {
            h.assertTrue(lost(z) > 0, "the star should have hit");
            h.setBlock(new BlockPos(4, 3, 6), Blocks.STONE);
            PowerServer.use(p, Abilities.GRAVITY_WELL.id, Side.RIGHT, true, p.getEyePosition(), AHEAD);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(z.getZ() < from - 0.5, "pulled towards the well, moved " + (z.getZ() - from));
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void peopleBecomeShadowsAndComeBack(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.UMBRAL_GAUNTLET.toStack());
        LivingEntity z = target(h, p, 5);
        h.assertTrue(UmbralAbilities.take(p, Side.RIGHT, new dev.herovr.vr.Aim(p.getEyePosition(), AHEAD), z), "taken");
        h.runAfterDelay(20, () -> {
            h.assertTrue(Shadowed.of(z) != null, "still a shadow");
            z.invulnerableTime = 0;
            h.assertFalse(z.hurt(p.damageSources().playerAttack(p), 5), "shadows can't be hurt");
            PowerServer.use(p, Abilities.RELEASE_SHADOWS.id, Side.RIGHT, true, p.getEyePosition(), AHEAD);
        });
        h.runAfterDelay(40, () -> {
            h.assertTrue(Shadowed.of(z) == null && !z.hasData(ModContent.SHADOWED), "and back");
            h.assertTrue(z.getHealth() == z.getMaxHealth() && z.hurt(p.damageSources().playerAttack(p), 5), "unharmed until now, but " + z.getHealth());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void frostPathMeltsAgain(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.FROST_GAUNTLET.toStack());
        h.setBlock(new BlockPos(4, 1, 2), Blocks.AIR);
        h.setBlock(new BlockPos(5, 1, 2), Blocks.GOLD_BLOCK);
        PowerServer.toggle(p, Abilities.FROST_PATH);
        run(p, 1);
        h.assertBlockPresent(ModContent.FROST.get(), new BlockPos(4, 1, 2));
        h.assertBlockPresent(Blocks.GOLD_BLOCK, new BlockPos(5, 1, 2));
        LivingEntity z = target(h, p, 4);
        press(p, Side.RIGHT, Abilities.FROST_BURST, true);
        h.assertTrue(z.isFullyFrozen() && lost(z) > 0, "frozen by the burst");
        h.runAfterDelay(125, () -> { h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 2)); h.succeed(); });
    }

    @GameTest(template = "empty")
    public static void photonBladeCutsWhatsClose(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.PHOTON_BRACER.toStack());
        LivingEntity near = target(h, p, 2), far = target(h, p, 9);
        press(p, Side.RIGHT, Abilities.PHOTON_BLADE, true);
        run(p, 1);
        h.assertTrue(lost(near) > 0 && lost(far) == 0, "only what's in reach");
        press(p, Side.RIGHT, Abilities.PHOTON_BLADE, false);
        press(p, Side.RIGHT, Abilities.PHOTON_LANCE, true);
        h.assertTrue(lost(far) > 0, "the lance goes on through");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void riftsConnect(GameTestHelper h) {
        ServerPlayer p = player(h);
        Vec3 c = p.position().add(0, 1, 0);
        Rift a = Rift.open(p, c.add(0, 0, 4), new Vec3(0, 0, -1), 0xFF9C3C), b = Rift.open(p, c.add(3, 0, 0), new Vec3(-1, 0, 0), 0xFF9C3C);
        LivingEntity z = target(h, p, 3.6);
        z.setDeltaMovement(0, 0, 0.8);
        h.assertTrue(a.through(z, b), "there's room");
        h.assertTrue(z.position().distanceTo(b.position()) < 1.5, "comes out at the other end");
        h.assertTrue(z.getDeltaMovement().x < -0.7 && Math.abs(z.getDeltaMovement().z) < 0.05, "as fast, but out of that one: " + z.getDeltaMovement());
        h.assertTrue(z.isOnPortalCooldown(), "and doesn't fall straight back in");
        Rift c2 = Rift.open(p, c.add(0, 0, 6), new Vec3(0, 0, -1), 0xFF9C3C);
        h.assertTrue(a.isRemoved() && !b.isRemoved(), "a third moves the first");
        h.assertTrue(Rift.close(p.getUUID()) && b.isRemoved() && c2.isRemoved(), "and all can be closed");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void timeStopsAndGoesOn(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 4);
        z.setNoGravity(false);
        double y = z.getY();
        ChronoAbilities.lock(z, 30);
        h.runAfterDelay(20, () -> h.assertTrue(z.getY() == y && ChronoAbilities.locked(z), "should hang there"));
        h.runAfterDelay(50, () -> { h.assertTrue(z.getY() < y && !ChronoAbilities.locked(z), "and fall after"); h.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void missilesFindTheirTarget(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 8);
        PowerShot.missile(p, p.getEyePosition(), new Vec3(0, 1, 0), z, z.position());
        h.succeedWhen(() -> h.assertTrue(lost(z) > 0, "should have hit"));
    }

    @GameTest(template = "empty")
    public static void helperArmsHitAndCatch(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BACK, ModContent.HELPER_ARMS.toStack());
        PowerServer.toggle(p, Abilities.HELPER_ARMS);
        LivingEntity z = target(h, p, 2.5);
        var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, h.getLevel());
        arrow.setPos(p.getX(), p.getY() + 1.2, p.getZ() + 2);
        arrow.setDeltaMovement(0, 0, -1);
        h.getLevel().addFreshEntity(arrow);
        p.tickCount = 9;
        run(p, 1);
        h.assertTrue(lost(z) > 0, "hits who's close");
        h.assertTrue(arrow.isRemoved(), "catches the arrow");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void everyGadgetHasTwoPowers(GameTestHelper h) {
        for (var i : ModContent.ITEMS.getEntries()) if (i.get() instanceof dev.herovr.gear.GearItem g && g.type != GearSlot.Type.SUIT) h.assertTrue(g.abilities.size() >= 2, i.getId() + " has only one");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void handsHaveTwoButtons(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.REPULSOR.toStack());
        Loadout l = Loadout.of(p);
        h.assertTrue(l.selected(Side.RIGHT) == Abilities.REPULSOR_BLAST && l.selected(Side.RIGHT, true) == Abilities.REPULSOR_THRUST, "blast and flight");
        h.assertTrue(l.selected(Side.LEFT, true) == null, "nothing on the other hand");
        Loadout.set(p, l.withSelected(Side.RIGHT, Abilities.REPULSOR_THRUST));
        l = Loadout.of(p);
        h.assertTrue(l.selected(Side.RIGHT) == Abilities.REPULSOR_THRUST && l.selected(Side.RIGHT, true) == Abilities.REPULSOR_BLAST, "they swap");
        wear(p, GearSlot.HEAD, ModContent.MASK.toStack());
        Loadout.set(p, Loadout.of(p).withSelected(Side.RIGHT, Abilities.QUICK_DODGE, true));
        h.assertTrue(Loadout.of(p).selected(Side.RIGHT, true) == Abilities.QUICK_DODGE, "body gear can go on the second");
        var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        Loadout back = Loadout.CODEC.parse(ops, Loadout.CODEC.encodeStart(ops, Loadout.of(p)).getOrThrow()).getOrThrow();
        h.assertTrue(back.picks().equals(Loadout.of(p).picks()), "saved");
        wear(p, GearSlot.HEAD, ItemStack.EMPTY);
        h.assertTrue(Loadout.of(p).selected(Side.RIGHT, true) == Abilities.REPULSOR_BLAST, "and falls back when it's gone");
        wear(p, GearSlot.RIGHT_WRIST, ModContent.PHOTON_BRACER.toStack());
        h.assertTrue(Loadout.of(p).selected(Side.RIGHT, true) == Abilities.PHOTON_LANCE, "a new gadget brings its own two");
        h.succeed();
    }

    /** Every second power that hurts, on someone right in front. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void secondPowersHit(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 2);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.GRAVITY_GLOVE.toStack());
        press(p, Side.RIGHT, Abilities.FORCE_PUSH, true);
        h.assertTrue(lost(z) > 0 && z.getDeltaMovement().z > 0.5, "pushed away");
        Object[][] all = {{GearSlot.BACK, ModContent.CLOAK, Abilities.CLOAK_SWEEP}, {GearSlot.BACK, ModContent.BLAZE_WINGS, Abilities.EMBER_FEATHERS}, {GearSlot.BACK, ModContent.SHADOW_CAPE, Abilities.SHADOW_BIND},
            {GearSlot.HEAD, ModContent.VOLT_GOGGLES, Abilities.STATIC_GAZE}, {GearSlot.HEAD, ModContent.STAR_CIRCLET, Abilities.HEALING_LIGHT}, {GearSlot.BELT, ModContent.DYNAMO_BELT, Abilities.DISCHARGE}};
        for (Object[] t : all) {
            z.setDeltaMovement(Vec3.ZERO);
            z.setHealth(z.getMaxHealth());
            wear(p, (GearSlot) t[0], ((net.neoforged.neoforge.registries.DeferredItem<?>) t[1]).toStack());
            press(p, Side.RIGHT, (Ability) t[2], true);
            h.assertTrue(lost(z) > 0, ((Ability) t[2]).id + " should hurt");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dodgingIsSafe(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.HEAD, ModContent.MASK.toStack());
        press(p, Side.RIGHT, Abilities.QUICK_DODGE, true);
        var hit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().generic(), 5));
        SetPowers.hurt(hit);
        h.assertTrue(hit.isCanceled(), "nothing hits you meanwhile");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void heroMeterFillsAndSurges(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.BEAST_CLAWS.toStack());
        LivingEntity z = target(h, p, 2);
        press(p, Side.RIGHT, Abilities.CLAW_SLASH, true);
        float normal = lost(z), filled = HeroMeter.value(p);
        h.assertTrue(normal > 0 && filled > 0 && !HeroMeter.surge(p), "fills with a hit, and isn't ready yet");
        HeroMeter.add(p, 100);
        h.assertTrue(HeroMeter.surge(p) && HeroMeter.surging(p) && HeroMeter.value(p) == 0, "and comes out when it's full");
        z.setHealth(z.getMaxHealth());
        z.setPos(p.getX(), p.getY(), p.getZ() + 2);
        press(p, Side.RIGHT, Abilities.CLAW_SLASH, true);
        h.assertTrue(lost(z) > normal * 1.2f, "harder, and ready again at once: " + lost(z) + " after " + normal);
        h.assertTrue(Abilities.POUNCE.wait(p) < Abilities.POUNCE.cooldown * 0.6, "recharges faster");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void clonesTakeThreeHits(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.NINJA_BRACER.toStack());
        press(p, Side.RIGHT, Abilities.SHADOW_CLONES, true);
        LivingEntity z = target(h, p, 2);
        for (int i = 0; i < 4; i++) {
            var hit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().mobAttack(z), 3));
            SetPowers.hurt(hit);
            h.assertTrue(hit.isCanceled() == i < 3, "three hits, not " + i);
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void newWeaponsReach(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.ELASTIC_GAUNTLET.toStack());
        LivingEntity z = target(h, p, 6);
        press(p, Side.RIGHT, Abilities.LONG_PUNCH, true);
        h.runAfterDelay(6, () -> {
            h.assertTrue(lost(z) > 0, "long punch");
            again(p, z, ModContent.LIGHT_RING.toStack(), GearSlot.RIGHT_WRIST);
            press(p, Side.RIGHT, Abilities.LIGHT_FIST, true);
        });
        h.runAfterDelay(16, () -> {
            h.assertTrue(lost(z) > 0, "light fist");
            again(p, z, ModContent.SPIRIT_GAUNTLET.toStack(), GearSlot.RIGHT_WRIST);
            press(p, Side.RIGHT, Abilities.SPIRIT_WAVE, true);
            press(p, Side.RIGHT, Abilities.SPIRIT_WAVE, false);
        });
        h.runAfterDelay(22, () -> {
            h.assertTrue(lost(z) > 0, "spirit wave");
            again(p, z, ModContent.LASER_VISOR.toStack(), GearSlot.HEAD);
            press(p, Side.RIGHT, Abilities.OPTIC_BLAST, true);
            h.assertTrue(lost(z) > 0, "optic blast");
            again(p, z, ModContent.NINJA_BRACER.toStack(), GearSlot.RIGHT_WRIST);
            press(p, Side.RIGHT, Abilities.THROWING_STARS, true);
        });
        h.runAfterDelay(34, () -> {
            h.assertTrue(lost(z) > 0, "throwing stars");
            again(p, z, ModContent.GRAPPLE_LAUNCHER.toStack(), GearSlot.RIGHT_WRIST);
            press(p, Side.RIGHT, Abilities.STICKY_BOMB, true);
        });
        h.runAfterDelay(50, () -> h.assertTrue(lost(z) == 0, "the bomb only ticks at first"));
        h.runAfterDelay(90, () -> { h.assertTrue(lost(z) > 0, "and then goes off"); h.succeed(); });
    }

    private static void again(ServerPlayer p, LivingEntity z, ItemStack gear, GearSlot slot) {
        wear(p, slot, gear);
        z.setHealth(z.getMaxHealth());
        z.setDeltaMovement(Vec3.ZERO);
        z.setPos(p.getX(), p.getY(), p.getZ() + 6);
        z.clearFire();
    }

    @GameTest(template = "empty")
    public static void pounceLandsOnThem(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.BEAST_CLAWS.toStack());
        LivingEntity z = target(h, p, 1.5);
        press(p, Side.RIGHT, Abilities.POUNCE, true);
        h.runAfterDelay(4, () -> { h.assertTrue(lost(z) > 6, "hit hard"); h.succeed(); });
    }

    private static byte[] zigzag() { return dev.herovr.magic.Pattern.pack(new double[][]{{-1, 0}, {-1, 1}, {0, 1}, {0, 0}, {1, 0}, {1, 1}, {1, -1}}); }

    @GameTest(template = "empty")
    public static void sigilsMergeSpells(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        var both = java.util.List.of(HeroVR.id("mend"), HeroVR.id("quake"));
        var circle = dev.herovr.magic.Pattern.pack(Spells.get(HeroVR.id("ward")).pattern().shape);
        h.assertTrue(!Sigils.edit(p, -1, new Sigil("Copy", both, circle)), "that's Ward's pattern");
        h.assertTrue(!Sigils.edit(p, -1, new Sigil("None", java.util.List.of(HeroVR.id("nope")), zigzag())), "no such spell");
        h.assertTrue(Sigils.edit(p, -1, new Sigil("Second Wind", both, zigzag())), "a new pattern is fine");
        h.assertTrue(!Sigils.edit(p, -1, new Sigil("Again", both, zigzag())), "but not twice");
        Spell s = Spells.recognize(p, dev.herovr.magic.Pattern.unpack(zigzag()));
        h.assertTrue(s != null && s.displayName().getString().equals("Second Wind"), "drawing it finds it");
        LivingEntity z = target(h, p, 3);
        p.setHealth(4);
        Spells.cast(p, s.id(), Side.RIGHT, p.getEyePosition(), AHEAD);
        h.assertTrue(p.getHealth() == 10 && lost(z) > 0, "both happen");
        var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Sigils back = Sigils.CODEC.parse(ops, Sigils.CODEC.encodeStart(ops, Sigils.of(p)).getOrThrow()).getOrThrow();
        h.assertTrue(back.list.size() == 1 && java.util.Arrays.equals(back.list.get(0).shape(), zigzag()), "saved");
        h.assertTrue(Sigils.edit(p, 0, new Sigil("", java.util.List.of(), new byte[0])) && Sigils.of(p).list.isEmpty(), "thrown away");
        h.succeed();
    }

    /** A bolt takes the other spell along. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void boltsCarrySpells(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        LivingEntity z = target(h, p, 8);
        Sigils.edit(p, -1, new Sigil("", java.util.List.of(HeroVR.id("ice_lance"), HeroVR.id("lift")), zigzag()));
        Spells.cast(p, HeroVR.id("sigil/0"), Side.RIGHT, p.getEyePosition(), AHEAD);
        h.assertTrue(!z.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION), "not before it lands");
        h.succeedWhen(() -> h.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION) && lost(z) > 0, "frozen and floating"));
    }

    @GameTest(batch = "chicken", template = "empty", timeoutTicks = 260)
    public static void chickensTurnBack(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        LivingEntity z = target(h, p, 4);
        var id = z.getUUID();
        z.setHealth(13);
        Spells.cast(p, HeroVR.id("transmute"), Side.RIGHT, p.getEyePosition(), AHEAD);
        h.assertTrue(z.isRemoved(), "gone");
        h.assertEntityPresent(EntityType.CHICKEN);
        h.getEntities(EntityType.CHICKEN).forEach(c -> c.setNoAi(true)); // or it may walk out of the part of the world that's loaded
        h.runAfterDelay(210, () -> {
            var now = h.getLevel().getEntity(id);
            var left = h.getEntities(EntityType.CHICKEN);
            HeroVR.LOG.info("Back: {}, health {}, chickens {}", now, now instanceof LivingEntity l ? l.getHealth() : -1, left);
            h.assertTrue(now instanceof LivingEntity back && back.getType() == z.getType() && back.getHealth() == 13, "the same one is back");
            h.assertEntityNotPresent(EntityType.CHICKEN);
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void newSpellsHurt(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        LivingEntity z = target(h, p, 4);
        for (int x = 1; x < 8; x++) for (int y = 1; y < 13; y++) h.setBlock(new BlockPos(x, 1, y), Blocks.STONE); // fangs need a floor
        String[] all = {"chain_spark", "drain", "sunburst", "fangs", "tide", "tornado", "arcane_missiles", "meteor"};
        for (int i = 0; i < all.length; i++) {
            String s = all[i];
            h.runAfterDelay(1 + i * 20, () -> { again(p, z, ModContent.TOME.toStack(), GearSlot.TOME); z.setPos(p.getX(), p.getY(), p.getZ() + 4); z.invulnerableTime = 0; Spells.cast(p, HeroVR.id(s), Side.RIGHT, p.getEyePosition(), AHEAD); });
            h.runAfterDelay(20 + i * 20, () -> h.assertTrue(lost(z) > 0, s + " should hurt"));
        }
        h.runAfterDelay(165, h::succeed);
    }

    @GameTest(template = "empty")
    public static void phoenixRises(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.TOME, ModContent.TOME.toStack());
        var e = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(p, p.damageSources().generic());
        dev.herovr.ServerEvents.death(e);
        h.assertTrue(!e.isCanceled(), "not without the spell");
        Spells.cast(p, HeroVR.id("phoenix"), Side.RIGHT, p.getEyePosition(), AHEAD);
        dev.herovr.ServerEvents.death(e);
        h.assertTrue(e.isCanceled() && p.getHealth() == 10, "back with 5 hearts");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void commonShapesAreAllowed(GameTestHelper h) {
        ServerPlayer p = player(h);
        double[][] heart = new double[33][];
        for (int i = 0; i < 33; i++) { double t = i * Math.PI / 16; heart[i] = new double[]{16 * Math.pow(Math.sin(t), 3), 13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)}; }
        var one = java.util.List.of(HeroVR.id("mend"));
        h.assertTrue(Sigils.edit(p, -1, new Sigil("Heart", one, dev.herovr.magic.Pattern.pack(heart))), "a heart");
        h.assertTrue(Sigils.edit(p, -1, new Sigil("Triangle", one, dev.herovr.magic.Pattern.pack(new double[][]{{0, 1}, {1, -0.8}, {-1, -0.8}, {0, 1}}))), "a triangle");
        h.assertTrue(!Sigils.edit(p, -1, new Sigil("Box", one, dev.herovr.magic.Pattern.pack(new double[][]{{-1, 1}, {1, 1}, {1, -1}, {-1, -1}, {-1, 1}}))), "a square is too round");
        h.assertTrue(Spells.recognize(p, new double[][]{{1, -0.8}, {-1, -0.8}, {0, 1}, {1, -0.8}}).displayName().getString().equals("Triangle"), "from another corner");
        h.assertTrue(Spells.recognize(p, heart).displayName().getString().equals("Heart"), "and the heart isn't a circle");
        for (Spell s : Spells.all()) h.assertTrue(Spells.recognize(p, s.pattern().shape) == s, s.id() + " still works");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void techHurts(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 5);
        Object[][] all = {{ModContent.SONIC_CANNON, Abilities.BASS_DROP, 26}, {ModContent.ARROW_LAUNCHER, Abilities.BLAST_ARROW, 12}, {ModContent.ENERGY_WHIP, Abilities.WHIP_CRACK, 6},
            {ModContent.ENERGY_WHIP, Abilities.WHIP_GRAB, 8}, {ModContent.VENOM_GAUNTLET, Abilities.VENOM_SPIT, 14}, {ModContent.VENOM_GAUNTLET, Abilities.TOXIC_CLOUD, 20}};
        int at = 1;
        for (Object[] o : all) {
            var item = (net.neoforged.neoforge.registries.DeferredItem<?>) o[0];
            Ability a = (Ability) o[1];
            h.runAfterDelay(at, () -> { again(p, z, item.toStack(), GearSlot.RIGHT_WRIST); z.invulnerableTime = 0; PowerServer.use(p, a.id, Side.RIGHT, true, p.getEyePosition().add(0, -0.4, 0), AHEAD); });
            h.runAfterDelay(at += (int) o[2], () -> h.assertTrue(lost(z) >= 1.5, a.id + " did " + lost(z)));
            at += 2;
        }
        h.runAfterDelay(at, h::succeed);
    }

    @GameTest(template = "empty")
    public static void drillDigs(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.DRILL_GAUNTLET.toStack());
        h.setBlock(new BlockPos(4, 3, 5), Blocks.STONE);
        h.setBlock(new BlockPos(4, 3, 6), Blocks.BEDROCK);
        h.setBlock(new BlockPos(5, 2, 7), Blocks.IRON_ORE);
        h.assertTrue(dev.herovr.ability.TechAbilities.ores(p, 11).contains(h.absolutePos(new BlockPos(5, 2, 7))), "the scan finds the ore");
        press(p, Side.RIGHT, Abilities.DRILL, true);
        run(p, 3);
        h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 3, 5));
        run(p, 17);
        h.assertBlockNotPresent(Blocks.STONE, new BlockPos(4, 3, 5));
        run(p, 40);
        h.assertBlockPresent(Blocks.BEDROCK, new BlockPos(4, 3, 6));
        press(p, Side.RIGHT, Abilities.DRILL, false);
        h.succeed();
    }

    @GameTest(batch = "decoy", template = "empty")
    public static void monstersFallForDecoys(GameTestHelper h) {
        ServerPlayer p = player(h);
        var z = (net.minecraft.world.entity.Mob) target(h, p, 7);
        z.setTarget(p);
        h.assertTrue(z.getTarget() == p, "it's after you");
        wear(p, GearSlot.BELT, ModContent.HOLO_PROJECTOR.toStack());
        press(p, Side.RIGHT, Abilities.DECOY, true);
        h.runAfterDelay(12, () -> {
            h.assertTrue(z.getTarget() == null, "not any more");
            z.setTarget(p);
            h.assertTrue(z.getTarget() == null, "and can't pick you again");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void gravityBeltAndMedic(GameTestHelper h) {
        ServerPlayer p = player(h);
        double g = p.getGravity();
        wear(p, GearSlot.BELT, ModContent.GRAVITY_BELT.toStack());
        PowerServer.toggle(p, Abilities.LOW_GRAVITY);
        h.assertTrue(p.getGravity() < g * 0.4, "light");
        wear(p, GearSlot.BELT, ModContent.MEDIC_BELT.toStack());
        h.assertTrue(p.getGravity() == g, "taking it off makes you heavy again");
        p.setHealth(5);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        press(p, Side.RIGHT, Abilities.ADRENALINE, true);
        h.assertTrue(p.getHealth() == 9 && !p.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "better");
        var wolf = h.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(5, 2, 3));
        wolf.setNoGravity(true);
        wolf.setOwnerUUID(p.getUUID());
        wolf.setHealth(2);
        press(p, Side.RIGHT, Abilities.HEAL_FIELD, true);
        h.runAfterDelay(30, () -> { h.assertTrue(wolf.getHealth() > 2, "your dog too"); h.succeed(); });
    }

    @GameTest(template = "empty")
    public static void holoWatchHasThree(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.HOLO_WATCH.toStack());
        Loadout l = Loadout.of(p);
        h.assertTrue(l.selected(Side.LEFT) == Abilities.WAYPOINT && l.selected(Side.LEFT, true) == Abilities.RADAR, "mark and radar");
        PowerServer.toggle(p, Abilities.RADAR);
        PowerServer.toggle(p, Abilities.HOLO_MAP);
        h.assertTrue(Loadout.of(p).isOn(Abilities.RADAR) && Loadout.of(p).isOn(Abilities.HOLO_MAP), "both at once");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void droneShoots(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 6);
        wear(p, GearSlot.BACK, ModContent.DRONE_PACK.toStack());
        PowerServer.toggle(p, Abilities.DRONE);
        for (int i = 0; i < 30; i++) { p.tickCount++; run(p, 1); }
        h.assertTrue(lost(z) > 0 && z.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "marked and stung");
        h.succeed();
    }

    private static dev.herovr.suit.MechState mech(ServerPlayer p) { return dev.herovr.ability.Mechs.state(p); }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mechPartsFlyOn(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.LEFT_WRIST, ModContent.WEB_SHOOTER.toStack());
        wear(p, GearSlot.SUIT, ModContent.MECH_PARTS.toStack());
        double armor = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        h.assertTrue(!Loadout.of(p).suited() && !Loadout.of(p).provides(Abilities.CHEST_BEAM, Side.RIGHT) && Loadout.of(p).item(GearSlot.RIGHT_WRIST) == null, "it has to come first");
        PowerServer.toggle(p, Abilities.SUIT_UP);
        h.assertTrue(!Loadout.of(p).suited() && mech(p).phase() == dev.herovr.suit.MechState.UP, "on its way");
        h.runAfterDelay(dev.herovr.suit.MechMode.PARTS.total + 4, () -> {
            Loadout l = Loadout.of(p);
            h.assertTrue(l.armored() && mech(p).phase() == dev.herovr.suit.MechState.NONE, "all on");
            h.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) >= armor + 16, "it's armor");
            h.assertTrue(l.gear(GearSlot.LEFT_WRIST).is(ModContent.WEB_SHOOTER.get()) && l.gear(GearSlot.RIGHT_WRIST).is(ModContent.REPULSOR.get()) && l.builtIn(GearSlot.RIGHT_WRIST) && !l.builtIn(GearSlot.LEFT_WRIST), "your own gear goes first");
            h.assertTrue(l.isOn(Abilities.VISOR_HUD) && l.provides(Abilities.JET_FLIGHT, Side.LEFT) && l.provides(Abilities.CHEST_BEAM, Side.LEFT), "with its powers");
            PowerServer.toggle(p, Abilities.FACEPLATE);
            PowerServer.toggle(p, Abilities.SUIT_UP);
            l = Loadout.of(p);
            h.assertTrue(!l.suited() && !l.isOn(Abilities.VISOR_HUD) && !l.isOn(Abilities.FACEPLATE) && l.item(GearSlot.RIGHT_WRIST) == null, "and without them");
            h.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == armor && mech(p).phase() == dev.herovr.suit.MechState.DOWN, "flying off");
        });
        h.runAfterDelay(dev.herovr.suit.MechMode.PARTS.total + 8 + dev.herovr.suit.MechMode.PARTS.downTotal(), () -> { h.assertTrue(mech(p).phase() == dev.herovr.suit.MechState.NONE, "gone"); h.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mechSentryWaitsForYou(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (int x = 1; x < 8; x++) for (int z = 1; z < 8; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        wear(p, GearSlot.SUIT, ModContent.MECH_SENTRY.toStack());
        PowerServer.toggle(p, Abilities.SUIT_UP);
        h.runAfterDelay(65, () -> {
            var all = h.getEntities(ModContent.MECH_SUIT.get());
            h.assertTrue(all.size() == 1 && all.get(0).mode() == dev.herovr.entity.MechEntity.WAITING, "it stands there: " + all.size());
            h.assertTrue(!Loadout.of(p).suited() && mech(p).phase() == dev.herovr.suit.MechState.NONE, "and waits");
            h.assertTrue(all.get(0).position().distanceTo(p.position()) > 1, "in front of you");
            p.setPos(all.get(0).position());
        });
        h.runAfterDelay(92, () -> {
            h.assertTrue(Loadout.of(p).armored() && h.getEntities(ModContent.MECH_SUIT.get()).isEmpty(), "stepped in");
            PowerServer.toggle(p, Abilities.SUIT_UP);
            h.assertTrue(!Loadout.of(p).suited(), "stepped out");
        });
        h.runAfterDelay(94, () -> { h.assertTrue(h.getLevel().getEntities(ModContent.MECH_SUIT.get(), e -> e.position().distanceTo(p.position()) < 6).size() == 1, "it leaves by itself"); h.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mechComesBackHalfway(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.SUIT, ModContent.MECH_NANO.toStack());
        PowerServer.toggle(p, Abilities.SUIT_UP);
        h.runAfterDelay(20, () -> { PowerServer.toggle(p, Abilities.SUIT_UP); h.assertTrue(mech(p).phase() == dev.herovr.suit.MechState.DOWN, "called off"); });
        h.runAfterDelay(45, () -> {
            h.assertTrue(mech(p).phase() == dev.herovr.suit.MechState.NONE && !Loadout.of(p).suited(), "gone again");
            wear(p, GearSlot.SUIT, ModContent.MECH_CASE.toStack());
            PowerServer.toggle(p, Abilities.SUIT_UP);
        });
        h.runAfterDelay(60, () -> wear(p, GearSlot.SUIT, ItemStack.EMPTY)); // taken away while unfolding
        h.runAfterDelay(140, () -> { h.assertTrue(!Loadout.of(p).suited() && mech(p).phase() == dev.herovr.suit.MechState.NONE, "no suit, no suit"); h.succeed(); });
    }

    @GameTest(template = "empty")
    public static void chestBeamBurns(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 5);
        wear(p, GearSlot.SUIT, ModContent.MECH_NANO.toStack());
        Loadout.set(p, Loadout.of(p).withOn(Abilities.SUIT_UP, true));
        press(p, Side.RIGHT, Abilities.CHEST_BEAM, true);
        h.onEachTick(() -> run(p, 1));
        h.runAfterDelay(8, () -> h.assertTrue(lost(z) == 0, "still charging"));
        h.runAfterDelay(26, () -> {
            h.assertTrue(lost(z) > 3, "did " + lost(z));
            press(p, Side.RIGHT, Abilities.CHEST_BEAM, false);
            h.succeed();
        });
    }

    private static void suited(ServerPlayer p, ItemStack suit) {
        wear(p, GearSlot.SUIT, suit);
        Loadout.set(p, Loadout.of(p).withOn(Abilities.SUIT_UP, true));
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void specialSuitsHurt(GameTestHelper h) {
        ServerPlayer p = player(h);
        for (int x = 1; x < 8; x++) for (int z = 1; z < 9; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        LivingEntity z = target(h, p, 3);
        Object[][] all = {{ModContent.SYMBIOTE_SUIT, Abilities.TENDRILS, 8}, {ModContent.SYMBIOTE_SUIT, Abilities.DEVOUR, 3}, {ModContent.TITAN_SUIT, Abilities.TITAN_SLAM, 10}, {ModContent.PHANTOM_SUIT, Abilities.PHASE_STRIKE, 9},
            {ModContent.PHANTOM_SUIT, Abilities.EMP_PULSE, 3}, {ModContent.MAGMA_SUIT, Abilities.ERUPTION, 14}, {ModContent.MAGMA_SUIT, Abilities.HEAT_WAVE, 3}, {ModContent.STORM_SUIT, Abilities.SKY_STRIKE, 9}, {ModContent.STORM_SUIT, Abilities.BOLT_RIDE, 3},
            {ModContent.CRYSTAL_SUIT, Abilities.CRYSTAL_SPIKES, 12}, {ModContent.CRYSTAL_SUIT, Abilities.CRYSTAL_PRISON, 45}, {ModContent.WEAVER_SUIT, Abilities.LEG_FLURRY, 6}, {ModContent.WEAVER_SUIT, Abilities.WEB_TRAP, 10}, {ModContent.RONIN_SUIT, Abilities.BLADE_STORM, 14}};
        Vec3 here = p.position();
        int at = 1;
        for (Object[] o : all) {
            var item = (net.neoforged.neoforge.registries.DeferredItem<?>) o[0];
            Ability a = (Ability) o[1];
            h.runAfterDelay(at, () -> {
                p.moveTo(here.x, here.y, here.z, 0, 0);
                again(p, z, ItemStack.EMPTY, GearSlot.SUIT);
                z.moveTo(here.x, here.y, here.z + 3);
                z.setDeltaMovement(Vec3.ZERO);
                z.clearFire();
                suited(p, item.toStack());
                PowerServer.use(p, a.id, Side.RIGHT, true, p.getEyePosition().add(0, -0.4, 0), AHEAD);
            });
            h.runAfterDelay(at += (int) o[2], () -> h.assertTrue(lost(z) >= 1.5, a.id + " did " + lost(z)));
            at += 2;
        }
        h.runAfterDelay(at, h::succeed);
    }

    /** The machines and symbiotes that came later. */
    @GameTest(batch = "suits", template = "empty", timeoutTicks = 500)
    public static void moreSuitsHurt(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.onEachTick(() -> PowerServer.tick(p)); // for what you hold
        for (int x = 1; x < 8; x++) for (int z = 1; z < 9; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        LivingEntity z = target(h, p, 3);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(90); // a barrage would be the end of it
        Object[][] all = {{ModContent.ARSENAL_SUIT, Abilities.MINIGUN, 14}, {ModContent.ARSENAL_SUIT, Abilities.BARRAGE, 32}, {ModContent.SKYHAWK_SUIT, Abilities.AIRSTRIKE, 50}, {ModContent.SKYHAWK_SUIT, Abilities.SONIC_DASH, 6}, {ModContent.LEVIATHAN_SUIT, Abilities.HARPOON, 3}, {ModContent.LEVIATHAN_SUIT, Abilities.DEPTH_CHARGE, 34}, {ModContent.EXCAVATOR_SUIT, Abilities.ROCK_BREAKER, 8}, {ModContent.EXCAVATOR_SUIT, Abilities.TUNNEL_BORE, 8}, {ModContent.RAILGUN_SUIT, Abilities.MAGNET_STORM, 34}, {ModContent.CLOCKWORK_SUIT, Abilities.STEAM_BURST, 8}, {ModContent.RAMPAGE_SUIT, Abilities.BLADE_ARMS, 3}, {ModContent.RAMPAGE_SUIT, Abilities.SPIKE_BURST, 3}, {ModContent.BLIGHT_SUIT, Abilities.ACID_SPIT, 8}, {ModContent.BLIGHT_SUIT, Abilities.CORRODE, 8}, {ModContent.BRUTE_SUIT, Abilities.HAMMER_ARMS, 8}, {ModContent.REMEDY_SUIT, Abilities.CLEANSE, 3}, {ModContent.REMEDY_SUIT, Abilities.PURGE, 3}};
        Vec3 here = p.position();
        int at = 1;
        for (Object[] o : all) {
            var item = (net.neoforged.neoforge.registries.DeferredItem<?>) o[0];
            Ability a = (Ability) o[1];
            h.runAfterDelay(at, () -> {
                p.moveTo(here.x, here.y, here.z, 0, 0);
                again(p, z, ItemStack.EMPTY, GearSlot.SUIT);
                z.moveTo(here.x, here.y, here.z + 3);
                z.setDeltaMovement(Vec3.ZERO);
                z.clearFire();
                z.removeAllEffects();
                suited(p, item.toStack());
                PowerServer.use(p, a.id, Side.RIGHT, true, p.getEyePosition().add(0, -0.4, 0), AHEAD);
            });
            h.runAfterDelay(at += (int) o[2], () -> { h.assertTrue(lost(z) >= 1.5, a.id + " did " + lost(z)); PowerServer.use(p, a.id, Side.RIGHT, false, p.getEyePosition().add(0, -0.4, 0), AHEAD); });
            at += 5;
        }
        h.runAfterDelay(at, h::succeed);
    }

    @GameTest(batch = "gadgets", template = "empty", timeoutTicks = 300)
    public static void sixGadgetsWork(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.onEachTick(() -> PowerServer.tick(p)); // for what you hold
        for (int x = 1; x < 8; x++) for (int z = 1; z < 9; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        LivingEntity z = target(h, p, 3);
        Object[][] all = {{ModContent.CONSTRUCT_GAUNTLET, Abilities.LIGHT_HAMMER, 16}, {ModContent.MAGNET_GAUNTLET, Abilities.SCRAP_SHOT, 3}, {ModContent.VINE_BRACER, Abilities.VINE_SNARE, 30},
            {ModContent.SAND_GAUNTLET, Abilities.SAND_BLAST, 8}, {ModContent.SAND_GAUNTLET, Abilities.SANDSTORM, 14}, {ModContent.PSYCHIC_CROWN, Abilities.MIND_BLAST, 3}, {ModContent.SIZE_BLASTER, Abilities.SHRINK_RAY, 12}};
        Vec3 here = p.position();
        int at = 1;
        for (Object[] o : all) {
            var item = (net.neoforged.neoforge.registries.DeferredItem<?>) o[0];
            Ability a = (Ability) o[1];
            h.runAfterDelay(at, () -> {
                p.moveTo(here.x, here.y, here.z, 0, 0);
                again(p, z, item.toStack(), item == ModContent.PSYCHIC_CROWN ? GearSlot.HEAD : GearSlot.RIGHT_WRIST);
                z.moveTo(here.x, here.y, here.z + 3);
                z.setDeltaMovement(Vec3.ZERO);
                PowerServer.use(p, a.id, Side.RIGHT, true, p.getEyePosition().add(0, -0.4, 0), AHEAD);
            });
            h.runAfterDelay(at += (int) o[2], () -> {
                h.assertTrue(lost(z) >= 1.5, a.id + " did " + lost(z));
                if (a == Abilities.SHRINK_RAY) h.assertTrue(z.getScale() < 0.5f, "still " + z.getScale());
                PowerServer.use(p, a.id, Side.RIGHT, false, p.getEyePosition().add(0, -0.4, 0), AHEAD);
            });
            at += 3;
        }
        h.runAfterDelay(at, h::succeed);
    }

    /** On your side it doesn't go for you and you can't hurt each other; a wild one leaves a sample. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void symbiotesTakeSides(GameTestHelper h) {
        ServerPlayer p = player(h);
        var mine = (net.minecraft.world.entity.Mob) target(h, p, 3);
        h.assertTrue(dev.herovr.ability.SymbioteAbilities.give(p, mine, 30), "didn't take");
        h.assertTrue(dev.herovr.ability.Infected.allied(mine, p), "not on our side");
        mine.setTarget(p);
        h.assertTrue(mine.getTarget() != p, "goes for its friend");
        mine.hurt(p.damageSources().playerAttack(p), 5);
        h.assertTrue(lost(mine) == 0, "hurt its friend");
        h.runAfterDelay(40, () -> {
            h.assertTrue(dev.herovr.ability.Infected.of(mine) == null || mine.isRemoved(), "still has it");
            var wild = (net.minecraft.world.entity.Mob) target(h, p, 3);
            dev.herovr.ability.Infected.infect(wild, null, 0x8A1420, 0);
            h.assertTrue(wild.getMaxHealth() > 0 && !dev.herovr.ability.Infected.allied(wild, p), "wild ones are nobody's");
            wild.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(!p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, wild.getBoundingBox().inflate(3), i -> i.getItem().is(ModContent.SAMPLE.get())).isEmpty(), "left nothing");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void bondGrows(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 3);
        suited(p, ModContent.RAMPAGE_SUIT.toStack());
        int was = p.getData(ModContent.BOND);
        z.hurt(p.damageSources().playerAttack(p), 8);
        h.assertTrue(p.getData(ModContent.BOND) > was, "nothing learned");
        h.assertTrue(dev.herovr.ability.Symbiotes.level(0) == 1 && dev.herovr.ability.Symbiotes.level(1800) == 5, "levels");
        h.succeed();
    }

    @GameTest(batch = "meteor", template = "empty", timeoutTicks = 100)
    public static void meteorsBringSlime(GameTestHelper h) {
        ServerPlayer p = player(h);
        boolean came = false;
        for (int i = 0; i < 40 && !came; i++) came = dev.herovr.ability.Symbiotes.meteor(p, 9); // not every side is loaded
        h.assertTrue(came, "none came");
        h.runAfterDelay(60, () -> {
            BlockPos c = p.blockPosition();
            boolean goo = false;
            for (BlockPos b : BlockPos.betweenClosed(c.offset(-20, -8, -20), c.offset(20, 12, 20))) if (p.level().getBlockState(b).is(ModContent.GOO.get())) { goo = true; p.level().removeBlock(b, false); }
            for (var m : p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(24), m -> dev.herovr.ability.Infected.of(m) != null)) m.discard();
            h.assertTrue(goo, "no slime");
            h.succeed();
        });
    }

    private static ItemStack with(ItemStack device, dev.herovr.cosmic.Core... cores) { for (var c : cores) dev.herovr.cosmic.CoreDevice.add(device, c); return device; }

    @GameTest(template = "empty")
    public static void coresGoIntoDevices(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.CORE_STAFF.toStack());
        for (var c : dev.herovr.cosmic.Core.values()) for (Ability a : c.powers()) h.assertFalse(Loadout.of(p).provides(a, Side.RIGHT), "nothing in it yet");
        int in = 0;
        for (var c : dev.herovr.cosmic.Core.values()) if (dev.herovr.cosmic.CoreItem.set(p, c.item(), GearSlot.RIGHT_WRIST)) in++;
        h.assertTrue(in == 2 && Loadout.of(p).provides(Abilities.TETHER_STEP, Side.RIGHT) && Loadout.of(p).provides(Abilities.ECHO_FIELD, Side.RIGHT) && !Loadout.of(p).provides(Abilities.NOVA_ORB, Side.RIGHT), "two sockets, holds " + in);
        ItemStack s = with(ModContent.ORBIT_MANTLE.toStack(), dev.herovr.cosmic.Core.values());
        h.assertTrue(dev.herovr.cosmic.Core.in(s).size() == 7 && dev.herovr.cosmic.CoreDevice.pop(s) == dev.herovr.cosmic.Core.NOVA && dev.herovr.cosmic.Core.in(s).size() == 6, "in and out");
        for (var c : dev.herovr.cosmic.Core.values()) for (Ability a : c.powers()) h.assertTrue(HeroTests.class.getResource("/assets/herovr/textures/ability/" + a.id.getPath() + ".png") != null, "no picture for " + a.id);
        h.succeed();
    }

    @GameTest(batch = "cores", template = "empty", timeoutTicks = 400)
    public static void corePowersHurt(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.onEachTick(() -> PowerServer.tick(p));
        for (int x = 1; x < 8; x++) for (int z = 1; z < 9; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        LivingEntity z = target(h, p, 3);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(90);
        ItemStack all = with(ModContent.ORBIT_MANTLE.toStack(), dev.herovr.cosmic.Core.values());
        Object[][] what = {{Abilities.CORE_BOLT, 3}, {Abilities.STAFF_SLAM, 3}, {Abilities.FORGE_BEAM, 9}, {Abilities.FORGE_SHATTER, 3}, {Abilities.DREAM_FRIGHT, 3}, {Abilities.BLOOM_DRAIN, 9}, {Abilities.NOVA_HALO, 14}, {Abilities.AXE_STRIKE, 3}, {Abilities.MIRAGE_SWAP, 3}, {Abilities.TETHER_ORBIT, 90}};
        Vec3 here = p.position();
        wear(p, GearSlot.BACK, all);
        int at = 1;
        for (Object[] o : what) {
            Ability a = (Ability) o[0];
            h.runAfterDelay(at, () -> {
                p.moveTo(here.x, here.y, here.z, 0, 0);
                again(p, z, (a == Abilities.CORE_BOLT ? ModContent.ORRERY_BRACER : a == Abilities.AXE_STRIKE ? ModContent.STORM_AXE : ModContent.CORE_STAFF).toStack(), GearSlot.RIGHT_WRIST);
                z.moveTo(here.x, here.y, here.z + 3);
                PowerServer.use(p, a.id, Side.RIGHT, true, p.getEyePosition().add(0, -0.4, 0), AHEAD);
            });
            h.runAfterDelay(at += (int) o[1], () -> { h.assertTrue(lost(z) >= 1.5, a.id + " did " + lost(z)); PowerServer.use(p, a.id, Side.RIGHT, false, p.getEyePosition().add(0, -0.4, 0), AHEAD); });
            at += 5;
        }
        h.runAfterDelay(at, h::succeed);
    }

    @GameTest(batch = "convergence", template = "empty", timeoutTicks = 200)
    public static void convergenceNeedsAllSeven(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.onEachTick(() -> PowerServer.tick(p));
        LivingEntity z = target(h, p, 3);
        var some = java.util.Arrays.copyOf(dev.herovr.cosmic.Core.values(), 6);
        wear(p, GearSlot.BACK, with(ModContent.ORBIT_MANTLE.toStack(), some));
        press(p, Side.RIGHT, Abilities.CONVERGENCE, true);
        h.runAfterDelay(76, () -> {
            press(p, Side.RIGHT, Abilities.CONVERGENCE, false);
            h.assertTrue(z.isAlive(), "six are enough?");
            wear(p, GearSlot.RIGHT_WRIST, with(ModContent.STORM_AXE.toStack(), dev.herovr.cosmic.Core.NOVA));
        });
        h.runAfterDelay(100, () -> press(p, Side.RIGHT, Abilities.CONVERGENCE, true));
        h.runAfterDelay(176, () -> {
            p.setHealth(20);
            press(p, Side.RIGHT, Abilities.CONVERGENCE, false);
            h.assertTrue(!z.isAlive() && p.getHealth() == 10, "nothing happened: " + z.getHealth() + ", " + p.getHealth());
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void axeFliesAndComesBack(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 3);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.STORM_AXE.toStack());
        press(p, Side.RIGHT, Abilities.AXE_THROW, true);
        press(p, Side.RIGHT, Abilities.AXE_THROW, false);
        h.assertTrue(lost(z) >= 1.5 && !Loadout.of(p).isOn(Abilities.AXE_THROW), "a click swings it");
        z.setHealth(z.getMaxHealth());
        h.runAfterDelay(17, () -> { z.setDeltaMovement(Vec3.ZERO); z.moveTo(p.getX(), p.getY(), p.getZ() + 3); });
        h.runAfterDelay(8, () -> press(p, Side.RIGHT, Abilities.AXE_THROW, true));
        h.runAfterDelay(18, () -> { press(p, Side.RIGHT, Abilities.AXE_THROW, false); h.assertTrue(Loadout.of(p).isOn(Abilities.AXE_THROW), "should be out"); });
        h.runAfterDelay(30, () -> { h.assertTrue(lost(z) >= 5, "went by: " + lost(z)); press(p, Side.RIGHT, Abilities.AXE_THROW, true); });
        h.runAfterDelay(110, () -> { h.assertFalse(Loadout.of(p).isOn(Abilities.AXE_THROW), "should be back"); h.succeed(); });
    }

    /** Harmless for fifteen seconds, then itself again, the same one. */
    @GameTest(batch = "morph", template = "empty", timeoutTicks = 400)
    public static void morphedOnesRemember(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 3);
        z.setHealth(11);
        wear(p, GearSlot.RIGHT_WRIST, with(ModContent.CORE_STAFF.toStack(), dev.herovr.cosmic.Core.MIRAGE));
        press(p, Side.RIGHT, Abilities.MIRAGE_MORPH, true);
        h.assertTrue(z.isRemoved(), "still a husk");
        h.runAfterDelay(310, () -> {
            var back = p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Husk.class, p.getBoundingBox().inflate(12), e -> e.getHealth() > 5 && e.getHealth() < 11.1); // it may have fallen a bit
            h.assertTrue(back.size() == 1, "came back: " + back.size() + ", there are " + p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(60), e -> true).stream().map(e -> e.getType().toShortString() + " " + e.getHealth() + " at " + e.position().subtract(p.position())).toList());
            h.succeed();
        });
    }

    /** A move is told from the others, and only taps wait for one. */
    @GameTest(template = "empty")
    public static void movesAreToldApart(GameTestHelper h) {
        Vec3 hand = new Vec3(0, 0, 1), head = new Vec3(0, -0.2, 1).normalize();
        var M = dev.herovr.vr.Motion.class;
        Object[][] all = {{dev.herovr.vr.Motion.PUNCH, new Vec3(0, 0, 0.14)}, {dev.herovr.vr.Motion.THROW, new Vec3(0, -0.05, 0.14)}, {dev.herovr.vr.Motion.SLAM, new Vec3(0, -0.14, 0.03)}, {dev.herovr.vr.Motion.RAISE, new Vec3(0.02, 0.14, 0)}, {dev.herovr.vr.Motion.PULL, new Vec3(0, 0.02, -0.14)}, {dev.herovr.vr.Motion.SWEEP, new Vec3(-0.14, 0.02, 0)}};
        for (Object[] o : all) for (var m : M.getEnumConstants()) {
            boolean should = m == o[0] || o[0] == dev.herovr.vr.Motion.PUNCH && m == dev.herovr.vr.Motion.THROW || o[0] == dev.herovr.vr.Motion.THROW && m == dev.herovr.vr.Motion.PUNCH;
            h.assertTrue(m.made((Vec3) o[1], hand, head) == should, o[0] + " taken for " + m + ": " + !should);
            h.assertFalse(m.made(((Vec3) o[1]).scale(0.3), hand, head), "too slow for " + m);
        }
        for (var e : dev.herovr.vr.Motion.all().entrySet()) h.assertTrue(e.getKey().kind == Ability.Kind.TAP || e.getKey() == Abilities.HAMMER_THROW, e.getKey().id + " isn't a tap");
        h.succeed();
    }

    @GameTest(batch = "stars", template = "empty", timeoutTicks = 100)
    public static void starsBringCores(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BACK, with(ModContent.ORBIT_MANTLE.toStack(), java.util.Arrays.copyOf(dev.herovr.cosmic.Core.values(), 6)));
        h.assertTrue(dev.herovr.ability.CoreAbilities.star(p, 9), "none came");
        h.runAfterDelay(70, () -> {
            var there = p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(24), i -> i.getItem().getItem() instanceof dev.herovr.cosmic.CoreItem);
            h.assertTrue(there.stream().anyMatch(i -> ((dev.herovr.cosmic.CoreItem) i.getItem().getItem()).core == dev.herovr.cosmic.Core.NOVA), "not the missing one");
            there.forEach(net.minecraft.world.entity.Entity::discard);
            for (var m : p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Stray.class, p.getBoundingBox().inflate(24))) m.discard();
            h.succeed();
        });
    }

    /** Lying there it's too heavy for most; whoever is worthy gets the armor with it, and their own things back afterwards. */
    @GameTest(batch = "hammer", template = "empty", timeoutTicks = 200)
    public static void onlyTheWorthyLiftIt(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.onEachTick(() -> dev.herovr.ability.Hammer.tick(p));
        wear(p, GearSlot.RIGHT_WRIST, ModContent.WEB_SHOOTER.toStack());
        wear(p, GearSlot.SUIT, ModContent.SUIT.toStack());
        var e = dev.herovr.ability.Hammer.layDown(p.serverLevel(), p.position().add(0, 0.5, 1), ModContent.MJOLNIR.toStack());
        h.runAfterDelay(12, () -> {
            e.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            h.assertTrue(!e.isRemoved() && dev.herovr.ability.Hammer.side(p) == null, "anyone can take it?");
            p.addTag("worthy");
            e.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
            Loadout l = Loadout.of(p);
            h.assertTrue(e.isRemoved() && l.own(GearSlot.RIGHT_WRIST).is(ModContent.MJOLNIR.get()) && l.own(GearSlot.SUIT).is(ModContent.THUNDER_ARMOR.get()), "lifted, with armor");
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(Loadout.of(p).armored() && p.getArmorValue() >= 18, "armor is on: " + p.getArmorValue());
            press(p, Side.RIGHT, Abilities.HAMMER_TUCK, true);
        });
        h.runAfterDelay(64, () -> { h.assertTrue(!Loadout.of(p).armored() && Loadout.of(p).isOn(Abilities.HAMMER_TUCK), "tucked away"); press(p, Side.RIGHT, Abilities.HAMMER_TUCK, true); });
        h.runAfterDelay(110, () -> { h.assertTrue(Loadout.of(p).armored(), "and out again"); p.removeTag("worthy"); });
        h.runAfterDelay(150, () -> {
            Loadout l = Loadout.of(p);
            h.assertTrue(l.own(GearSlot.RIGHT_WRIST).is(ModContent.WEB_SHOOTER.get()) && l.own(GearSlot.SUIT).is(ModContent.SUIT.get()), "own things back: " + l.gear());
            var there = p.level().getEntitiesOfClass(dev.herovr.entity.MjolnirEntity.class, p.getBoundingBox().inflate(8));
            h.assertTrue(there.size() == 1 && there.getFirst().real(), "it lies there: " + there.size());
            there.forEach(net.minecraft.world.entity.Entity::discard);
            h.succeed();
        });
    }

    @GameTest(batch = "hammer_call", template = "empty", timeoutTicks = 400)
    public static void hammerComesAndFlies(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.onEachTick(() -> { dev.herovr.ability.Hammer.tick(p); PowerServer.tick(p); });
        dev.herovr.norse.HammerWorld.of(p.server).holder = null;
        dev.herovr.ability.Hammer.summon(p, Side.RIGHT, false);
        h.assertTrue(p.level().getEntitiesOfClass(dev.herovr.entity.MjolnirEntity.class, p.getBoundingBox().inflate(90)).isEmpty(), "comes to anyone?");
        p.addTag("worthy");
        h.runAfterDelay(15, () -> dev.herovr.ability.Hammer.summon(p, Side.RIGHT, false));
        h.runAfterDelay(80, () -> h.assertTrue(dev.herovr.ability.Hammer.side(p) == Side.RIGHT, "didn't come"));
        LivingEntity[] z = new LivingEntity[1];
        h.runAfterDelay(120, () -> {
            z[0] = target(h, p, 4);
            z[0].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
            z[0].setHealth(60);
            // thrown by hand, and a bit off: it finds its way
            StrengthAbilities.gesture(p, 7, Side.RIGHT, p.getEyePosition().add(0, -0.4, 0), new Vec3(0.2, 0.1, 1), 1);
            h.assertTrue(Loadout.of(p).isOn(Abilities.HAMMER_THROW), "should be out");
        });
        h.runAfterDelay(150, () -> {
            h.assertTrue(lost(z[0]) >= 12, "missed: " + lost(z[0]));
            h.assertTrue(Loadout.of(p).isOn(Abilities.HAMMER_THROW), "waits for the hand that threw it");
            StrengthAbilities.gesture(p, 6, Side.RIGHT, p.getEyePosition().add(0, -0.4, 0), AHEAD, 1);
        });
        h.runAfterDelay(190, () -> {
            h.assertFalse(Loadout.of(p).isOn(Abilities.HAMMER_THROW), "should be back");
            z[0].setHealth(60);
            z[0].setDeltaMovement(Vec3.ZERO);
            z[0].moveTo(p.getX(), p.getY(), p.getZ() + 4);
            press(p, Side.RIGHT, Abilities.HAMMER_THROW, true);
        });
        h.runAfterDelay(200, () -> press(p, Side.RIGHT, Abilities.HAMMER_THROW, false));
        h.runAfterDelay(260, () -> {
            h.assertTrue(lost(z[0]) >= 12 && Loadout.of(p).isOn(Abilities.HAMMER_THROW), "never back by itself: " + lost(z[0]));
            press(p, Side.RIGHT, Abilities.HAMMER_THROW, true); // calls it, wherever it has got to
            press(p, Side.RIGHT, Abilities.HAMMER_THROW, false);
        });
        h.runAfterDelay(340, () -> {
            h.assertFalse(Loadout.of(p).isOn(Abilities.HAMMER_THROW), "should come when called from far away");
            h.succeed();
        });
    }

    /** Thrown at the sky it's gone for good, until you want it. */
    @GameTest(batch = "axe_far", template = "empty", timeoutTicks = 600)
    public static void axeFliesForever(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.setXRot(-60);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.STORM_AXE.toStack());
        h.onEachTick(() -> PowerServer.tick(p));
        h.runAfterDelay(2, () -> press(p, Side.RIGHT, Abilities.AXE_THROW, true));
        h.runAfterDelay(14, () -> press(p, Side.RIGHT, Abilities.AXE_THROW, false));
        h.runAfterDelay(400, () -> {
            h.assertTrue(Loadout.of(p).isOn(Abilities.AXE_THROW), "came back by itself");
            press(p, Side.RIGHT, Abilities.AXE_THROW, true);
            press(p, Side.RIGHT, Abilities.AXE_THROW, false);
        });
        h.runAfterDelay(500, () -> { h.assertFalse(Loadout.of(p).isOn(Abilities.AXE_THROW), "should come from there"); h.succeed(); });
    }

    /** Every gadget has a tree, with a branch for what it does, and every step in it says what it is. */
    @GameTest(template = "empty")
    public static void everythingHasATree(GameTestHelper h) {
        var words = net.minecraft.locale.Language.getInstance();
        for (var i : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (!(i instanceof GearItem) || i == ModContent.SUIT.get()) continue; // what's in that suit has its own
            var t = dev.herovr.gear.Tree.of(i);
            h.assertTrue(t != null && t.nodes.size() >= 10, "no tree for " + i);
            java.util.List<String> has = new java.util.ArrayList<>();
            boolean more = true;
            while (more) { // everything you can have at once
                more = false;
                for (var n : t.nodes) if (t.open(has, n)) {
                    h.assertTrue(t.cost(n).cost().size() >= 2 && t.cost(n).cost().stream().allMatch(c -> c.getItems().length > 0 && !c.getItems()[0].is(net.minecraft.world.item.Items.AIR) && c.count() <= c.getItems()[0].getMaxStackSize()), i + " " + n.id() + " costs something odd");
                    has.add(n.id());
                    more = true;
                }
            }
            h.assertTrue(has.contains("mk3") && has.size() == t.nodes.stream().filter(n -> n.side() != 1).count(), "stuck in the tree of " + i + ": " + has);
        }
        for (var k : dev.herovr.gear.Perk.values()) h.assertTrue(words.has("perk.herovr." + k.key()) && words.has("perk.herovr." + k.key() + ".desc") && words.has("perk.herovr." + k.key() + ".desc2") == k.steps(), "no words for " + k);
        h.succeed();
    }

    /** Buying steps on the Upgrades page, and what they do. */
    @GameTest(batch = "upgrades", template = "empty", timeoutTicks = 100)
    public static void upgradesDoSomething(GameTestHelper h) {
        ServerPlayer p = player(h);
        ItemStack painted = ModContent.REPULSOR.toStack();
        painted.set(ModContent.COLORS.get(), new GearColors(1, 2, 3));
        wear(p, GearSlot.RIGHT_WRIST, painted);
        wear(p, GearSlot.LEFT_WRIST, ModContent.REPULSOR.toStack());
        p.getInventory().clearContent();
        var menu = new dev.herovr.bench.TreeMenu(1, p.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.NULL, -1);
        var t = dev.herovr.gear.Tree.of(ModContent.REPULSOR.get());
        int at = GearSlot.RIGHT_WRIST.ordinal() * dev.herovr.bench.TreeMenu.STEP;
        java.util.function.Predicate<String> buy = id -> { for (int i = 0; i < t.nodes.size(); i++) if (t.nodes.get(i).id().equals(id)) return menu.clickMenuButton(p, at + i); throw new IllegalArgumentException(id); };
        java.util.function.Consumer<String> give = id -> { for (var n : t.nodes) if (n.id().equals(id)) for (var c : t.cost(n).cost()) p.getInventory().add(c.getItems()[0].copyWithCount(c.count())); };
        java.util.function.Supplier<ItemStack> now = () -> Loadout.of(p).own(GearSlot.RIGHT_WRIST);
        h.assertFalse(buy.test("mk2"), "for nothing?");
        give.accept("mk2");
        give.accept("repulsor_blast/1");
        h.assertFalse(buy.test("repulsor_blast/1"), "Mk II comes first");
        h.assertTrue(buy.test("mk2") && buy.test("repulsor_blast/1") && p.getInventory().isEmpty(), "paid for both: " + now.get());
        h.assertTrue(dev.herovr.gear.Upgrades.mk(now.get()) == 2 && GearItem.colors(now.get()).main() == 1, "a Mk II in the same colors");
        for (String s : new String[]{"repulsor_blast/2", "repulsor_blast/3a"}) { give.accept(s); h.assertTrue(buy.test(s), s); }
        give.accept("repulsor_blast/3b");
        h.assertFalse(buy.test("repulsor_blast/3b"), "one or the other");
        p.getInventory().clearContent();
        // the same shot with either hand
        float[] did = new float[2];
        for (Side side : Side.values()) {
            LivingEntity z = target(h, p, 3);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(80);
            z.setHealth(80);
            press(p, side, Abilities.REPULSOR_BLAST, true);
            press(p, side, Abilities.REPULSOR_BLAST, false);
            did[side.ordinal()] = 80 - z.getHealth();
            z.discard();
        }
        h.assertTrue(did[0] > 0 && did[1] > did[0] * 1.5, "stronger: " + did[0] + " and " + did[1]);
        h.assertTrue(dev.herovr.gear.Upgrades.range(p, Abilities.REPULSOR_BLAST, Side.RIGHT) > 1.2 && dev.herovr.gear.Upgrades.range(p, Abilities.REPULSOR_BLAST, Side.LEFT) == 1, "only the upgraded hand");
        h.assertTrue(dev.herovr.gear.Upgrades.boost() == dev.herovr.gear.Upgrades.Boost.NONE, "forgot to switch it off");
        h.assertTrue(menu.clickMenuButton(p, at + dev.herovr.bench.TreeMenu.RESET) && !dev.herovr.gear.Upgrades.is(now.get()) && !p.getInventory().isEmpty(), "back to plain, with some of it back");
        h.succeed();
    }

    /** The perks: on whoever is hit, and on you. */
    @GameTest(batch = "perks", template = "empty", timeoutTicks = 100)
    public static void perksWork(GameTestHelper h) {
        ServerPlayer p = player(h);
        LivingEntity z = target(h, p, 3);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        z.setHealth(200);
        for (var k : dev.herovr.gear.Perk.values()) if (k.onHit()) dev.herovr.gear.Upgrades.run(new dev.herovr.gear.Upgrades.Boost(2, new float[dev.herovr.gear.Tree.Stat.values().length], java.util.Map.of(k, 2)), () -> dev.herovr.ability.Shock.hurt(p, z, 4));
        h.assertTrue(z.isOnFire() && z.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) && z.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) && z.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "they should have noticed: " + z.getActiveEffects());
        wear(p, GearSlot.BACK, dev.herovr.gear.Upgrades.with(ModContent.HOVERBOARD.toStack(), "mk2", "sig/1", "fit/1", "fit/2", "fit/3b"));
        h.onEachTick(() -> { p.tickCount++; PowerServer.tick(p); });
        h.runAfterDelay(30, () -> {
            h.assertTrue(p.getMaxHealth() == 22 && p.getArmorValue() == 2 && p.hasEffect(net.minecraft.world.effect.MobEffects.JUMP), "worn ones: " + p.getMaxHealth() + ", " + p.getArmorValue() + ", " + p.getActiveEffects());
            wear(p, GearSlot.BACK, ItemStack.EMPTY);
        });
        h.runAfterDelay(60, () -> { h.assertTrue(p.getMaxHealth() == 20 && p.getArmorValue() == 0, "and gone with it"); h.succeed(); });
    }

    /** With the setting off the hammer comes alone, and the armor when it's called. */
    @GameTest(batch = "hammer_alone", template = "empty", timeoutTicks = 200)
    public static void armorOnlyWhenWanted(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.addTag("worthy");
        h.onEachTick(() -> dev.herovr.ability.Hammer.tick(p));
        wear(p, GearSlot.SUIT, ModContent.SUIT.toStack());
        p.setData(ModContent.AUTO_ARMOR, false);
        dev.herovr.ability.Hammer.lift(p, ModContent.MJOLNIR.toStack(), Side.RIGHT);
        h.runAfterDelay(10, () -> {
            h.assertTrue(Loadout.of(p).own(GearSlot.SUIT).is(ModContent.SUIT.get()) && dev.herovr.ability.Hammer.side(p) == Side.RIGHT, "just the hammer: " + Loadout.of(p).gear());
            PowerServer.toggle(p, Abilities.THUNDER_CALL);
        });
        h.runAfterDelay(60, () -> { h.assertTrue(Loadout.of(p).armored(), "called"); PowerServer.toggle(p, Abilities.THUNDER_CALL); });
        h.runAfterDelay(70, () -> {
            h.assertTrue(Loadout.of(p).own(GearSlot.SUIT).is(ModContent.SUIT.get()), "own suit back");
            p.removeTag("worthy");
        });
        h.runAfterDelay(90, () -> {
            h.assertTrue(dev.herovr.ability.Hammer.side(p) == null && Loadout.of(p).own(GearSlot.SUIT).is(ModContent.SUIT.get()) && p.getData(ModContent.KEPT).isEmpty(), "all as before");
            p.level().getEntitiesOfClass(dev.herovr.entity.MjolnirEntity.class, p.getBoundingBox().inflate(8)).forEach(net.minecraft.world.entity.Entity::discard);
            h.succeed();
        });
    }

    /** Whoever is worthy can still use what's on their wrists: the hammer only comes to a free one. */
    @GameTest(batch = "hammer_wrists", template = "empty", timeoutTicks = 200)
    public static void hammerNeedsAFreeWrist(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.addTag("worthy");
        dev.herovr.norse.HammerWorld.of(p.server).holder = null;
        h.onEachTick(() -> { dev.herovr.ability.Hammer.tick(p); PowerServer.tick(p); });
        wear(p, GearSlot.RIGHT_WRIST, ModContent.WEB_SHOOTER.toStack());
        StrengthAbilities.gesture(p, 6, Side.RIGHT, p.getEyePosition(), AHEAD, 1);
        java.util.function.Supplier<Integer> coming = () -> p.level().getEntitiesOfClass(dev.herovr.entity.MjolnirEntity.class, p.getBoundingBox().inflate(90)).size();
        h.assertTrue(coming.get() == 0, "came to a hand with a web shooter");
        wear(p, GearSlot.LEFT_WRIST, ModContent.REPULSOR.toStack());
        h.runAfterDelay(20, () -> { dev.herovr.ability.Hammer.summon(p, Side.RIGHT, true); h.assertTrue(coming.get() == 0, "both are taken"); wear(p, GearSlot.LEFT_WRIST, ItemStack.EMPTY); });
        h.runAfterDelay(40, () -> dev.herovr.ability.Hammer.summon(p, Side.RIGHT, true));
        h.runAfterDelay(110, () -> {
            h.assertTrue(dev.herovr.ability.Hammer.side(p) == Side.LEFT && Loadout.of(p).own(GearSlot.RIGHT_WRIST).is(ModContent.WEB_SHOOTER.get()), "with the key it goes to the free one: " + Loadout.of(p).gear());
            h.succeed();
        });
    }

    @GameTest(batch = "bifrost", template = "empty", timeoutTicks = 200)
    public static void bifrostTakesYouThere(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BELT, ModContent.GJALLARHORN.toStack());
        for (int x = 2; x < 7; x++) for (int z = 9; z < 13; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        Vec3 goal = h.absoluteVec(new Vec3(4.5, 2, 11)), eye = p.getEyePosition(), from = p.position();
        var wolf = h.spawn(EntityType.WOLF, new BlockPos(5, 2, 2));
        wolf.setOwnerUUID(p.getUUID());
        wolf.setTame(true, false);
        wolf.setNoAi(true);
        PowerServer.use(p, Abilities.BIFROST.id, Side.RIGHT, true, eye, goal.subtract(eye).normalize());
        h.runAfterDelay(8, () -> h.assertTrue(wolf.position().distanceTo(from) < 3, "it takes a moment"));
        h.runAfterDelay(25, () -> {
            // (the player here is a fake one, and those can't be teleported; the dog shows where it goes)
            h.assertTrue(wolf.position().distanceTo(goal) < 1.6, "should be there, is " + wolf.position().subtract(goal));
            wolf.discard();
            h.assertTrue(p.getData(ModContent.BIFROST_FROM).isEmpty(), "only for going home");
            h.succeed();
        });
    }

    @GameTest(batch = "norse", template = "empty", timeoutTicks = 200)
    public static void ravensRingsAndRoad(GameTestHelper h) {
        ServerPlayer p = player(h);
        wear(p, GearSlot.BACK, ModContent.RAVEN_MANTLE.toStack());
        wear(p, GearSlot.RIGHT_WRIST, ModContent.DRAUPNIR.toStack());
        wear(p, GearSlot.BELT, ModContent.GJALLARHORN.toStack());
        h.onEachTick(() -> PowerServer.tick(p));
        LivingEntity z = target(h, p, 4);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        z.setHealth(100);
        press(p, Side.LEFT, Abilities.RAVEN_HARRY, true);
        h.runAfterDelay(60, () -> {
            h.assertTrue(lost(z) >= 8 && z.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "pecked: " + lost(z));
            z.setHealth(100);
            press(p, Side.RIGHT, Abilities.NINE_RINGS, true);
        });
        h.runAfterDelay(75, () -> {
            h.assertTrue(lost(z) >= 7, "rings: " + lost(z));
            press(p, Side.RIGHT, Abilities.HORN_CALL, true);
            h.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING) && p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "the horn");
            p.moveTo(p.getX(), p.getY() + 3, p.getZ());
            PowerServer.toggle(p, Abilities.RAINBOW_ROAD);
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.4, p.getZ())).is(ModContent.RAINBOW.get()), "a road");
            PowerServer.toggle(p, Abilities.RAINBOW_ROAD);
            dev.herovr.ability.NorseAbilities.drip(p);
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.GOLD_INGOT) == 8, "eight");
        });
        h.runAfterDelay(196, () -> { h.assertFalse(p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.4, p.getZ())).is(ModContent.RAINBOW.get()), "and gone again"); h.succeed(); });
    }

    private static void ground(GameTestHelper h) { for (int x = 1; x < 8; x++) for (int z = 1; z < 9; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }

    /** The remote's own thread and clock, so this takes as long as it takes. */
    private static void waitFor(java.util.function.BooleanSupplier done, java.util.function.Supplier<String> what) {
        for (int i = 0; i < 800 && !done.getAsBoolean(); i++) try { Thread.sleep(10); } catch (InterruptedException e) { throw new RuntimeException(e); }
        if (!done.getAsBoolean()) throw new net.minecraft.gametest.framework.GameTestAssertException("still not: " + what.get());
    }

    @GameTest(batch = "wii", template = "empty")
    public static void wiiRemoteIsReadRight(GameTestHelper h) {
        for (int kind = 0; kind < 3; kind++) { // Motion Plus; with a Nunchuk as well; a plain old one with a Nunchuk
            var f = new dev.herovr.client.wii.FakeRemote(null, "test", kind < 2, kind > 0);
            var r = new dev.herovr.client.wii.Remote(f).start();
            String k = "kind " + kind + ": ", kk = k;
            waitFor(r::ready, () -> kk + "ready");
            boolean plus = kind < 2;
            h.assertTrue(r.now().gyro() == plus || r.now().battery() < 0, k + "gyro");
            try { Thread.sleep(1500); } catch (InterruptedException ignored) {} // lies still, and learns what its gyro gets wrong
            h.assertTrue(Math.abs(r.now().yaw()) < 1.5 && Math.abs(r.now().pitch()) < 1.5, k + "at rest " + r);
            f.yaw = plus ? 30 : 0; f.pitch = 20;
            waitFor(() -> Math.abs(r.now().yaw() - f.yaw) < 2.5 && Math.abs(r.now().pitch() - 20) < 2.5, () -> kk + "right and up " + r);
            f.yaw = plus ? -25 : 0; f.pitch = -30; f.roll = 40;
            waitFor(() -> Math.abs(r.now().yaw() - f.yaw) < 5 && Math.abs(r.now().pitch() + 30) < 3 && Math.abs(r.now().roll() - 40) < 12, () -> kk + "left, down and tilted " + r);
            try { Thread.sleep(400); } catch (InterruptedException ignored) {}
            HeroVR.LOG.info("wii {}-25 -30 40 reads as {}", k, r.now());
            f.yaw = f.pitch = f.roll = 0;
            f.buttons = dev.herovr.client.wii.Remote.A | dev.herovr.client.wii.Remote.PLUS | (kind > 0 ? dev.herovr.client.wii.Remote.Z : 0);
            waitFor(() -> r.now().buttons() == f.buttons, () -> kk + "buttons " + r);
            h.assertTrue((r.pressed() & f.buttons) == f.buttons && r.pressed() == 0, k + "each press once");
            if (kind > 0) {
                f.sticks = 0x80E0; // forwards
                waitFor(() -> r.now().nunchuk() && r.now().stickY() > 0.9 && Math.abs(r.now().stickX()) < 0.1, () -> kk + "stick " + r);
            }
            waitFor(() -> Math.abs(r.now().pitch()) < 2, () -> kk + "level again " + r);
            f.push = 2.5;
            waitFor(() -> r.now().ahead() > 1.8 && Math.abs(r.now().up()) < 0.8, () -> kk + "a punch " + r);
            f.push = 0;
            waitFor(() -> Math.abs(r.now().ahead()) < 0.3, () -> kk + "and it's over " + r);
            if (plus) {
                double[] down = {0};
                f.pitch = 60;
                waitFor(() -> r.now().pitch() > 55, () -> kk + "arm up");
                f.speed = 600; f.pitch = -40;
                waitFor(() -> { down[0] = Math.min(down[0], r.now().up()); return r.now().pitch() < -36; }, () -> kk + "arm down");
                h.assertTrue(down[0] < -1.9, k + "a slam: " + down[0]);
            }
            r.rumble(0.2f);
            waitFor(() -> f.rumbles > 0, () -> kk + "rumble");
            r.close();
            waitFor(() -> f.lights == 0, () -> kk + "lights out");
        }
        h.succeed();
    }

    private static void near(GameTestHelper h, dev.herovr.client.wii.Held r, String what, double lx, double ly, double rx, double ry, int buttons) {
        waitFor(() -> r.pad() != null && Math.abs(r.pad().lx() - lx) < 0.09 && Math.abs(r.pad().ly() - ly) < 0.09 && Math.abs(r.pad().rx() - rx) < 0.09 && Math.abs(r.pad().ry() - ry) < 0.09 && r.pad().buttons() == buttons, () -> what + " " + r.name() + " " + r.pad());
        h.assertTrue(!r.hand() && (r.pressed() & buttons) == buttons && r.pressed() == 0, what + ": each press once");
    }

    /** Wii U Pro and Classic Controller, Balance Board: things that call themselves a Wii Remote. */
    @GameTest(batch = "wii", template = "empty")
    public static void otherWiiThingsAreReadRight(GameTestHelper h) {
        for (int form = 1; form < 3; form++) {
            var f = new dev.herovr.client.wii.FakeRemote(null, "test", false, false, form);
            var r = new dev.herovr.client.wii.Remote(f).start();
            String k = form == 1 ? "Wii U Pro" : "Classic";
            waitFor(r::ready, () -> k + " ready");
            f.lx = 1; f.ly = 0.5; f.rx = -0.5; f.ry = -1; f.buttons = Held.SOUTH | Held.L1 | Held.UP | Held.R2 | Held.START;
            near(h, r, k, 1, 0.5, -0.5, -1, f.buttons);
            f.lx = f.ly = f.rx = f.ry = 0; f.buttons = Held.EAST | Held.WEST | Held.NORTH | Held.R1 | Held.L2 | Held.SELECT | Held.DOWN | Held.LEFT | Held.RIGHT | (form == 1 ? Held.L3 | Held.R3 : 0);
            near(h, r, k, 0, 0, 0, 0, f.buttons);
            h.assertTrue(r.name().equals(form == 1 ? "wiiu_pro" : "classic"), "name " + r.name());
            r.close();
        }
        var f = new dev.herovr.client.wii.FakeRemote(null, "test", false, false, dev.herovr.client.wii.FakeRemote.BOARD);
        var r = new dev.herovr.client.wii.Remote(f).start();
        waitFor(r::ready, () -> "board ready");
        waitFor(() -> r.board() != null && !r.board().on(), () -> "nobody on it " + r);
        f.kilos = new double[]{17, 17, 17, 17};
        waitFor(() -> r.board().on() && Math.abs(r.board().kg() - 68) < 1 && r.board().x() == 0 && r.board().y() == 0, () -> "standing " + r);
        f.kilos = new double[]{29, 6, 28, 5};
        waitFor(() -> r.board().y() > 0.6 && r.board().x() == 0 && !r.board().jump(), () -> "leaning forwards " + r);
        f.kilos = new double[]{6, 6, 28, 28};
        waitFor(() -> r.board().x() < -0.6 && r.board().y() == 0, () -> "leaning left " + r);
        f.kilos = new double[4];
        waitFor(() -> r.board().jump() && r.board().on(), () -> "in the air " + r);
        waitFor(() -> !r.board().jump() && !r.board().on(), () -> "got off " + r);
        r.close();
        h.succeed();
    }

    /** Joy-Cons, Switch Pro, PlayStation 3, 4 and 5, GameCube: their real reports, and what they're told. */
    @GameTest(batch = "wii", template = "empty")
    public static void otherControllersAreReadRight(GameTestHelper h) {
        for (int product : new int[]{0x2006, 0x2007, 0x2009}) {
            var f = new FakePad();
            f.usb = product == 0x2009;
            boolean left = product == 0x2006, right = product == 0x2007;
            byte[] b = new byte[64], simple = new byte[12];
            simple[0] = 0x3F;
            f.report = simple;
            f.answer = q -> {
                if (q[0] == 1 && q[10] == 3 && q[11] == 0x30) f.report = b;
                if (q[0] != 1 || q[10] != 0x10) return null;
                byte[] a = new byte[64]; // its sticks: middle 2000, 1000 to each side
                a[0] = 0x21; a[13] = (byte) 0x90; a[14] = 0x10; a[15] = 0x3D; a[16] = 0x60; a[19] = 18;
                int[] v = {1000, 1000, 2000, 2000, 1000, 1000, 2000, 2000, 1000, 1000, 1000, 1000};
                for (int i = 0; i < 6; i++) { a[20 + i * 3] = (byte) v[i * 2]; a[21 + i * 3] = (byte) (v[i * 2] >> 8 | v[i * 2 + 1] << 4); a[22 + i * 3] = (byte) (v[i * 2 + 1] >> 4); }
                return a;
            };
            b[0] = 0x30; b[2] = (byte) 0x80;
            int[] st = {3000, 1500, 2000, 1000}; // left: right and half down; right: down
            for (int i = 0; i < 2; i++) { b[6 + i * 3] = (byte) st[i * 2]; b[7 + i * 3] = (byte) (st[i * 2] >> 8 | st[i * 2 + 1] << 4); b[8 + i * 3] = (byte) (st[i * 2 + 1] >> 4); }
            int up = right ? -4096 : 4096;
            for (int i = 0; i < 3; i++) FakePad.put(b, 13 + i * 12, 0, 0, up, 0, 0, 0);
            var r = f.as(0x057E, product).start();
            String k = "Switch " + Integer.toHexString(product);
            waitFor(r::ready, () -> k + " ready");
            h.assertTrue(f.told.stream().anyMatch(q -> q[0] == (byte) 0x80) == f.usb, k + ": greeting on a cable only");
            if (product == 0x2009) {
                b[3] = (byte) (4 | 0x80); b[4] = 2; b[5] = 2 | 0x40;
                near(h, r, k, 1, -0.5, 0, -1, Held.SOUTH | Held.R2 | Held.START | Held.UP | Held.L1);
            } else {
                h.assertTrue(r.hand() && r.made() == (left ? Side.LEFT : Side.RIGHT), k + ": its hand");
                if (left) b[5] = (byte) 0x80; else b[3] = (byte) 0x80;
                waitFor(() -> r.now().buttons() == dev.herovr.client.wii.Remote.B, () -> k + " trigger " + r.now());
                h.assertTrue(left ? r.now().stickX() > 0.95 && Math.abs(r.now().stickY() + 0.5) < 0.05 : r.now().stickX() == 0 && r.now().stickY() < -0.95, k + " stick " + r.now());
                try { Thread.sleep(700); } catch (InterruptedException ignored) {}
                double from = r.now().yaw(), high = r.now().pitch();
                h.assertTrue(Math.abs(high) < 2 && Math.abs(r.now().roll()) < 2, k + " level " + r.now());
                for (int i = 0; i < 3; i++) FakePad.put(b, 19 + i * 12, 0, 0, (right ? -1 : 1) * -1000); // 70 degrees a second to the right
                waitFor(() -> r.now().yaw() - from > 20, () -> k + " turns right " + r.now());
                for (int i = 0; i < 3; i++) FakePad.put(b, 13 + i * 12, 2900, 0, right ? -2900 : 2900, 0, 0, 0); // nose up: gravity comes from the front
                waitFor(() -> Math.abs(r.now().pitch() - 45) < 4, () -> k + " points up " + r.now());
            }
            r.rumble(0.2f);
            waitFor(() -> f.told.stream().anyMatch(q -> q[0] == 0x10 && q[3] == 0x48), () -> k + " rumble");
            r.close();
        }
        for (int kind = 0; kind < 4; kind++) {
            boolean five = kind > 1, air = kind % 2 == 1;
            var f = new FakePad();
            f.usb = !air;
            byte[] b = new byte[air ? 78 : 64];
            int o = air ? five ? 2 : 3 : 1, keys = o + (five ? 7 : 4), m = o + (five ? 15 : 12);
            b[0] = (byte) (air ? five ? 0x31 : 0x11 : 1);
            b[o] = (byte) 255; b[o + 1] = 64; b[o + 2] = 0; b[o + 3] = (byte) 128;
            b[keys] = (byte) (0x20 | 0x80 | 1); b[keys + 1] = 1 | 8 | 0x20;
            FakePad.put(b, m, 0, 0, 0, 0, 8192, 0);
            f.report = b;
            var r = f.as(0x054C, five ? 0x0CE6 : 0x09CC).start();
            String k = (five ? "PS5" : "PS4") + (air ? " Bluetooth" : " cable");
            waitFor(r::ready, () -> k + " ready");
            near(h, r, k, 1, 0.52, -1, 0, Held.SOUTH | Held.NORTH | Held.UP | Held.RIGHT | Held.L1 | Held.R2 | Held.START);
            try { Thread.sleep(700); } catch (InterruptedException ignored) {}
            r.turned();
            FakePad.put(b, m, 500, 0, 0); // lifting its front
            waitFor(() -> r.now().pitch() > 5, () -> k + " tilts up " + r.now());
            double[] t = r.turned();
            h.assertTrue(t[1] > 4 && Math.abs(t[0]) < 1, k + " aims up " + t[0] + " " + t[1]);
            FakePad.put(b, m, 0, -500, 0);
            r.turned();
            double from = r.now().yaw();
            waitFor(() -> r.now().yaw() - from > 8, () -> k + " turns right " + r.now());
            t = r.turned();
            h.assertTrue(t[0] > 5, k + " aims right " + t[0]);
            r.lights(1, 0x102030);
            r.rumble(0.2f);
            int light = air ? five ? 47 : 8 : five ? 45 : 6, motor = air ? five ? 5 : 6 : five ? 3 : 4;
            waitFor(() -> f.told.stream().anyMatch(q -> q[light] == 0x10 && q[light + 1] == 0x20 && q[light + 2] == 0x30), () -> k + " light");
            waitFor(() -> f.told.stream().anyMatch(q -> q[motor] == (byte) 150), () -> k + " rumble");
            r.close();
        }
        var g = new FakePad();
        byte[] c = new byte[37];
        c[0] = 0x21; c[10] = 0x10; // the second socket
        for (int i = 0; i < 4; i++) c[13 + i] = (byte) 128;
        c[17] = c[18] = 30;
        g.report = c;
        var cube = g.as(0x057E, 0x0337).start();
        waitFor(cube::ready, () -> "GameCube ready");
        try { Thread.sleep(60); } catch (InterruptedException ignored) {}
        c[11] = (byte) (1 | 0x80); c[12] = 1; c[13] = (byte) 213; c[16] = 43; c[18] = (byte) 200;
        near(h, cube, "GameCube", 1, 0, 0, -1, Held.SOUTH | Held.UP | Held.START | Held.R2);
        h.assertTrue(g.told.getFirst()[0] == 0x13, "GameCube greeting");
        cube.close();
        var t = new FakePad();
        byte[] d = new byte[49];
        d[0] = 1; d[2] = 8 | 16; d[3] = 2 | 64; d[6] = (byte) 128; d[7] = 0; d[8] = (byte) 255; d[9] = (byte) 128;
        t.report = d;
        var three = t.as(0x054C, 0x0268).start();
        near(h, three, "PS3", 0, 1, 1, 0, Held.START | Held.UP | Held.R2 | Held.SOUTH);
        h.assertTrue((t.told.getFirst()[0] & 255) == 0xF4, "PS3 greeting");
        three.close();
        h.succeed();
    }

    @GameTest(batch = "wii", template = "empty")
    public static void keyboardsLightUp(GameTestHelper h) throws Exception {
        dev.herovr.client.rgb.LightsCheck.run();
        h.succeed();
    }

    @GameTest(batch = "bones", template = "empty", timeoutTicks = 420)
    public static void bonesHoldRaiseAndFly(GameTestHelper h) {
        ServerPlayer p = player(h);
        ground(h);
        suited(p, ModContent.BONE_SUIT.toStack());
        h.onEachTick(() -> PowerServer.tick(p));
        LivingEntity z = target(h, p, 4);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        z.setHealth(100);
        double floor = z.getY();
        h.runAfterDelay(2, () -> press(p, Side.RIGHT, Abilities.GRAVE_GRIP, true));
        h.runAfterDelay(45, () -> h.assertTrue(z.getY() < floor - 0.9 && lost(z) >= 8, "dragged down: " + (z.getY() - floor) + ", lost " + lost(z)));
        h.runAfterDelay(80, () -> { h.assertTrue(Math.abs(z.getY() - floor) < 0.1, "let go again: " + (z.getY() - floor)); z.setHealth(100); });
        double[] armor = new double[1];
        h.runAfterDelay(90, () -> {
            armor[0] = p.getArmorValue();
            press(p, Side.RIGHT, Abilities.BONE_THROW, true);
            h.assertTrue(p.getData(ModContent.BONES_OUT) != 0 && p.getArmorValue() < armor[0] && p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "a piece is missing");
        });
        h.runAfterDelay(100, () -> h.assertTrue(lost(z) >= 14, "it hit hard: " + lost(z)));
        h.runAfterDelay(225, () -> {
            h.assertTrue(p.getData(ModContent.BONES_OUT) == 0 && p.getArmorValue() == armor[0], "and it's back: " + p.getArmorValue());
            PowerServer.toggle(p, Abilities.OSSUARY);
            press(p, Side.RIGHT, Abilities.RAISE_DEAD, true);
        });
        h.runAfterDelay(275, () -> {
            h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "heavy");
            var dead = p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Skeleton.class, p.getBoundingBox().inflate(8));
            h.assertTrue(dead.size() == 3 && dead.stream().allMatch(s -> !s.isInvulnerable() && s.getY() > floor - 0.1 && dev.herovr.ability.Infected.allied(s, p)), "three of them, up here: " + dead);
            press(p, Side.RIGHT, Abilities.BONE_THROW, true);
            Loadout.set(p, Loadout.of(p).withOn(Abilities.SUIT_UP, false));
        });
        h.runAfterDelay(280, () -> {
            h.assertTrue(p.getData(ModContent.BONES_OUT) == 0 && p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).getValue() == 0, "nothing left behind: " + p.getArmorValue());
            PowerServer.forget(p);
            h.assertTrue(p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Skeleton.class, p.getBoundingBox().inflate(8)).isEmpty(), "back to rest");
            h.succeed();
        });
    }

    private static java.util.List<dev.herovr.entity.Bouncer> bouncers(ServerPlayer p) { return p.serverLevel().getEntitiesOfClass(dev.herovr.entity.Bouncer.class, p.getBoundingBox().inflate(30), b -> b.getOwner() == p); }

    @GameTest(batch = "leaper", template = "empty", timeoutTicks = 300)
    public static void leapersThrowAndHop(GameTestHelper h) {
        ServerPlayer p = player(h);
        ground(h);
        wear(p, GearSlot.RIGHT_WRIST, ModContent.BOUNCE_GLOVE.toStack());
        wear(p, GearSlot.HEAD, ModContent.PINWHEEL_CAP.toStack());
        wear(p, GearSlot.BELT, ModContent.JUMPER_BELT.toStack());
        h.onEachTick(() -> { dev.herovr.ability.SetPowers.tick(p); PowerServer.tick(p); });
        LivingEntity z = target(h, p, 5);
        z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        z.setHealth(200);
        PowerServer.use(p, Abilities.BOUNCE_FIRE.id, Side.RIGHT, true, p.getEyePosition(), new Vec3(0, -0.6, 0.8));
        double[] low = {99}, high = {0};
        for (int t = 1; t < 14; t++) h.runAfterDelay(t, () -> bouncers(p).forEach(b -> { low[0] = Math.min(low[0], b.getY() - p.getY()); if (low[0] < 0.2) high[0] = Math.max(high[0], b.getY() - p.getY()); }));
        h.runAfterDelay(25, () -> {
            h.assertTrue(lost(z) >= 4 && z.isOnFire(), "burnt: " + lost(z));
            h.assertTrue(bouncers(p).isEmpty(), "it's gone");
            z.clearFire(); z.setHealth(200); z.setDeltaMovement(Vec3.ZERO); z.moveTo(p.getX(), p.getY(), p.getZ() + 4);
            for (int x = 3; x < 6; x++) h.setBlock(new BlockPos(x, 2, 8), Blocks.STONE);
            press(p, Side.RIGHT, Abilities.SPIN_DISC, true);
        });
        h.runAfterDelay(34, () -> h.assertTrue(lost(z) >= 5.5 && bouncers(p).size() == 1, "the disc hit and goes on: " + lost(z)));
        h.runAfterDelay(36, () -> h.assertTrue(bouncers(p).get(0).getDeltaMovement().z < -0.5, "back from the wall: " + bouncers(p).get(0).getDeltaMovement()));
        h.runAfterDelay(44, () -> { bouncers(p).forEach(net.minecraft.world.entity.Entity::discard); z.setHealth(200); PowerServer.use(p, Abilities.CAP_TOSS.id, Side.RIGHT, true, p.getEyePosition(), new Vec3(0, 0.6, 0.8)); });
        h.runAfterDelay(66, () -> h.assertTrue(Loadout.of(p).isOn(Abilities.CAP_TOSS) && bouncers(p).size() == 1 && bouncers(p).get(0).getDeltaMovement().length() < 0.01, "the cap hangs there"));
        h.runAfterDelay(150, () -> h.assertTrue(!Loadout.of(p).isOn(Abilities.CAP_TOSS) && bouncers(p).isEmpty(), "and is back"));
        // onto its head
        h.runAfterDelay(155, () -> { PowerServer.toggle(p, Abilities.JUMP_CHAIN); p.setOnGround(false); z.setHealth(200); z.moveTo(p.getX(), h.absoluteVec(new Vec3(0, 2, 0)).y, p.getZ()); p.moveTo(p.getX(), z.getY() + 3.4, p.getZ()); });
        for (int t = 0; t < 3; t++) h.runAfterDelay(156 + t, () -> { p.setOnGround(false); p.moveTo(p.getX(), p.getY() - 0.5, p.getZ()); });
        h.runAfterDelay(161, () -> { h.assertTrue(lost(z) >= 4 && p.getDeltaMovement().y > 0.5, "stomped: " + lost(z) + " " + p.getDeltaMovement()); PowerServer.toggle(p, Abilities.JUMP_CHAIN); });
        // big, then untouchable
        h.runAfterDelay(165, () -> { z.moveTo(z.getX(), z.getY(), z.getZ() + 6); z.setHealth(200); p.moveTo(p.getX(), h.absoluteVec(new Vec3(0, 2, 0)).y, p.getZ()); p.setOnGround(true); PowerServer.toggle(p, Abilities.RAINBOW_RUSH); });
        h.runAfterDelay(167, () -> {
            float was = p.getHealth();
            p.hurt(p.damageSources().mobAttack(z), 8);
            h.assertTrue(p.getHealth() == was, "nothing hurts");
            z.moveTo(p.getX() + 0.6, p.getY(), p.getZ());
        });
        h.runAfterDelay(171, () -> {
            h.assertTrue(lost(z) >= 7, "touching is enough: " + lost(z));
            PowerServer.toggle(p, Abilities.RAINBOW_RUSH);
            float was = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(z), 2);
            h.assertTrue(p.getHealth() < was || p.isInvulnerableTo(p.damageSources().mobAttack(z)), "over");
            PowerServer.toggle(p, Abilities.GIANT_RUSH);
        });
        h.runAfterDelay(195, () -> { h.assertTrue(p.getScale() > 3 || !Loadout.of(p).isOn(Abilities.GIANT_RUSH), "big: " + p.getScale()); if (Loadout.of(p).isOn(Abilities.GIANT_RUSH)) PowerServer.toggle(p, Abilities.GIANT_RUSH); });
        h.runAfterDelay(215, () -> {
            h.assertTrue(p.getScale() == 1, "and small again: " + p.getScale());
            dev.herovr.ability.LeaperAbilities.beaten(z, p);
            var coins = p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, z.getBoundingBox().inflate(4), i -> i.getItem().is(ModContent.HERO_COIN.get()));
            h.assertTrue(coins.size() >= 3, "coins: " + coins.size());
            coins.forEach(net.minecraft.world.entity.Entity::discard);
            ItemStack c = ModContent.HERO_COIN.toStack(4);
            p.setHealth(5);
            float meter = dev.herovr.ability.HeroMeter.value(p);
            c.inventoryTick(p.level(), p, 0, false);
            h.assertTrue(c.isEmpty() && p.getHealth() == 9 && dev.herovr.ability.HeroMeter.value(p) > meter, "spent: " + p.getHealth());
            h.assertTrue(high[0] > 0.3, "the fire hopped: " + low[0] + " to " + high[0]);
            h.succeed();
        });
    }

    @GameTest(batch = "clouds", template = "empty", timeoutTicks = 300)
    public static void cloudsAndPrizes(GameTestHelper h) {
        ServerPlayer p = player(h);
        ground(h);
        wear(p, GearSlot.BACK, ModContent.CLOUD_PACK.toStack());
        h.onEachTick(() -> { dev.herovr.ability.SetPowers.tick(p); PowerServer.tick(p); });
        double floor = p.getY();
        p.moveTo(p.getX(), floor + 2.3, p.getZ());
        p.setOnGround(false);
        press(p, Side.RIGHT, Abilities.CLOUD_STEP, true);
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - 1, p.getZ());
        h.assertTrue(p.level().getBlockState(under).is(ModContent.CLOUD.get()) && p.level().getBlockState(under.east().north()).is(ModContent.CLOUD.get()), "a cloud under you");
        h.runAfterDelay(170, () -> h.assertTrue(p.level().getBlockState(under).isAir(), "gone again"));
        h.runAfterDelay(172, () -> {
            p.moveTo(p.getX(), floor, p.getZ());
            press(p, Side.RIGHT, Abilities.PRIZE_BOX, true);
        });
        h.runAfterDelay(174, () -> {
            BlockPos box = BlockPos.containing(p.getX(), floor + 3.05, p.getZ() + 1.3);
            h.assertTrue(p.level().getBlockState(box).is(ModContent.PRIZE_BOX.get()), "a box");
            p.moveTo(box.getX() + 0.5, box.getY() - 1.8, box.getZ() + 0.5); // head against it
            p.setOnGround(false);
        });
        h.runAfterDelay(176, () -> h.assertTrue(p.level().getBlockState(BlockPos.containing(p.getX(), floor + 3.05, p.getZ())).getValue(dev.herovr.ability.PrizeBox.LEFT) == 2, "one out"));
        h.runAfterDelay(200, () -> {
            h.assertTrue(p.level().getBlockState(BlockPos.containing(p.getX(), floor + 3.05, p.getZ())).isAir(), "three and it's empty");
            p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(8), e -> e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof net.minecraft.world.entity.animal.Chicken).forEach(net.minecraft.world.entity.Entity::discard);
            h.succeed();
        });
    }

    @GameTest(batch = "light", template = "empty", timeoutTicks = 200)
    public static void lightDoesAsItsTold(GameTestHelper h) {
        ServerPlayer p = player(h);
        ground(h);
        wear(p, GearSlot.HEAD, ModContent.PRISM_HALO.toStack());
        h.onEachTick(() -> PowerServer.tick(p));
        LivingEntity z = target(h, p, 4);
        z.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 400));
        press(p, Side.RIGHT, Abilities.DAZZLE, true);
        h.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "blind");
        press(p, Side.RIGHT, Abilities.REVEAL, true);
        h.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING) && !z.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "seen");
        Vec3 eye = p.getEyePosition();
        BlockPos spot = BlockPos.containing(eye.add(2, -1.2, 0));
        PowerServer.use(p, Abilities.HANG_LIGHT.id, Side.LEFT, true, eye, new Vec3(0.6, -0.8, 0));
        var hung = java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(spot.offset(-3, -2, -2), spot.offset(3, 2, 2)).spliterator(), false).filter(b -> p.level().getBlockState(b).is(ModContent.LUMEN.get())).map(BlockPos::immutable).toList();
        h.assertTrue(hung.size() == 1 && p.level().getBlockState(hung.get(0)).getLightEmission() == 15, "one light: " + hung);
        PowerServer.toggle(p, Abilities.BEND_LIGHT);
        h.runAfterDelay(20, () -> {
            h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "gone");
            PowerServer.toggle(p, Abilities.BEND_LIGHT);
            h.assertFalse(p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "here again");
            PowerServer.toggle(p, Abilities.FOLLOW_LIGHTS);
        });
        h.runAfterDelay(30, () -> { h.assertTrue(p.level().getBlockState(BlockPos.containing(eye)).is(ModContent.LUMEN.get()), "it shines"); PowerServer.toggle(p, Abilities.FOLLOW_LIGHTS); });
        h.runAfterDelay(70, () -> {
            h.assertFalse(p.level().getBlockState(BlockPos.containing(eye)).is(ModContent.LUMEN.get()), "and leaves nothing behind");
            h.assertTrue(p.level().getBlockState(hung.get(0)).is(ModContent.LUMEN.get()), "the hung one stays");
            p.level().removeBlock(hung.get(0), false);
            h.succeed();
        });
    }

    @GameTest(batch = "hallow", template = "empty", timeoutTicks = 100)
    public static void bonesBecomeGoats(GameTestHelper h) {
        ServerPlayer p = player(h);
        p.addTag("worthy");
        dev.herovr.ability.Hammer.lift(p, ModContent.MJOLNIR.toStack(), Side.RIGHT);
        p.setHealth(4);
        var bones = new net.minecraft.world.entity.item.ItemEntity(p.level(), p.getX() + 1, p.getY() + 0.2, p.getZ() + 1, new ItemStack(net.minecraft.world.item.Items.BONE, 5));
        p.level().addFreshEntity(bones);
        press(p, Side.RIGHT, Abilities.HALLOW, true);
        var goats = p.level().getEntitiesOfClass(net.minecraft.world.entity.animal.goat.Goat.class, p.getBoundingBox().inflate(9));
        h.assertTrue(goats.size() == 1 && bones.getItem().getCount() == 1 && p.getHealth() >= 13, goats.size() + " goats, " + bones.getItem() + ", health " + p.getHealth());
        goats.forEach(net.minecraft.world.entity.Entity::discard);
        bones.discard();
        h.succeed();
    }

    /** An arm held out straight, told from one that hangs, is bent, or points at the ground. */
    @GameTest(template = "empty")
    public static void armsHeldOutAreSeen(GameTestHelper h) {
        Vec3 head = new Vec3(0, 1.6, 0), look = new Vec3(0, -0.1, 1).normalize();
        h.assertTrue(dev.herovr.vr.Motion.reaching(head, look, new Vec3(-0.2, 1.4, 0.55), AHEAD, Side.RIGHT, 1), "out in front");
        h.assertTrue(dev.herovr.vr.Motion.reaching(head, look, new Vec3(-0.72, 1.4, 0.05), new Vec3(-1, 0, 0), Side.RIGHT, 1), "out to the side");
        h.assertTrue(dev.herovr.vr.Motion.reaching(head, look, new Vec3(0.2, 1.3, 0.55), AHEAD, Side.LEFT, 1), "the left one");
        h.assertTrue(dev.herovr.vr.Motion.atMouth(head, look, new Vec3(-0.05, 1.45, 0.16), 1) && !dev.herovr.vr.Motion.atMouth(head, look, new Vec3(-0.2, 1.3, 0.35), 1), "hand at the mouth");
        h.assertFalse(dev.herovr.vr.Motion.reaching(head, look, new Vec3(-0.2, 1.2, 0.3), AHEAD, Side.RIGHT, 1), "bent, like holding a sword");
        h.assertFalse(dev.herovr.vr.Motion.reaching(head, look, new Vec3(-0.2, 0.8, 0.1), new Vec3(0, -1, 0), Side.RIGHT, 1), "hanging down");
        h.assertFalse(dev.herovr.vr.Motion.reaching(head, look, new Vec3(-0.2, 1.4, 0.55), new Vec3(0, 1, 0), Side.RIGHT, 1), "pointing elsewhere");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 260)
    public static void titanIsBig(GameTestHelper h) {
        ServerPlayer p = player(h);
        double before = p.getScale(), hp = p.getMaxHealth();
        wear(p, GearSlot.SUIT, ModContent.TITAN_SUIT.toStack());
        h.setBlock(new BlockPos(4, 4, 2), Blocks.STONE);
        PowerServer.toggle(p, Abilities.SUIT_UP);
        h.assertTrue(mech(p).phase() == dev.herovr.suit.MechState.NONE, "no room under that");
        h.setBlock(new BlockPos(4, 4, 2), Blocks.AIR);
        PowerServer.toggle(p, Abilities.SUIT_UP);
        int up = dev.herovr.suit.MechMode.TITAN.total + 4;
        h.runAfterDelay(up, () -> {
            h.assertTrue(Loadout.of(p).armored() && p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) > before + 0.7 && p.getMaxHealth() == hp + 20, "big");
            p.setHealth(p.getMaxHealth());
            PowerServer.toggle(p, Abilities.SUIT_UP);
        });
        h.runAfterDelay(up + dev.herovr.suit.MechMode.TITAN.downTotal() + 4, () -> {
            h.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) == before && p.getHealth() == hp, "and yourself again");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void suitsHaveTheirWays(GameTestHelper h) {
        ServerPlayer p = player(h);
        var z = target(h, p, 2);
        for (var i : ModContent.ITEMS.getEntries()) if (i.get() instanceof dev.herovr.suit.MechItem m && m != ModContent.THUNDER_ARMOR.get()) {
            suited(p, new ItemStack(m));
            Loadout l = Loadout.of(p);
            h.assertTrue(l.armored() && m.abilities.size() >= 3 && l.item(GearSlot.LEFT_WRIST) != null, i.getId() + " is all there");
            for (Ability a : m.abilities) h.assertTrue(l.provides(a, Side.LEFT) && HeroTests.class.getResource("/assets/herovr/textures/ability/" + a.id.getPath() + ".png") != null, a.id + " in " + i.getId());
            h.assertTrue(SuitSkins.BUILT_IN.contains(m.plating().substring(7)), m.plating());
            wear(p, GearSlot.SUIT, ItemStack.EMPTY);
        }
        suited(p, ModContent.RONIN_SUIT.toStack());
        press(p, Side.RIGHT, Abilities.COUNTER, true);
        run(p, 1);
        // fake players can't be hurt, so only ask
        h.assertTrue(net.neoforged.neoforge.common.CommonHooks.onEntityIncomingDamage(p, new net.neoforged.neoforge.common.damagesource.DamageContainer(p.damageSources().mobAttack(z), 8)), "stopped");
        h.runAfterDelay(4, () -> { h.assertTrue(lost(z) > 3, "and paid back"); h.succeed(); });
    }
}
