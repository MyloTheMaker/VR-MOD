package dev.herovr.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.ability.Abilities;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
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

    static void models(ModelEvent.RegisterAdditional e) {
        for (Item i : BuiltInRegistries.ITEM) if (i instanceof GearItem) e.register(worn(i));
    }

    public static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY,
            mc.getModelManager().getModel(worn(stack.getItem())));
    }

    /** pose: at the shoulder with +Y down the arm, as in the player model. */
    static void onArm(Loadout l, Side side, PoseStack pose, MultiBufferSource buffers, int light, float center) {
        ItemStack stack = l.gear(GearSlot.wrist(side));
        if (stack.getItem() instanceof GearItem) {
            pose.pushPose();
            pose.translate((side == Side.RIGHT ? -center : center) / 16f, 7.5f / 16f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(180));
            draw(stack, pose, buffers, light);
            pose.popPose();
        }
    }

    /** The shield, held by its rim in a hand that's about to throw it. */
    static void shieldInHand(Loadout l, Side side, PoseStack pose, MultiBufferSource buffers, int light) {
        if (PowerInput.active(side) != Abilities.SHIELD_THROW || l.isOn(Abilities.SHIELD_THROW)) return;
        pose.pushPose();
        pose.translate((side == Side.RIGHT ? -5 : 5) / 16f, 9 / 16f, 0);
        pose.mulPose(Axis.YP.rotationDegrees(side == Side.RIGHT ? -90 : 90));
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        pose.translate(0, 6 / 16f, 0); // the worn shield hangs below its anchor
        draw(l.gear(GearSlot.BACK), pose, buffers, light);
        pose.popPose();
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
        onArm(l, side, pose, e.getMultiBufferSource(), e.getPackedLight(), center(e.getPlayer()));
        shieldInHand(l, side, pose, e.getMultiBufferSource(), e.getPackedLight());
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
            onArm(l, side, pose, buffers, light, c);
            shieldInHand(l, side, pose, buffers, light);
            pose.popPose();
        }
    }
}
