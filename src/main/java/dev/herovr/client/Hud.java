package dev.herovr.client;

import com.mojang.math.Axis;
import dev.herovr.ability.Ability;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Each hand's two abilities beside the hotbar, and the mask's danger arrows around the middle of the screen. */
public final class Hud {
    private Hud() {}

    private static final class Mark { final Vec3 at; int left = 30; Mark(Vec3 at) { this.at = at; } }

    private static final List<Mark> MARKS = new ArrayList<>();

    static void danger(Vec3 at) {
        MARKS.add(new Mark(at));
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.7f, 1.9f);
        // rumble on the side it comes from, both if it's ahead or behind
        double a = angle(at, 1);
        if (a > -150 && a < -30 || Math.abs(a) >= 150 || Math.abs(a) <= 30) VRClient.rumble(Side.LEFT, 0.25f, 0.9f);
        if (a > 30 && a < 150 || Math.abs(a) >= 150 || Math.abs(a) <= 30) VRClient.rumble(Side.RIGHT, 0.25f, 0.9f);
    }

    static void tick() { MARKS.removeIf(m -> --m.left <= 0); }
    static void clear() { MARKS.clear(); }

    /** Degrees from where you look: 0 = ahead, positive = right. */
    private static double angle(Vec3 at, float partial) {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        Vec3 to = at.subtract(p.getEyePosition(partial));
        Aim head = VRClient.head();
        Vec3 look = head != null ? head.dir() : p.getViewVector(partial);
        double a = Math.toDegrees(Math.atan2(look.x * to.z - look.z * to.x, look.x * to.x + look.z * to.z));
        return a;
    }

    private static void slot(GuiGraphics g, Minecraft mc, Loadout l, Side side, Ability a, int x, int y, int size, DeltaTracker delta) {
        if (a == null) return;
        boolean firing = PowerInput.active(side) == a || !a.handed && l.isOn(a);
        g.fill(x - 2, y - 2, x + size + 2, y + size + 2, firing ? 0xE02B8FB0 : 0x90141A22);
        boolean away = l.isOn(dev.herovr.ability.Abilities.SHIELD_THROW) && (a == dev.herovr.ability.Abilities.SHIELD_THROW || a == dev.herovr.ability.Abilities.SHIELD_CHARGE) || l.isOn(dev.herovr.ability.Abilities.AXE_THROW) && (a == dev.herovr.ability.Abilities.AXE_RIDE) || (l.isOn(dev.herovr.ability.Abilities.HAMMER_THROW) || l.isOn(dev.herovr.ability.Abilities.HAMMER_TUCK)) && (a == dev.herovr.ability.Abilities.HAMMER_THROW || a == dev.herovr.ability.Abilities.HAMMER_STRIKE || a == dev.herovr.ability.Abilities.HALLOW); // thrown, not back yet
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(1, 1, 1, l.powers() && !away ? 1f : 0.35f);
        g.blit(a.icon(), x, y, size, size, 0, 0, 16, 16, 16, 16);
        g.setColor(1, 1, 1, 1);
        // recharging: a shade that sinks away
        float wait = Cooling.left(mc.player, side, a, delta.getGameTimeDeltaPartialTick(false));
        if (wait > 0) g.fill(x - 2, y + size + 2 - Math.round((size + 4) * wait), x + size + 2, y + size + 2, 0xB0101418);
    }

    /** The hero meter: fills with every hit, runs down while you surge. */
    private static void meter(GuiGraphics g, Minecraft mc, Loadout l, int x, int y) {
        int w = 43, left = dev.herovr.ability.HeroMeter.left, color = 0xFF000000 | dev.herovr.ability.HeroMeter.color(l);
        float k = left > 0 ? left / (float) dev.herovr.ability.HeroMeter.LASTS : dev.herovr.ability.HeroMeter.mine / dev.herovr.ability.HeroMeter.FULL;
        boolean full = left <= 0 && k >= 1, blink = mc.player.tickCount / 4 % 2 == 0;
        g.fill(x - 1, y - 1, x + w + 1, y + 5, full && blink ? 0xFFFFFFFF : 0xC0141A22);
        g.fill(x, y, x + Math.round(w * Math.min(1, k)), y + 4, left > 0 && blink || full && blink ? 0xFFFFFFFF : color);
        if (full && !VRClient.active()) g.drawCenteredString(mc.font, Component.translatable("hud.herovr.surge", Keys.SURGE.getTranslatedKeyMessage()), x + w / 2, y - 11, blink ? 0xFFFFFFFF : color);
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        dev.herovr.client.mech.MechLooks.hud(g, delta.getGameTimeDeltaPartialTick(false));
        Loadout l = Loadout.of(mc.player);
        int cx = g.guiWidth() / 2, bottom = g.guiHeight();
        for (Side side : Side.values()) {
            int x = side == Side.LEFT ? cx - 91 - 54 : cx + 91 + 34;
            slot(g, mc, l, side, l.selected(side), x, bottom - 21, 16, delta);
            // the second one, smaller, on the outside. In VR a web shooter's grip holds on instead.
            if (!(VRClient.standing() && Grip.grabs(mc.player, side))) slot(g, mc, l, side, l.selected(side, true), side == Side.LEFT ? x - 19 : x + 23, bottom - 17, 12, delta);
        }
        if (!l.isBare()) meter(g, mc, l, cx + 91 + 32, bottom - 31);
        dev.herovr.client.magic.Drawing.overlay(g, mc.player);
        float partial = delta.getGameTimeDeltaPartialTick(false);
        for (Mark m : MARKS) {
            float alpha = Math.min(1, (m.left - partial) / 12f);
            if (alpha <= 0.02f) continue;
            int c = ((int) (alpha * 230) << 24) | 0xFFB02E;
            g.pose().pushPose();
            g.pose().translate(cx, bottom / 2f, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees((float) angle(m.at, partial)));
            g.pose().translate(0, -52, 0);
            // a chevron, row by row
            for (int i = 0; i < 6; i++) {
                g.fill(-2 - i * 2, i, -i * 2 + 1, i + 2, c);
                g.fill(i * 2 - 1, i, i * 2 + 2, i + 2, c);
            }
            g.pose().popPose();
        }
    }
}
