package dev.herovr.gear;

import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.entity.ShieldEntity;
import dev.herovr.entity.WebShotEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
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

    // ---- gear ----
    public static final DeferredItem<GearItem> WEB_SHOOTER = ITEMS.registerItem("web_shooter", p ->
        new GearItem(p, GearSlot.Type.WRIST, Abilities.WEB_SWING, Abilities.WEB_ZIP, Abilities.WEB_SHOT, Abilities.WEB_YANK));
    public static final DeferredItem<GearItem> REPULSOR = ITEMS.registerItem("repulsor_gauntlet", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.WRIST, Abilities.REPULSOR_BLAST, Abilities.REPULSOR_THRUST));
    public static final DeferredItem<GearItem> SHIELD = ITEMS.registerItem("ricochet_shield", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.BACK, Abilities.SHIELD_THROW));
    public static final DeferredItem<GearItem> CLOAK = ITEMS.registerItem("levitation_cloak", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BACK, Abilities.LEVITATE));
    public static final DeferredItem<GearItem> MASK = ITEMS.registerItem("sense_mask", p ->
        new GearItem(p.rarity(Rarity.UNCOMMON), GearSlot.Type.HEAD, Abilities.HERO_VISION));
    public static final DeferredItem<GearItem> SIZE_BELT = ITEMS.registerItem("size_belt", p ->
        new GearItem(p.rarity(Rarity.RARE), GearSlot.Type.BELT, Abilities.SHRINK, Abilities.GROW));

    // ---- the rest ----
    public static final Supplier<AttachmentType<Loadout>> LOADOUT = ATTACHMENTS.register("loadout", () ->
        AttachmentType.builder(() -> Loadout.EMPTY).serialize(Loadout.CODEC).copyOnDeath().sync(Loadout.STREAM_CODEC).build());

    public static final Supplier<MenuType<GearMenu>> GEAR_MENU = MENUS.register("gear", () ->
        new MenuType<>(GearMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<EntityType<?>, EntityType<WebShotEntity>> WEB_SHOT = ENTITIES.register("web_shot", () ->
        EntityType.Builder.<WebShotEntity>of(WebShotEntity::new, MobCategory.MISC).sized(0.3f, 0.3f)
            .clientTrackingRange(6).updateInterval(5).build("web_shot"));
    public static final DeferredHolder<EntityType<?>, EntityType<ShieldEntity>> THROWN_SHIELD = ENTITIES.register("thrown_shield", () ->
        EntityType.Builder.<ShieldEntity>of(ShieldEntity::new, MobCategory.MISC).sized(0.8f, 0.3f)
            .clientTrackingRange(8).updateInterval(1).noSave().build("thrown_shield"));

    static {
        TABS.register("gear", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.herovr"))
            .icon(() -> WEB_SHOOTER.get().getDefaultInstance())
            .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> out.accept((Item) e.get())))
            .build());
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        ATTACHMENTS.register(bus);
        MENUS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
    }
}
