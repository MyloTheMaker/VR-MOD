package dev.herovr.gear;

import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.bench.BenchMenu;
import dev.herovr.bench.BenchRecipe;
import dev.herovr.bench.HeroBenchBlock;
import dev.herovr.entity.FireBoltEntity;
import dev.herovr.entity.PowerShot;
import dev.herovr.entity.ShieldEntity;
import dev.herovr.entity.WebShotEntity;
import dev.herovr.suit.SuitData;
import dev.herovr.suit.SuitItem;
import dev.herovr.suit.SuitMenu;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** All the gear, and the registry entries behind it. A new gadget is one line in the "gear" block. */
public final class ModContent {
    private ModContent() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeroVR.ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HeroVR.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, HeroVR.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HeroVR.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HeroVR.ID);

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HeroVR.ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HeroVR.ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, HeroVR.ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, HeroVR.ID);

    /** The steps of its upgrade tree a gadget has (gear/Tree). */
    public static final Supplier<DataComponentType<java.util.List<String>>> UPGRADES = COMPONENTS.registerComponentType("upgrades", b ->
        b.persistent(com.mojang.serialization.Codec.STRING.listOf(0, 64)).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.stringUtf8(64).apply(net.minecraft.network.codec.ByteBufCodecs.list(64))));
    /** Recolored parts of a gadget. */
    public static final Supplier<DataComponentType<GearColors>> COLORS = COMPONENTS.registerComponentType("colors", b ->
        b.persistent(GearColors.CODEC).networkSynchronized(GearColors.STREAM_CODEC));

    // ---- gear: name, slot, its colors (main, trim, glow), abilities ----
    public static final DeferredItem<GearItem> WEB_SHOOTER = ITEMS.registerItem("web_shooter", p ->
        new GearItem(p, GearSlot.Type.WRIST, new GearColors(0x808A96, 0x2696A0, 0xF5F5FA), Abilities.WEB_SWING, Abilities.WEB_ZIP, Abilities.WEB_SHOT, Abilities.WEB_YANK));
    public static final DeferredItem<GearItem> REPULSOR = ITEMS.registerItem("repulsor_gauntlet", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.WRIST, new GearColors(0xBE7042, 0x808A96, 0x7FE9FF), Abilities.REPULSOR_BLAST, Abilities.REPULSOR_THRUST));
    public static final DeferredItem<GearItem> SHIELD = ITEMS.registerItem("ricochet_shield", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.WRIST, new GearColors(0x808A96, 0x2696A0, 0x70D678), Abilities.SHIELD_THROW, Abilities.SHIELD_CHARGE));
    public static final DeferredItem<GearItem> CLOAK = ITEMS.registerItem("levitation_cloak", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0x5C3A8C, 0x3A2460, 0xE8C43C), Abilities.LEVITATE, Abilities.CLOAK_SWEEP));
    public static final DeferredItem<GearItem> MASK = ITEMS.registerItem("sense_mask", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.HEAD, new GearColors(0x343A44, 0x808A96, 0xFFB83C), Abilities.HERO_VISION, Abilities.QUICK_DODGE));
    public static final DeferredItem<GearItem> SIZE_BELT = ITEMS.registerItem("size_belt", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0x343A44, 0x808A96, 0x96F0FF), Abilities.SHRINK, Abilities.GROW));
    public static final DeferredItem<GearItem> BRACERS = ITEMS.registerItem("strength_bracer", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.WRIST, new GearColors(0xAA783C, 0x5A3A26, 0xFF8C28), Abilities.POWER_PUNCH, Abilities.THUNDERCLAP));
    public static final DeferredItem<GearItem> GRAVITY_GLOVE = ITEMS.registerItem("gravity_glove", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x46506E, 0x96A0B4, 0xA06EFF), Abilities.TELEKINESIS, Abilities.FORCE_PUSH));
    public static final DeferredItem<GearItem> TOME = ITEMS.registerItem("spell_tome", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.TOME, new GearColors(0x78323C, 0xD6AA46, 0xBE78FF), Abilities.CAST, Abilities.READ_TOME));

    public static final DeferredItem<GearItem> UMBRAL_GAUNTLET = ITEMS.registerItem("umbral_gauntlet", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0x141218, 0x2C2636, 0x6A5A8C), Abilities.ENGULF, Abilities.RELEASE_SHADOWS, Abilities.SHADE_FORM));

    public static final DeferredItem<GearItem> FROST_GAUNTLET = ITEMS.registerItem("frost_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0xDCEBF5, 0x4A7FB5, 0x9DE6FF), Abilities.ICE_BEAM, Abilities.FROST_BURST, Abilities.FROST_PATH));
    public static final DeferredItem<GearItem> PHOTON_BRACER = ITEMS.registerItem("photon_bracer", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x3A3F4C, 0xC9CED8, 0x9BE8FF), Abilities.PHOTON_BLADE, Abilities.PHOTON_LANCE));
    public static final DeferredItem<GearItem> RIFT_BRACER = ITEMS.registerItem("rift_bracer", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0x3C2F2A, 0xC79A4B, 0xFF9C3C), Abilities.RIFT, Abilities.CLOSE_RIFTS));
    public static final DeferredItem<GearItem> CHRONO_GAUNTLET = ITEMS.registerItem("chrono_gauntlet", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0xB08A3E, 0x2B3A36, 0x7CF5C4), Abilities.TIME_LOCK, Abilities.REWIND));
    public static final DeferredItem<GearItem> JET_PACK = ITEMS.registerItem("jet_pack", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0xB8452F, 0x3B3F47, 0xFFC24A), Abilities.JET_FLIGHT, Abilities.AFTERBURNER));
    public static final DeferredItem<GearItem> MISSILE_RACK = ITEMS.registerItem("missile_rack", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0x4C5B45, 0x2A2E2A, 0xFF5040), Abilities.MISSILE_SWARM, Abilities.AUTO_TURRET));
    public static final DeferredItem<GearItem> HELPER_ARMS = ITEMS.registerItem("helper_arms", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BACK, new GearColors(0x8E99A6, 0x353B44, 0xFFB23C), Abilities.HELPER_ARMS, Abilities.GRAB_TOSS));
    public static final DeferredItem<GearItem> STORM_CAPE = ITEMS.registerItem("storm_cape", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BACK, new GearColors(0x5B6B80, 0x27303D, 0xD8ECFF), Abilities.UPDRAFT, Abilities.TEMPEST));
    public static final DeferredItem<GearItem> LASER_VISOR = ITEMS.registerItem("laser_visor", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0x2B3350, 0xD8B24A, 0xFF3A30), Abilities.LASER_EYES, Abilities.OPTIC_BLAST));
    public static final DeferredItem<GearItem> SPIRIT_GAUNTLET = ITEMS.registerItem("spirit_gauntlet", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0xE8743A, 0x2E4B9B, 0x6FC8FF), Abilities.SPIRIT_WAVE, Abilities.SPIRIT_FLURRY));
    public static final DeferredItem<GearItem> ELASTIC_GAUNTLET = ITEMS.registerItem("elastic_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0xE0506A, 0xF4E3C2, 0xFFD75A), Abilities.LONG_PUNCH, Abilities.SLINGSHOT));
    public static final DeferredItem<GearItem> BEAST_CLAWS = ITEMS.registerItem("beast_claws", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x4A3A30, 0x8B6A45, 0xF2F2F2), Abilities.CLAW_SLASH, Abilities.POUNCE));
    public static final DeferredItem<GearItem> NINJA_BRACER = ITEMS.registerItem("ninja_bracer", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x23262E, 0x9A2F3A, 0xC8D2DC), Abilities.THROWING_STARS, Abilities.SHADOW_CLONES));
    public static final DeferredItem<GearItem> LIGHT_RING = ITEMS.registerItem("light_ring", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0x1E3A34, 0xD9DEE2, 0x5CFF9A), Abilities.LIGHT_FIST, Abilities.LIGHT_DOME));
    public static final DeferredItem<GearItem> GRAPPLE_LAUNCHER = ITEMS.registerItem("grapple_launcher", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x3C414B, 0x20242B, 0xFFB040), Abilities.GRAPPLE, Abilities.STICKY_BOMB));
    /** Only thrown and shot, never held. */
    public static final DeferredItem<Item> SPIRIT_ORB = ITEMS.registerSimpleItem("spirit_orb"), THROWING_STAR = ITEMS.registerSimpleItem("throwing_star"), STICKY_BOMB = ITEMS.registerSimpleItem("sticky_bomb");
    public static final DeferredItem<GearItem> TACTICAL_VISOR = ITEMS.registerItem("tactical_visor", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.HEAD, new GearColors(0x2B313C, 0x8B97A6, 0x5AD8FF), Abilities.VISOR_HUD, Abilities.TARGET_SCAN));
    public static final DeferredItem<GearItem> HOLO_WATCH = ITEMS.registerItem("holo_watch", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x23272F, 0xC9A55A, 0x5AD8FF), Abilities.WAYPOINT, Abilities.RADAR, Abilities.HOLO_MAP));
    public static final DeferredItem<GearItem> DRONE_PACK = ITEMS.registerItem("drone_pack", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0xE3E7EC, 0x3A4250, 0xFF8A3A), Abilities.DRONE, Abilities.DRONE_STRIKE));
    public static final DeferredItem<GearItem> DRILL_GAUNTLET = ITEMS.registerItem("drill_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0xE0A02E, 0x3B3F47, 0xFFD36A), Abilities.DRILL, Abilities.ORE_SCAN));
    public static final DeferredItem<GearItem> SONIC_CANNON = ITEMS.registerItem("sonic_cannon", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x2A2438, 0x6E5AA8, 0xFF5AC8), Abilities.SONIC_WAVE, Abilities.BASS_DROP));
    public static final DeferredItem<GearItem> GRAVITY_BELT = ITEMS.registerItem("gravity_belt", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BELT, new GearColors(0x2B2440, 0xB9A7E8, 0xA06EFF), Abilities.LOW_GRAVITY, Abilities.GRAVITY_CRUSH));
    public static final DeferredItem<GearItem> ARROW_LAUNCHER = ITEMS.registerItem("arrow_launcher", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x3E5A3A, 0x7A5A38, 0xC8F06A), Abilities.BLAST_ARROW, Abilities.ARROW_RAIN));
    public static final DeferredItem<GearItem> HOVERBOARD = ITEMS.registerItem("hoverboard", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BACK, new GearColors(0xD8344A, 0xF0F0F0, 0x4AF0E0), Abilities.HOVERBOARD, Abilities.KICKFLIP));
    public static final DeferredItem<GearItem> MEDIC_BELT = ITEMS.registerItem("medic_belt", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0xF0F2F4, 0x2A9C6C, 0x7DFFB4), Abilities.HEAL_FIELD, Abilities.ADRENALINE));
    public static final DeferredItem<GearItem> HOLO_PROJECTOR = ITEMS.registerItem("holo_projector", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0x2E3A46, 0x9AAAB8, 0x5AD8FF), Abilities.DECOY, Abilities.FLASHBANG));
    public static final DeferredItem<GearItem> ENERGY_WHIP = ITEMS.registerItem("energy_whip", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x3A2620, 0x9C7A4A, 0xFF6A3A), Abilities.WHIP_CRACK, Abilities.WHIP_GRAB));
    public static final DeferredItem<GearItem> VENOM_GAUNTLET = ITEMS.registerItem("venom_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x2C3A2A, 0x5E7A3C, 0x8CFF3A), Abilities.VENOM_SPIT, Abilities.TOXIC_CLOUD));
    public static final DeferredItem<GearItem> CONSTRUCT_GAUNTLET = ITEMS.registerItem("construct_gauntlet", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0x2A3A4A, 0xC8D4DE, 0x7FE9FF), Abilities.LIGHT_BRIDGE, Abilities.LIGHT_HAMMER));
    public static final DeferredItem<GearItem> SIZE_BLASTER = ITEMS.registerItem("size_blaster", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0xC83A3A, 0x2A2E38, 0x6AB4FF), Abilities.SHRINK_RAY, Abilities.GROW_RAY));
    public static final DeferredItem<GearItem> MAGNET_GAUNTLET = ITEMS.registerItem("magnet_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x7A1E2E, 0x5A2E6A, 0xFF5A5A), Abilities.METAL_PULL, Abilities.SCRAP_SHOT));
    public static final DeferredItem<GearItem> VINE_BRACER = ITEMS.registerItem("vine_bracer", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x5A4028, 0x3E7A2A, 0xC8F06A), Abilities.VINE_SNARE, Abilities.THORN_WALL));
    public static final DeferredItem<GearItem> SAND_GAUNTLET = ITEMS.registerItem("sand_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0xC8A86A, 0x7A5A34, 0xFFE2A0), Abilities.SAND_BLAST, Abilities.SANDSTORM));
    public static final DeferredItem<GearItem> PSYCHIC_CROWN = ITEMS.registerItem("psychic_crown", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.HEAD, new GearColors(0x3A2A5A, 0xD8B45A, 0xFF6AE0), Abilities.MIND_BLAST, Abilities.MIND_CONTROL));
    // ---- from the old stories ----
    public static final DeferredItem<GearItem> MJOLNIR = ITEMS.registerItem("mjolnir", p ->
        new dev.herovr.norse.HammerItem(p.rarity(Rarity.EPIC).fireResistant(), new GearColors(0x7C8792, 0x6A4326, 0xBFE4FF), Abilities.HAMMER_THROW, Abilities.HAMMER_STRIKE, Abilities.HALLOW, Abilities.HAMMER_TUCK, Abilities.THUNDER_CALL));
    public static final DeferredItem<GearItem> MEGINGJORD = ITEMS.registerItem("megingjord", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0x5E3C22, 0xC9A24C, 0xFFD98A), Abilities.GODS_MIGHT, Abilities.GROUND_POUND));
    public static final DeferredItem<GearItem> JARNGREIPR = ITEMS.registerItem("jarngreipr", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x6B737C, 0x4A3222, 0xBFE4FF), Abilities.POWER_PUNCH, Abilities.THUNDERCLAP));
    public static final DeferredItem<GearItem> GJALLARHORN = ITEMS.registerItem("gjallarhorn", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BELT, new GearColors(0xE8D9B4, 0xC9A24C, 0x8CD8FF), Abilities.BIFROST, Abilities.HORN_CALL, Abilities.RAINBOW_ROAD));
    public static final DeferredItem<GearItem> RAVEN_MANTLE = ITEMS.registerItem("raven_mantle", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BACK, new GearColors(0x23262F, 0x8A949E, 0x9AD0FF), Abilities.RAVEN_SCOUT, Abilities.RAVEN_HARRY));
    public static final DeferredItem<GearItem> DRAUPNIR = ITEMS.registerItem("draupnir", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0xE8B23C, 0xB07A24, 0xFFE9A0), Abilities.NINE_RINGS, Abilities.RING_BIND));
    /** Only thrown. */
    public static final DeferredItem<Item> GOLD_RING = ITEMS.registerSimpleItem("gold_ring");
    /** What the rainbow road is made of. It has no item. */
    public static final DeferredBlock<dev.herovr.norse.RainbowBlock> RAINBOW = BLOCKS.registerBlock("rainbow", dev.herovr.norse.RainbowBlock::new,
        BlockBehaviour.Properties.of().strength(0.3f).sound(SoundType.AMETHYST).noOcclusion().noLootTable().lightLevel(s -> 11).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).isValidSpawn((s, l, at, t) -> false));
    /** Where the bridge took you home from. */
    public static final Supplier<AttachmentType<java.util.List<net.minecraft.core.GlobalPos>>> BIFROST_FROM = ATTACHMENTS.register("bifrost_from", () ->
        AttachmentType.<java.util.List<net.minecraft.core.GlobalPos>>builder(() -> java.util.List.of()).serialize(net.minecraft.core.GlobalPos.CODEC.listOf()).copyOnDeath().build());
    /** Comes with the hammer and goes with it. */
    public static final DeferredItem<dev.herovr.suit.MechItem> THUNDER_ARMOR = ITEMS.registerItem("thunder_armor", p ->
        new dev.herovr.norse.ThunderArmor(p.rarity(Rarity.EPIC).fireResistant(), new GearColors(0x8A949E, 0x54402C, 0xBFE4FF), Abilities.BATTLE_CRY, Abilities.GROUND_POUND));
    /** What the hammer and its armor took the place of: the suit, the left wrist, the right wrist. */
    public static final Supplier<AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>>> KEPT = ATTACHMENTS.register("kept", () ->
        AttachmentType.<java.util.List<net.minecraft.world.item.ItemStack>>builder(() -> java.util.List.of()).serialize(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.listOf()).copyOnDeath().build());

    /** Does the armor come by itself with the hammer? From everyone's own settings. */
    public static final Supplier<AttachmentType<Boolean>> AUTO_ARMOR = ATTACHMENTS.register("auto_armor", () ->
        AttachmentType.<Boolean>builder(() -> true).serialize(com.mojang.serialization.Codec.BOOL).copyOnDeath().build());

    // ---- star cores and what they go into ----
    public static final DeferredItem<GearItem> ORRERY_BRACER = ITEMS.registerItem("orrery_bracer", p ->
        new dev.herovr.cosmic.CoreDevice(p.rarity(Rarity.EPIC).fireResistant(), GearSlot.Type.WRIST, new GearColors(0x2A3048, 0xB88A4A, 0xBFD4FF), 3, Abilities.CORE_BOLT, Abilities.CONVERGENCE));
    public static final DeferredItem<GearItem> CORE_STAFF = ITEMS.registerItem("core_staff", p ->
        new dev.herovr.cosmic.CoreDevice(p.rarity(Rarity.EPIC).fireResistant(), GearSlot.Type.WRIST, new GearColors(0x3A2E48, 0xC8CCD8, 0xBFD4FF), 2, Abilities.STAFF_SLAM, Abilities.CONVERGENCE));
    public static final DeferredItem<GearItem> STAR_DIADEM = ITEMS.registerItem("star_diadem", p ->
        new dev.herovr.cosmic.CoreDevice(p.rarity(Rarity.EPIC).fireResistant(), GearSlot.Type.HEAD, new GearColors(0xC8CCD8, 0x2A3048, 0xBFD4FF), 2, Abilities.CORE_BOLT, Abilities.CONVERGENCE));
    public static final DeferredItem<GearItem> ORBIT_MANTLE = ITEMS.registerItem("orbit_mantle", p ->
        new dev.herovr.cosmic.CoreDevice(p.rarity(Rarity.EPIC).fireResistant(), GearSlot.Type.BACK, new GearColors(0x1C2036, 0xB88A4A, 0xBFD4FF), 7, Abilities.CORE_ORBIT, Abilities.CONVERGENCE));
    public static final DeferredItem<GearItem> STORM_AXE = ITEMS.registerItem("storm_axe", p ->
        new dev.herovr.cosmic.CoreDevice(p.rarity(Rarity.EPIC).fireResistant(), GearSlot.Type.WRIST, new GearColors(0x3E5A5E, 0xB4713C, 0x9AD0FF), 1, Abilities.AXE_THROW, Abilities.AXE_STRIKE, Abilities.AXE_RIDE));
    public static final Supplier<DataComponentType<java.util.List<dev.herovr.cosmic.Core>>> CORES = COMPONENTS.registerComponentType("cores", b ->
        b.persistent(dev.herovr.cosmic.Core.CODEC.listOf()).networkSynchronized(dev.herovr.cosmic.Core.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list(16))));
    public static final java.util.Map<dev.herovr.cosmic.Core, DeferredItem<dev.herovr.cosmic.CoreItem>> CORES_ITEMS = new java.util.EnumMap<>(dev.herovr.cosmic.Core.class);
    static {
        for (var c : dev.herovr.cosmic.Core.values()) CORES_ITEMS.put(c, ITEMS.registerItem(c.getSerializedName() + "_core", p -> new dev.herovr.cosmic.CoreItem(p.rarity(Rarity.EPIC).stacksTo(1).fireResistant(), c)));
    }
    public static final DeferredItem<dev.herovr.cosmic.StarCaller> STAR_CALLER = ITEMS.registerItem("star_caller", p -> new dev.herovr.cosmic.StarCaller(p.rarity(Rarity.RARE).stacksTo(16)));

    /** Stairs and bridges of light, gone after a while. */
    public static final DeferredBlock<dev.herovr.ability.HardLight> HARD_LIGHT = BLOCKS.registerBlock("hard_light", dev.herovr.ability.HardLight::new,
        BlockBehaviour.Properties.of().strength(0.3f).sound(SoundType.AMETHYST).noOcclusion().noLootTable().lightLevel(s -> 9).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).isValidSpawn((s, l, at, t) -> false));

    // ---- symbiotes ----
    public static final DeferredItem<dev.herovr.symbiote.SampleItem> SAMPLE = ITEMS.registerItem("symbiote_sample", p -> new dev.herovr.symbiote.SampleItem(p.rarity(Rarity.UNCOMMON).stacksTo(16)));
    public static final DeferredBlock<dev.herovr.symbiote.GooBlock> GOO = BLOCKS.registerBlock("symbiote_goo", dev.herovr.symbiote.GooBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.6f).sound(SoundType.SLIME_BLOCK).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> GOO_ITEM = ITEMS.registerSimpleBlockItem(GOO);

    /** Ice that melts by itself, from the Frost Gauntlet. It has no item. */
    public static final DeferredBlock<dev.herovr.ability.FrostBlock> FROST = BLOCKS.registerBlock("frost", dev.herovr.ability.FrostBlock::new,
        BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.ICE).friction(0.98f).strength(0.2f).sound(SoundType.GLASS).noOcclusion().noLootTable()
            .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).isValidSpawn((s, l, at, t) -> false));
    public static final DeferredItem<Item> MISSILE = ITEMS.registerSimpleItem("missile");

    // ---- sets: head, back or belt, wrist. Abilities are in ability/(set)Abilities ----
    public static final DeferredItem<GearItem> VOLT_GOGGLES = ITEMS.registerItem("volt_goggles", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0x282A32, 0xF6CE30, 0xFFE94A), Abilities.OVERCLOCK, Abilities.STATIC_GAZE).in(GearSet.VOLTAGE));
    public static final DeferredItem<GearItem> DYNAMO_BELT = ITEMS.registerItem("dynamo_belt", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0x282A32, 0xF6CE30, 0xFFE94A), Abilities.SUPER_SPEED, Abilities.DISCHARGE).in(GearSet.VOLTAGE));
    public static final DeferredItem<GearItem> SHOCK_GAUNTLET = ITEMS.registerItem("shock_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0xF6CE30, 0x282A32, 0xFFE94A), Abilities.CHAIN_LIGHTNING, Abilities.VOLT_DASH).in(GearSet.VOLTAGE));
    public static final DeferredItem<GearItem> EMBER_MASK = ITEMS.registerItem("ember_mask", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0x2E2628, 0x6A3A2A, 0xFF8C24), Abilities.FLAME_AURA, Abilities.FIRE_BREATH).in(GearSet.EMBER));
    public static final DeferredItem<GearItem> BLAZE_WINGS = ITEMS.registerItem("blaze_wings", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0x2E2628, 0xC8481C, 0xFFB03C), Abilities.BLAZE_GLIDE, Abilities.EMBER_FEATHERS).in(GearSet.EMBER));
    public static final DeferredItem<GearItem> FLAME_GAUNTLET = ITEMS.registerItem("flame_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x2E2628, 0x8A4A2C, 0xFF8C24), Abilities.FLAME_STREAM, Abilities.FLAME_NOVA).in(GearSet.EMBER));
    public static final DeferredItem<GearItem> TIDE_MASK = ITEMS.registerItem("tide_mask", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0x18808C, 0x103A54, 0x5CE0F0), Abilities.SONAR, Abilities.BUBBLE_TRAP).in(GearSet.RIPTIDE));
    public static final DeferredItem<GearItem> CURRENT_BELT = ITEMS.registerItem("current_belt", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0x103A54, 0x18808C, 0x5CE0F0), Abilities.TORRENT, Abilities.GEYSER).in(GearSet.RIPTIDE));
    public static final DeferredItem<GearItem> TIDE_GAUNTLET = ITEMS.registerItem("tide_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x18808C, 0xD6F4F0, 0x5CE0F0), Abilities.WATER_JET, Abilities.TIDAL_WAVE).in(GearSet.RIPTIDE));
    public static final DeferredItem<GearItem> DUSK_HOOD = ITEMS.registerItem("dusk_hood", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0x4A3068, 0x262432, 0xE2D6A0), Abilities.VANISH, Abilities.DREAD).in(GearSet.DUSK));
    public static final DeferredItem<GearItem> SHADOW_CAPE = ITEMS.registerItem("shadow_cape", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0x262432, 0x4A3068, 0xE2D6A0), Abilities.SHADOW_STEP, Abilities.SHADOW_BIND).in(GearSet.DUSK));
    public static final DeferredItem<GearItem> MOON_LAUNCHER = ITEMS.registerItem("moon_launcher", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x262432, 0x4A3068, 0xE2D6A0), Abilities.MOON_DISC, Abilities.SMOKE_BOMB).in(GearSet.DUSK));
    public static final DeferredItem<GearItem> BULWARK_HELM = ITEMS.registerItem("bulwark_helm", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0xDEE0DA, 0x5C7A46, 0x8CF0A8), Abilities.FORTIFY, Abilities.BATTLE_CRY).in(GearSet.BULWARK));
    public static final DeferredItem<GearItem> JUMP_PACK = ITEMS.registerItem("jump_pack", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0xDEE0DA, 0x5C7A46, 0x8CF0A8), Abilities.ROCKET_LEAP, Abilities.GROUND_POUND).in(GearSet.BULWARK));
    public static final DeferredItem<GearItem> BARRIER_GAUNTLET = ITEMS.registerItem("barrier_gauntlet", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0xDEE0DA, 0x5C7A46, 0x8CF0A8), Abilities.BARRIER, Abilities.FISSURE).in(GearSet.BULWARK));
    public static final DeferredItem<GearItem> STAR_CIRCLET = ITEMS.registerItem("star_circlet", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.HEAD, new GearColors(0xD6DEF0, 0x7042A4, 0xBFD4FF), Abilities.STARFALL, Abilities.HEALING_LIGHT).in(GearSet.STARDUST));
    public static final DeferredItem<GearItem> COMET_MANTLE = ITEMS.registerItem("comet_mantle", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.BACK, new GearColors(0x1C2054, 0xD6DEF0, 0xBFD4FF), Abilities.COMET_FLIGHT, Abilities.SUPERNOVA).in(GearSet.STARDUST));
    public static final DeferredItem<GearItem> NEBULA_GLOVE = ITEMS.registerItem("nebula_glove", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.WRIST, new GearColors(0x7042A4, 0xD6DEF0, 0xBFD4FF), Abilities.STAR_SHOT, Abilities.GRAVITY_WELL).in(GearSet.STARDUST));
    /** Only what a thrown one looks like; nobody gets to hold it. */
    public static final DeferredItem<Item> MOON_DISC = ITEMS.registerSimpleItem("moon_disc");

    /** What's merged into a super suit, its name and its skin. */
    public static final Supplier<DataComponentType<SuitData>> SUIT_DATA = COMPONENTS.registerComponentType("suit", b ->
        b.persistent(SuitData.CODEC).networkSynchronized(SuitData.STREAM_CODEC));
    public static final DeferredItem<SuitItem> SUIT = ITEMS.registerItem("super_suit", p -> new SuitItem(p.rarity(Rarity.EPIC)));
    public static final DeferredItem<dev.herovr.suit.MechItem> MECH_SENTRY = mech("mech_sentry", dev.herovr.suit.MechMode.SENTRY, 0xE8E4DA, 0xD9772B, 0x8CF0FF, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> MECH_CASE = mech("mech_case", dev.herovr.suit.MechMode.CASE, 0x2F7D5B, 0xC9B27A, 0xD6FF8C, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> MECH_PARTS = mech("mech_parts", dev.herovr.suit.MechMode.PARTS, 0x2B4C8C, 0xC4CCD6, 0xFFD36A, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> MECH_NANO = mech("mech_nano", dev.herovr.suit.MechMode.NANO, 0x24262E, 0x7A5AC8, 0xC9A0FF, Abilities.CHEST_BEAM);

    public static final DeferredItem<dev.herovr.suit.MechItem> SYMBIOTE_SUIT = mech("symbiote_suit", dev.herovr.suit.MechMode.SYMBIOTE, 0x12161A, 0x1F4A46, 0xB6FF5A, Abilities.TENDRILS, Abilities.DEVOUR);
    public static final DeferredItem<dev.herovr.suit.MechItem> TITAN_SUIT = mech("titan_suit", dev.herovr.suit.MechMode.TITAN, 0xE0A21E, 0x3A3F48, 0xFF7A3A, Abilities.PISTON_FIST, Abilities.TITAN_SLAM, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> PHANTOM_SUIT = mech("phantom_suit", dev.herovr.suit.MechMode.PHANTOM, 0x3C4654, 0x1C2129, 0x9FE8E0, Abilities.PHASE_STRIKE, Abilities.EMP_PULSE);
    public static final DeferredItem<dev.herovr.suit.MechItem> MAGMA_SUIT = mech("magma_suit", dev.herovr.suit.MechMode.MAGMA, 0x3A2A2A, 0x6A3A2A, 0xFF8A2A, Abilities.ERUPTION, Abilities.HEAT_WAVE);
    public static final DeferredItem<dev.herovr.suit.MechItem> STORM_SUIT = mech("storm_suit", dev.herovr.suit.MechMode.STORM, 0x4A5A78, 0xE8ECF4, 0x8CC8FF, Abilities.SKY_STRIKE, Abilities.BOLT_RIDE);
    public static final DeferredItem<dev.herovr.suit.MechItem> CRYSTAL_SUIT = mech("crystal_suit", dev.herovr.suit.MechMode.CRYSTAL, 0xC88CE8, 0x6A4A9A, 0xF4C8FF, Abilities.CRYSTAL_SPIKES, Abilities.CRYSTAL_PRISON);
    public static final DeferredItem<dev.herovr.suit.MechItem> WEAVER_SUIT = mech("weaver_suit", dev.herovr.suit.MechMode.WEAVER, 0x5A1E3A, 0x24202C, 0xFF6AA8, Abilities.LEG_FLURRY, Abilities.WEB_TRAP);
    public static final DeferredItem<dev.herovr.suit.MechItem> RONIN_SUIT = mech("ronin_suit", dev.herovr.suit.MechMode.RONIN, 0xB02A2E, 0x26242A, 0xFFD98A, Abilities.BLADE_STORM, Abilities.COUNTER);
    public static final DeferredItem<dev.herovr.suit.MechItem> ARSENAL_SUIT = mech("arsenal_suit", dev.herovr.suit.MechMode.ARSENAL, 0x5A6446, 0x2E3228, 0xFFB03A, Abilities.MINIGUN, Abilities.BARRAGE, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> SKYHAWK_SUIT = mech("skyhawk_suit", dev.herovr.suit.MechMode.SKYHAWK, 0xDCE4EC, 0x2A5AA8, 0x5AE0FF, Abilities.AIRSTRIKE, Abilities.SONIC_DASH, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> LEVIATHAN_SUIT = mech("leviathan_suit", dev.herovr.suit.MechMode.LEVIATHAN, 0x9A6A34, 0x24505A, 0x6AFFD8, Abilities.HARPOON, Abilities.DEPTH_CHARGE, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> EXCAVATOR_SUIT = mech("excavator_suit", dev.herovr.suit.MechMode.EXCAVATOR, 0xE8761E, 0x3E3E42, 0xFFE27A, Abilities.TUNNEL_BORE, Abilities.ROCK_BREAKER, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> RAILGUN_SUIT = mech("railgun_suit", dev.herovr.suit.MechMode.RAILGUN, 0x2C2F3A, 0xA8B4C4, 0xFF4A6A, Abilities.RAILGUN, Abilities.MAGNET_STORM, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> CLOCKWORK_SUIT = mech("clockwork_suit", dev.herovr.suit.MechMode.CLOCKWORK, 0xB08A3E, 0x5A3A26, 0xFFD27A, Abilities.STEAM_BURST, Abilities.STOP_CLOCK, Abilities.CHEST_BEAM);
    public static final DeferredItem<dev.herovr.suit.MechItem> RAMPAGE_SUIT = mech("rampage_symbiote", dev.herovr.suit.MechMode.RAMPAGE, 0x5A1C14, 0xE6D8BC, 0xFFA02E, Abilities.BLADE_ARMS, Abilities.SPIKE_BURST);
    public static final DeferredItem<dev.herovr.suit.MechItem> BLIGHT_SUIT = mech("blight_symbiote", dev.herovr.suit.MechMode.BLIGHT, 0x3E7A1E, 0x1C3A14, 0xD8FF5A, Abilities.ACID_SPIT, Abilities.CORRODE);
    public static final DeferredItem<dev.herovr.suit.MechItem> BRUTE_SUIT = mech("brute_symbiote", dev.herovr.suit.MechMode.BRUTE, 0x3A4A66, 0x1A2232, 0x8AD8FF, Abilities.HAMMER_ARMS, Abilities.GOO_SHIELD);
    public static final DeferredItem<dev.herovr.suit.MechItem> HIVE_SUIT = mech("hive_symbiote", dev.herovr.suit.MechMode.HIVE, 0x5A2A8A, 0x24123C, 0xFF9AF0, Abilities.INFECT, Abilities.CALL_SPAWN);
    public static final DeferredItem<dev.herovr.suit.MechItem> REMEDY_SUIT = mech("remedy_symbiote", dev.herovr.suit.MechMode.REMEDY, 0xE4E8E6, 0x9AA6A8, 0x7AE8FF, Abilities.CLEANSE, Abilities.PURGE);

    // ---- bones and light: ability/BoneAbilities, ability/LightAbilities ----
    public static final DeferredItem<dev.herovr.suit.MechItem> BONE_SUIT = mech("bone_suit", dev.herovr.suit.MechMode.BONES, 0xE6DEC4, 0x8E8264, 0x8CF0B4, Abilities.GRAVE_GRIP, Abilities.RAISE_DEAD, Abilities.BONE_THROW, Abilities.OSSUARY);
    /** Only thrown. */
    public static final DeferredItem<Item> BONE_SHARD = ITEMS.registerSimpleItem("bone_shard");
    /** Which pieces of the Bone Armor aren't on it right now: a bit for each MechMode.Piece. */
    public static final Supplier<AttachmentType<Integer>> BONES_OUT = ATTACHMENTS.register("bones_out", () ->
        AttachmentType.<Integer>builder(() -> 0).sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());
    public static final DeferredItem<GearItem> PRISM_HALO = ITEMS.registerItem("prism_halo", p ->
        new GearItem(p.rarity(Rarity.EPIC), GearSlot.Type.HEAD, new GearColors(0xF2F4F8, 0xD8B45A, 0xFFF2C0), Abilities.HANG_LIGHT, Abilities.DAZZLE, Abilities.FOLLOW_LIGHTS, Abilities.BEND_LIGHT, Abilities.REVEAL));
    /** Light in the air. It has no item. */
    public static final DeferredBlock<dev.herovr.ability.Lumen> LUMEN = BLOCKS.registerBlock("lumen", dev.herovr.ability.Lumen::new,
        BlockBehaviour.Properties.of().instabreak().sound(SoundType.AMETHYST).noOcclusion().noCollission().replaceable().noLootTable().lightLevel(s -> 15).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));

    // ---- jump and run: ability/LeaperAbilities ----
    public static final DeferredItem<GearItem> PINWHEEL_CAP = ITEMS.registerItem("pinwheel_cap", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.HEAD, new GearColors(0x2FA8A0, 0xF7E9C8, 0xFF9A2E), Abilities.CAP_TOSS, Abilities.WHIRL_UP).in(GearSet.LEAPER));
    public static final DeferredItem<GearItem> JUMPER_BELT = ITEMS.registerItem("jumper_belt", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, new GearColors(0x2FA8A0, 0xC9D2DC, 0xFF9A2E), Abilities.JUMP_CHAIN, Abilities.GIANT_RUSH, Abilities.RAINBOW_RUSH).in(GearSet.LEAPER));
    public static final DeferredItem<GearItem> BOUNCE_GLOVE = ITEMS.registerItem("bounce_glove", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.WRIST, new GearColors(0x2FA8A0, 0xF7E9C8, 0xFF9A2E), Abilities.BOUNCE_FIRE, Abilities.SPIN_DISC).in(GearSet.LEAPER));
    public static final DeferredItem<GearItem> CLOUD_PACK = ITEMS.registerItem("cloud_pack", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, new GearColors(0xF4F8FF, 0x5B7FB8, 0xBFE4FF), Abilities.CLOUD_STEP, Abilities.PRIZE_BOX));
    /** Only thrown. */
    public static final DeferredItem<Item> HOP_FLAME = ITEMS.registerSimpleItem("hop_flame");
    public static final DeferredItem<CoinItem> HERO_COIN = ITEMS.registerItem("hero_coin", CoinItem::new);
    public static final DeferredBlock<dev.herovr.ability.CloudBlock> CLOUD = BLOCKS.registerBlock("cloud", dev.herovr.ability.CloudBlock::new,
        BlockBehaviour.Properties.of().strength(0.2f).sound(SoundType.WOOL).noOcclusion().noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY).isValidSpawn((s, l, at, t) -> false).isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false));
    public static final DeferredBlock<dev.herovr.ability.PrizeBox> PRIZE_BOX = BLOCKS.registerBlock("prize_box", dev.herovr.ability.PrizeBox::new,
        BlockBehaviour.Properties.of().strength(-1, 3600000).sound(SoundType.WOOD).noLootTable().lightLevel(s -> 8).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).isValidSpawn((s, l, at, t) -> false));

    private static DeferredItem<dev.herovr.suit.MechItem> mech(String name, dev.herovr.suit.MechMode mode, int main, int trim, int glow, dev.herovr.ability.Ability... special) {
        return ITEMS.registerItem(name, p -> new dev.herovr.suit.MechItem(p.rarity(Rarity.EPIC).fireResistant(), mode, new GearColors(main, trim, glow), special));
    }

    public static final Supplier<MenuType<SuitMenu>> SUIT_MENU = MENUS.register("suits", () ->
        new MenuType<>((id, inv) -> new SuitMenu(id, inv, ContainerLevelAccess.NULL), FeatureFlags.VANILLA_SET));

    public static final DeferredBlock<HeroBenchBlock> BENCH = BLOCKS.registerBlock("heros_bench", HeroBenchBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 6));
    public static final DeferredItem<BlockItem> BENCH_ITEM = ITEMS.registerSimpleBlockItem(BENCH);

    // ---- the bench ----
    public static final Supplier<RecipeType<BenchRecipe>> BENCH_RECIPE = RECIPE_TYPES.register("hero_bench", () -> RecipeType.simple(HeroVR.id("hero_bench")));
    public static final Supplier<RecipeSerializer<BenchRecipe>> BENCH_SERIALIZER = RECIPE_SERIALIZERS.register("hero_bench", BenchRecipe.Serializer::new);
    public static final Supplier<MenuType<dev.herovr.bench.TreeMenu>> TREE_MENU = MENUS.register("upgrades", () ->
        new MenuType<>((id, inv) -> new dev.herovr.bench.TreeMenu(id, inv, ContainerLevelAccess.NULL, -1), FeatureFlags.VANILLA_SET));
    public static final Supplier<MenuType<BenchMenu>> BENCH_MENU = MENUS.register("hero_bench", () ->
        new MenuType<>((id, inv) -> new BenchMenu(id, inv, ContainerLevelAccess.NULL), FeatureFlags.VANILLA_SET));

    // ---- the rest ----
    public static final Supplier<AttachmentType<Loadout>> LOADOUT = ATTACHMENTS.register("loadout", () ->
        AttachmentType.builder(() -> Loadout.EMPTY).serialize(Loadout.CODEC).copyOnDeath().sync(Loadout.STREAM_CODEC).build());

    /** A mechanical suit going on or coming off. */
    public static final Supplier<AttachmentType<dev.herovr.suit.MechState>> MECH = ATTACHMENTS.register("mech", () ->
        AttachmentType.builder(() -> dev.herovr.suit.MechState.OFF).sync(dev.herovr.suit.MechState.CODEC).build());

    /** The sigils a player drew. Only they need to know. */
    public static final Supplier<AttachmentType<dev.herovr.magic.Sigils>> SIGILS = ATTACHMENTS.register("sigils", () ->
        AttachmentType.builder(() -> dev.herovr.magic.Sigils.EMPTY).serialize(dev.herovr.magic.Sigils.CODEC).copyOnDeath().sync((holder, to) -> holder == to, dev.herovr.magic.Sigils.STREAM_CODEC).build());

    /** On creatures with a symbiote, or under mind control. */
    public static final Supplier<AttachmentType<dev.herovr.ability.Infected>> INFECTED = ATTACHMENTS.register("infected", () ->
        AttachmentType.<dev.herovr.ability.Infected>builder(() -> new dev.herovr.ability.Infected(java.util.Optional.empty(), -1, 0)).serialize(dev.herovr.ability.Infected.CODEC).sync(dev.herovr.ability.Infected.STREAM_CODEC).build());

    /** How well a player and their symbiotes know each other, see Symbiotes.level. */
    public static final Supplier<AttachmentType<Integer>> BOND = ATTACHMENTS.register("bond", () ->
        AttachmentType.<Integer>builder(() -> 0).serialize(com.mojang.serialization.Codec.INT).copyOnDeath().build());

    /** On creatures that have been turned into a shadow. */
    public static final Supplier<AttachmentType<dev.herovr.ability.Shadowed>> SHADOWED = ATTACHMENTS.register("shadowed", () ->
        AttachmentType.<dev.herovr.ability.Shadowed>builder(() -> new dev.herovr.ability.Shadowed(0, 0, 0, net.minecraft.Util.NIL_UUID)).serialize(dev.herovr.ability.Shadowed.CODEC).sync(dev.herovr.ability.Shadowed.STREAM_CODEC).build());

    public static final Supplier<MenuType<GearMenu>> GEAR_MENU = MENUS.register("gear", () ->
        new MenuType<>(GearMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<EntityType<?>, EntityType<WebShotEntity>> WEB_SHOT = ENTITIES.register("web_shot", () ->
        EntityType.Builder.<WebShotEntity>of(WebShotEntity::new, MobCategory.MISC).sized(0.3f, 0.3f)
            .clientTrackingRange(6).updateInterval(5).build("web_shot"));
    public static final DeferredHolder<EntityType<?>, EntityType<ShieldEntity>> THROWN_SHIELD = ENTITIES.register("thrown_shield", () ->
        EntityType.Builder.<ShieldEntity>of(ShieldEntity::new, MobCategory.MISC).sized(0.8f, 0.3f)
            .clientTrackingRange(8).updateInterval(1).noSave().build("thrown_shield"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.herovr.entity.AxeEntity>> THROWN_AXE = ENTITIES.register("thrown_axe", () ->
        EntityType.Builder.<dev.herovr.entity.AxeEntity>of(dev.herovr.entity.AxeEntity::new, MobCategory.MISC).sized(0.7f, 0.7f)
            .clientTrackingRange(10).updateInterval(1).noSave().build("thrown_axe"));
    public static final DeferredHolder<EntityType<?>, EntityType<dev.herovr.entity.MjolnirEntity>> MJOLNIR_ENTITY = ENTITIES.register("mjolnir", () ->
        EntityType.Builder.<dev.herovr.entity.MjolnirEntity>of(dev.herovr.entity.MjolnirEntity::new, MobCategory.MISC).sized(0.7f, 0.8f)
            .clientTrackingRange(10).updateInterval(1).fireImmune().build("mjolnir"));
    public static final DeferredHolder<EntityType<?>, EntityType<FireBoltEntity>> FIRE_BOLT = ENTITIES.register("fire_bolt", () ->
        EntityType.Builder.<FireBoltEntity>of(FireBoltEntity::new, MobCategory.MISC).sized(0.4f, 0.4f)
            .clientTrackingRange(6).updateInterval(5).noSave().build("fire_bolt"));

    public static final DeferredHolder<EntityType<?>, EntityType<PowerShot>> POWER_SHOT = ENTITIES.register("power_shot", () ->
        EntityType.Builder.<PowerShot>of(PowerShot::new, MobCategory.MISC).sized(0.35f, 0.35f)
            .clientTrackingRange(6).updateInterval(2).noSave().build("power_shot"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.herovr.entity.Bouncer>> BOUNCER = ENTITIES.register("bouncer", () ->
        EntityType.Builder.<dev.herovr.entity.Bouncer>of(dev.herovr.entity.Bouncer::new, MobCategory.MISC).sized(0.7f, 0.3f)
            .clientTrackingRange(8).updateInterval(1).noSave().build("bouncer"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.herovr.entity.Rift>> RIFT = ENTITIES.register("rift", () ->
        EntityType.Builder.<dev.herovr.entity.Rift>of(dev.herovr.entity.Rift::new, MobCategory.MISC).sized(2, 2).fireImmune()
            .clientTrackingRange(10).updateInterval(20).noSave().build("rift"));

    public static final DeferredHolder<EntityType<?>, EntityType<dev.herovr.entity.MechEntity>> MECH_SUIT = ENTITIES.register("mech_suit", () ->
        EntityType.Builder.<dev.herovr.entity.MechEntity>of(dev.herovr.entity.MechEntity::new, MobCategory.MISC).sized(0.7f, 1.95f).fireImmune()
            .clientTrackingRange(10).updateInterval(1).noSave().build("mech_suit"));

    static {
        TABS.register("gear", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.herovr"))
            .icon(() -> WEB_SHOOTER.get().getDefaultInstance())
            .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> { if (!java.util.Set.of(MOON_DISC.get(), MISSILE.get(), SPIRIT_ORB.get(), THROWING_STAR.get(), STICKY_BOMB.get(), GOLD_RING.get(), BONE_SHARD.get(), HOP_FLAME.get(), HERO_COIN.get(), THUNDER_ARMOR.get()).contains(e.get())) out.accept((Item) e.get()); }))
            .build());
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        BLOCKS.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        ITEMS.register(bus);
        ATTACHMENTS.register(bus);
        MENUS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
    }
}
