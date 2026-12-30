package dev.herovr.client.wheel;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.herovr.client.Keys;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.joml.Matrix4f;

import java.util.List;

/**
 * The flat-screen wheel. Hold the key, point, then let go to put the ability on both wrists that have it, or click:
 * left mouse = left wrist, right mouse = right wrist.
 */
public class WheelScreen extends Screen {
    private static final float INNER = 38, OUTER = 92;
    private List<WheelEntry> entries = List.of();
    private int hover = -1;
    private final long opened = net.minecraft.Util.getMillis();
    private float[] grow = new float[0];

    public WheelScreen() { super(Component.translatable("wheel.herovr.title")); }

    @Override protected void init() { entries = WheelEntry.list(minecraft.player, Side.values()); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {}

    /** Alt held: for the second button. Keys don't count as down while a screen is open, so ask the keyboard. */
    private boolean second() { return !Keys.SECOND.isUnbound() && Keys.SECOND.getKey().getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(minecraft.getWindow().getWindow(), Keys.SECOND.getKey().getValue()); }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - height / 2.0;
        if (dx * dx + dy * dy < 20 * 20) return -1;
        double turn = Math.atan2(dx, -dy) / (Math.PI * 2);
        return Math.floorMod((int) Math.round(turn * entries.size()), entries.size());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        entries = WheelEntry.list(minecraft.player, Side.values());
        Loadout l = Loadout.of(minecraft.player);
        int now = at(mx, my);
        if (now != hover && now >= 0) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.12f, 1.8f);
        hover = now;
        int cx = width / 2, cy = height / 2, n = entries.size();
        if (grow.length != n) grow = new float[n];
        for (int i = 0; i < n; i++) grow[i] += ((i == hover ? 1 : 0) - grow[i]) * Math.min(1, 0.5f * minecraft.getTimer().getRealtimeDeltaTicks());
        float in = Math.min(1, (net.minecraft.Util.getMillis() - opened) / 160f);
        in = 1 - (1 - in) * (1 - in);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(0.75f + 0.25f * in, 0.75f + 0.25f * in, 1);
        g.pose().translate(-cx, -cy, 0);
        g.flush();
        for (int i = 0; i < n; i++) {
            WheelEntry e = entries.get(i);
            boolean lit = e.lit(l, Side.LEFT) || e.lit(l, Side.RIGHT);
            wedge(g, cx, cy, i, n, OUTER + 7 * grow[i], i == hover ? 0xD02B8FB0 : lit ? 0xB0265468 : 0xA0141A22);
        }
        for (int i = 0; i < n; i++) {
            WheelEntry e = entries.get(i);
            double a = i * Math.PI * 2 / n;
            int x = cx + (int) (Math.sin(a) * 66), y = cy - (int) (Math.cos(a) * 66);
            RenderSystem.enableBlend();
            int size = 24 + Math.round(5 * grow[i]);
            g.blit(e.icon(), x - size / 2, y - 2 - size / 2, size, size, 0, 0, 16, 16, 16, 16);
            if (e.ability() != null && e.ability().handed) {
                String left = e.mark(l, Side.LEFT), right = e.mark(l, Side.RIGHT);
                if (left != null) g.drawCenteredString(font, left, x - 8, y + 10, 0xFF7FE9FF);
                if (right != null) g.drawCenteredString(font, right, x + 8, y + 10, 0xFFFFC46B);
            } else if (e.lit(l, Side.LEFT)) g.drawCenteredString(font, Component.translatable("wheel.herovr.on"), x, y + 10, 0xFF8CF07A);
        }
        g.pose().popPose();
        if (hover >= 0) {
            WheelEntry e = entries.get(hover);
            var lines = font.split(e.description(), 300);
            int y = cy - (int) OUTER - 22 - (lines.size() - 1) * 10;
            g.drawCenteredString(font, e.name(l), cx, y - 12, 0xFFFFFFFF);
            for (int i = 0; i < lines.size(); i++) g.drawCenteredString(font, lines.get(i), cx, y + i * 10, 0xFFB8C4CC);
        }
        g.drawCenteredString(font, Component.translatable(dev.herovr.client.wii.Wii.playing() ? "wheel.herovr.wii" : dev.herovr.client.wii.Wii.pads() ? "wheel.herovr.pad" : "wheel.herovr.help"), cx, cy + (int) OUTER + 14, 0xFF8A97A0);
        if (!dev.herovr.client.wii.Wii.playing() && !dev.herovr.client.wii.Wii.pads()) g.drawCenteredString(font, Component.translatable("wheel.herovr.help2", Keys.SECOND.getTranslatedKeyMessage()), cx, cy + (int) OUTER + 25, second() ? 0xFFFFC46B : 0xFF8A97A0);
    }

    private static void wedge(GuiGraphics g, int cx, int cy, int i, int n, float outer, int color) {
        double gap = 0.02, half = Math.PI / n;
        double from = i * Math.PI * 2 / n - half + gap, to = from + 2 * (half - gap);
        int steps = Math.max(4, 48 / n);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int s = 0; s <= steps; s++) {
            double a = from + (to - from) * s / steps;
            float x = (float) Math.sin(a), y = (float) -Math.cos(a);
            b.addVertex(m, cx + x * outer, cy + y * outer, 0).setColor(color);
            b.addVertex(m, cx + x * INNER, cy + y * INNER, 0).setColor(color);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
    }

    /** With a Wii Remote: that hand's button picks for that hand. */
    public void choose(Side side, boolean second) {
        if (hover >= 0 && hover < entries.size()) {
            entries.get(hover).choose(minecraft.player, second, side);
            minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.3f);
        }
        onClose();
    }

    private void pick(Side... sides) {
        if (hover < 0 || hover >= entries.size()) return;
        entries.get(hover).choose(minecraft.player, second(), sides);
        minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25f, 1.3f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        hover = at(mx, my);
        if (button == 0) pick(Side.LEFT);
        else if (button == 1) pick(Side.RIGHT);
        else return false;
        onClose();
        return true;
    }

    private void done() {
        if (net.minecraft.Util.getMillis() - opened < 220) return; // just a tap: it stays, click to pick
        var win = minecraft.getWindow();
        hover = at(minecraft.mouseHandler.xpos() * win.getGuiScaledWidth() / win.getScreenWidth(),
            minecraft.mouseHandler.ypos() * win.getGuiScaledHeight() / win.getScreenHeight());
        pick(Side.values());
        onClose();
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (Keys.WHEEL.isActiveAndMatches(InputConstants.getKey(key, scan)) || Keys.WHEEL.matches(key, scan)) { done(); return true; }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (Keys.WHEEL.matchesMouse(button)) { done(); return true; }
        return super.mouseReleased(mx, my, button);
    }
}
