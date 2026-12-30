package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.ability.Abilities;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;

/**
 * Worn gear. Each gear item has a second model, models/worn/(item name).json, sized for the body (16 units = 16 skin
 * pixels) around (8, 8, 8), which is the middle of the wrist, belt or head, or the top of the back.
 */
public final class GearRender {
    private GearRender() {}

    private static ModelResourceLocation worn(Item item) {
        return ModelResourceLocation.standalone(BuiltInRegistries.ITEM.getKey(item).withPrefix("worn/"));
    }

    private static ModelResourceLocation mk2(Item item) {
        return ModelResourceLocation.standalone(BuiltInRegistries.ITEM.getKey(item).withPath(s -> "worn/" + s + "_mk2"));
    }

    private static String mark(GearSlot.Type t) { return t.name().toLowerCase(java.util.Locale.ROOT); }
    private static final java.util.Map<String, ModelResourceLocation> MARKS = new java.util.HashMap<>();
    static { for (var t : GearSlot.Type.values()) if (t != GearSlot.Type.SUIT) for (String m : new String[]{"mk2_", "mk3_"}) MARKS.put(m + mark(t), ModelResourceLocation.standalone(dev.herovr.HeroVR.id("worn/" + m + mark(t)))); }

    private static final ModelResourceLocation FLYING2 = ModelResourceLocation.standalone(dev.herovr.HeroVR.id("worn/ricochet_shield_mk2_flying"));
    /** The shield without its arm straps. */
    private static final ModelResourceLocation FLYING = ModelResourceLocation.standalone(dev.herovr.HeroVR.id("worn/ricochet_shield_flying"));

    /** What helper arms are made of, pointing up (+Y). */
    static final ModelResourceLocation ARM = ModelResourceLocation.standalone(dev.herovr.HeroVR.id("worn/helper_arm_part")), CLAW = ModelResourceLocation.standalone(dev.herovr.HeroVR.id("worn/helper_arm_claw"));

    static void models(ModelEvent.RegisterAdditional e) {
        e.register(FLYING);
        e.register(FLYING2);
        e.register(BouncerRenderer.DISC);
        MARKS.values().forEach(e::register);
        for (var u : dev.herovr.gear.Upgrades.ITEMS) e.register(mk2(u.get()));
        for (var m : CORE.values()) e.register(m);
        e.register(ARM);
        e.register(CLAW);
        for (var m : TechLooks.MODELS) e.register(m);
        for (var m : NorseLooks.MODELS) e.register(m);
        for (var m : GraveHands.MODELS) e.register(m);
        for (var m : LightLooks.MODELS) e.register(m);
        for (var m : dev.herovr.client.mech.MechLooks.MODELS) e.register(m);
        e.register(Shows.RUBBER);
        e.register(Shows.RUBBER_FIST);
        e.register(Shows.LIGHT_FIST);
        for (Item i : BuiltInRegistries.ITEM) if (i instanceof GearItem) e.register(worn(i));
    }

    /** Tint 1, 2 and 3 in a gear model are its main, trim and glow colors; anything else keeps its texture's. */
    static void tints(RegisterColorHandlersEvent.Item e) {
        for (Item i : BuiltInRegistries.ITEM) if (i instanceof GearItem) net.minecraft.client.renderer.item.ItemProperties.register(i, dev.herovr.HeroVR.id("mk"), (stack, level, who, seed) -> (dev.herovr.gear.Upgrades.mk(stack) - 1) / 2f);
        for (Item i : BuiltInRegistries.ITEM) if (i instanceof GearItem)
            e.register((stack, tint) -> tint < 1 || tint > GearColors.PARTS ? -1 : 0xFF000000 | GearItem.colors(stack).get(tint - 1), i);
    }

    static void drawFlying(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) { draw(stack, dev.herovr.gear.Upgrades.is(stack) ? FLYING2 : FLYING, pose, buffers, light); }

    public static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        bare(stack, pose, buffers, light);
        bands(stack, pose, buffers);
    }

    /** Without what an upgrade puts round your arm: how it looks when it flies or lies somewhere. */
    static void bare(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(stack, dev.herovr.gear.Upgrades.is(stack) && dev.herovr.gear.Upgrades.can(stack.getItem()) ? mk2(stack.getItem()) : worn(stack.getItem()), pose, buffers, light);
        if (stack.getItem() instanceof dev.herovr.cosmic.CoreDevice d) cores(stack, d, pose, buffers);
    }

    /** Bands of light, for a Mk II without a model of its own and for every Mk III. They stay on you when you throw it. */
    private static void bands(ItemStack stack, PoseStack pose, MultiBufferSource buffers) {
        int mk = dev.herovr.gear.Upgrades.mk(stack);
        if (mk < 2 || !(stack.getItem() instanceof GearItem g) || g.type == GearSlot.Type.SUIT) return;
        if (!dev.herovr.gear.Upgrades.can(g)) draw(stack, MARKS.get("mk2_" + mark(g.type)), pose, buffers, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        if (mk > 2) draw(stack, MARKS.get("mk3_" + mark(g.type)), pose, buffers, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
    }

    static final java.util.Map<dev.herovr.cosmic.Core, ModelResourceLocation> CORE = new java.util.EnumMap<>(dev.herovr.cosmic.Core.class);
    static { for (var c : dev.herovr.cosmic.Core.values()) CORE.put(c, ModelResourceLocation.standalone(dev.herovr.HeroVR.id("worn/" + c.getSerializedName() + "_core"))); }

    /** Core Orbit: they circle whoever switched it on, where CoreAbilities hits with them. */
    static void orbit(PoseStack pose, MultiBufferSource buffers, net.minecraft.client.Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (var p : mc.level.players()) {
            if (!Loadout.of(p).isOn(Abilities.CORE_ORBIT)) continue;
            var all = java.util.List.copyOf(dev.herovr.cosmic.CoreDevice.worn(p));
            var c = (p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial)).subtract(camera.getPosition());
            float n = p.tickCount + partial;
            for (int i = 0; i < all.size(); i++) {
                double a = n * 0.22 + i * Math.PI * 2 / all.size();
                pose.pushPose();
                pose.translate(c.x + Math.cos(a) * 2, c.y + 0.9 * p.getScale() + Math.sin(n * 0.1 + i) * 0.3, c.z + Math.sin(a) * 2);
                pose.mulPose(Axis.YP.rotationDegrees(n * 9));
                draw(all.get(i).item(), CORE.get(all.get(i)), pose, buffers, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
    }

    /** The star cores in it, turning in their sockets. They always shine. */
    private static void cores(ItemStack stack, dev.herovr.cosmic.CoreDevice d, PoseStack pose, MultiBufferSource buffers) {
        var all = dev.herovr.cosmic.Core.in(stack);
        float time = net.minecraft.Util.getMillis() % 3600000 / 50f;
        for (int i = 0; i < all.size(); i++) {
            pose.pushPose();
            float size = 1;
            if (d == ModContent.ORRERY_BRACER.get()) { // on its rings, round your arm
                double a = time * 0.05 + i * Math.PI * 2 / d.sockets;
                pose.translate(Math.cos(a) * 4.6 / 16, (1.6 + Math.sin(a + i) * 0.8) / 16, Math.sin(a) * 4.6 / 16);
                size = 0.62f;
            } else if (d == ModContent.CORE_STAFF.get()) { pose.translate(0, -5.4 / 16, (-13.4 + i * 27.6) / 16); size = 1.05f; } // one at each end
            else if (d == ModContent.STAR_DIADEM.get()) { pose.translate((i == 0 ? -2.5 : 2.5) / 16, (6.6 + Math.sin(time * 0.08 + i * 2) * 0.3) / 16, -4.2 / 16); size = 0.6f; }
            else if (d == ModContent.STORM_AXE.get()) { pose.translate(0, -5.4 / 16, -11.4 / 16); size = 0.85f; }
            else { // a wheel of seven behind you
                double a = Math.PI / 2 + i * Math.PI * 2 / d.sockets + time * 0.01;
                pose.translate(Math.cos(a) * 9 / 16, (-1 + Math.sin(a) * 9) / 16, 4.4 / 16);
            }
            pose.scale(size, size, size);
            pose.mulPose(Axis.YP.rotationDegrees(time * 3 + i * 40));
            draw(stack, CORE.get(all.get(i)), pose, buffers, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    public static void draw(ItemStack stack, ModelResourceLocation model, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY,
            mc.getModelManager().getModel(model));
    }

    private static boolean flat;

    /** pose: at the shoulder with +Y down the arm, as in the player model. */
    static void onArm(Loadout l, Side side, PoseStack pose, MultiBufferSource buffers, int light, float center, boolean onTop) {
        ItemStack stack = l.gear(GearSlot.wrist(side));
        if (!l.showsGear() || l.builtIn(GearSlot.wrist(side))) return;
        boolean shield = stack.is(ModContent.SHIELD.get());
        // flying around somewhere, or put away
        boolean away = stack.is(ModContent.STORM_AXE.get()) && l.isOn(Abilities.AXE_THROW) || stack.is(ModContent.MJOLNIR.get()) && (l.isOn(Abilities.HAMMER_THROW) || l.isOn(Abilities.HAMMER_TUCK)) || shield && l.isOn(Abilities.SHIELD_THROW);
        if (stack.getItem() instanceof GearItem) {
            pose.pushPose();
            pose.translate((side == Side.RIGHT ? -center : center) / 16f, 7.5f / 16f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            // on the back of a real hand, where you can see it; on the outside of the arm for everyone else
            if (shield && !onTop) pose.mulPose(Axis.YP.rotationDegrees(side == Side.RIGHT ? -90 : 90));
            // on a flat screen what you hold would lie across the middle of the view: turn it upright, beside it
            if (flat && (stack.is(ModContent.STORM_AXE.get()) || stack.is(ModContent.CORE_STAFF.get()) || stack.is(ModContent.MJOLNIR.get()))) { pose.mulPose(Axis.YP.rotationDegrees(side == Side.RIGHT ? -90 : 90)); pose.scale(0.8f, 0.8f, 0.8f); }
            if (away) bands(stack, pose, buffers); else draw(stack, pose, buffers, light);
            pose.popPose();
        }
    }

    private static float center(AbstractClientPlayer p) { return p.getSkin().model() == PlayerSkin.Model.SLIM ? 0.5f : 1f; }

    /** Flat screen, first person: on the arm you see when your hand is empty. */
    static void firstPerson(RenderArmEvent e) {
        Side side = Side.of(e.getArm());
        PoseStack pose = e.getPoseStack();
        Loadout l = Loadout.of(e.getPlayer());
        pose.pushPose();
        // where the player model keeps that arm
        pose.translate((side == Side.RIGHT ? -5 : 5) / 16f, 2 / 16f, 0);
        pose.mulPose(Axis.ZP.rotation(side == Side.RIGHT ? 0.1f : -0.1f));
        dev.herovr.client.mech.MechLooks.arm(e.getPlayer(), side, pose, e.getMultiBufferSource(), e.getPackedLight());
        flat = true;
        onArm(l, side, pose, e.getMultiBufferSource(), e.getPackedLight(), center(e.getPlayer()), false);
        flat = false;
        pose.popPose();
    }

    /** VR: on your real hands, lined up with the arms Vivecraft draws. */
    static void vrHands(LocalPlayer p, PoseStack pose, MultiBufferSource buffers) {
        if (!VRClient.ownEyes() || p.isSpectator()) return;
        Loadout l = Loadout.of(p);
        int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(p.getEyePosition()));
        float c = center(p);
        for (Side side : Side.values()) {
            float out = side == Side.RIGHT ? 1 : -1;
            pose.pushPose();
            VRClient.toHand(side, pose);
            // the same steps Vivecraft takes to draw the arm there
            pose.scale(0.4f, 0.4f, 0.4f);
            pose.translate((c == 1f ? -0.375f : -0.34375f) * out, 0, 0.75f);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(-5 * out / 16f, 2 / 16f, 0);
            dev.herovr.client.mech.MechLooks.arm(p, side, pose, buffers, light);
            onArm(l, side, pose, buffers, light, c, true);
            pose.popPose();
        }
    }
}
