package dev.herovr.client.magic;

import dev.herovr.client.Keys;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.magic.Pattern;
import dev.herovr.magic.Spell;
import dev.herovr.magic.Spells;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Reading the spell tome: the spells on the left page, and on the right how to draw the one you picked, drawing itself. */
public class TomeScreen extends Screen {
    private static final int W = 288, H = 186;
    private static int page;
    private int ticks;

    public TomeScreen() { super(Component.translatable("item.herovr.spell_tome")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { ticks++; }

    private GearColors colors() {
        var stack = Loadout.of(minecraft.player).gear(GearSlot.TOME);
        return GearItem.colors(stack.isEmpty() ? ModContent.TOME.toStack() : stack);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = (width - W) / 2, y = (height - H) / 2;
        GearColors c = colors();
        g.fill(x - 7, y - 6, x + W + 7, y + H + 6, 0xFF000000 | c.main());
        for (int[] k : new int[][]{{x - 7, y - 6}, {x + W - 3, y - 6}, {x - 7, y + H - 4}, {x + W - 3, y + H - 4}}) g.fill(k[0], k[1], k[0] + 10, k[1] + 10, 0xFF000000 | c.trim());
        g.fill(x, y, x + W, y + H, 0xFFEFE3C8);
        g.fillGradient(x + W / 2 - 10, y, x + W / 2, y + H, 0x00705838, 0x40705838);
        g.fill(x + W / 2 - 1, y, x + W / 2 + 1, y + H, 0xFFB7A27A);
    }

    private int row(double mx, double my) {
        int x = (width - W) / 2 + 10, y = (height - H) / 2 + 26;
        int r = (int) Math.floor((my - y) / 16);
        return mx >= x && mx < x + W / 2 - 18 && r >= 0 && r < Spells.all().size() ? r : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = (width - W) / 2, y = (height - H) / 2, ink = 0xFF3B2A1A, faint = 0xFF8A7350;
        var all = Spells.all();
        page = Mth.clamp(page, 0, all.size() - 1);
        g.drawString(font, title, x + 12, y + 10, ink, false);
        for (int i = 0; i < all.size(); i++) {
            int ry = y + 26 + i * 16;
            if (i == page) g.fill(x + 10, ry, x + W / 2 - 10, ry + 15, 0x50A07840);
            else if (row(mx, my) == i) g.fill(x + 10, ry, x + W / 2 - 10, ry + 15, 0x28A07840);
            draw(g, all.get(i).pattern(), x + 19, ry + 7, 11, 1, 24, i == page ? ink : faint, 1);
            g.drawString(font, all.get(i).displayName(), x + 32, ry + 4, i == page ? ink : 0xFF6A5236, false);
        }
        Spell s = all.get(page);
        int cx = x + W * 3 / 4, left = x + W / 2 + 12;
        g.drawString(font, s.displayName(), cx - font.width(s.displayName()) / 2, y + 10, ink, false);
        int glow = 0xFF000000 | Mth.color(((colors().glow() >> 16 & 255) * 0.7f) / 255, ((colors().glow() >> 8 & 255) * 0.6f) / 255, ((colors().glow() & 255) * 0.8f) / 255);
        draw(g, s.pattern(), cx, y + 70, 76, 1, 90, 0xFFCDBB94, 3);
        float t = ((ticks + partial) % 60) / 45f;
        draw(g, s.pattern(), cx, y + 70, 76, Math.min(1, t), 90, glow, 3);
        double[][] p = placed(s.pattern(), cx, y + 70, 76, 90);
        g.fill((int) p[0][0] - 3, (int) p[0][1] - 3, (int) p[0][0] + 4, (int) p[0][1] + 4, 0xFF3E9A46);
        int ty = y + 122;
        for (var line : font.split(s.description(), W / 2 - 24)) { g.drawString(font, line, left, ty, ink, false); ty += 10; }
        g.drawString(font, Component.translatable("tome.herovr.cooldown", String.format(java.util.Locale.ROOT, "%.0f", s.cooldown() / 20f)), left, y + H - 16, faint, false);
        g.drawCenteredString(font, Component.translatable("tome.herovr.help"), width / 2, y + H + 12, 0xFFE8DDBF);
    }

    /** A shape scaled to fit a box of that size, as evenly spaced points on the screen. */
    private static double[][] placed(Pattern pattern, double cx, double cy, double size, int n) {
        double[][] p = Pattern.resample(pattern.shape, n);
        double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
        for (double[] q : p) { x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]); }
        double k = size / Math.max(x1 - x0, y1 - y0);
        for (double[] q : p) { q[0] = cx + (q[0] - (x0 + x1) / 2) * k; q[1] = cy - (q[1] - (y0 + y1) / 2) * k; }
        return p;
    }

    private static void draw(GuiGraphics g, Pattern pattern, double cx, double cy, double size, float upTo, int n, int color, int thick) {
        double[][] p = placed(pattern, cx, cy, size, n);
        int last = Math.min(n, (int) Math.ceil(n * upTo));
        for (int i = 0; i < last; i++) {
            int x = (int) Math.round(p[i][0] - thick / 2.0), y = (int) Math.round(p[i][1] - thick / 2.0);
            g.fill(x, y, x + thick, y + thick, color);
        }
    }

    private void turn(int to) {
        int n = Math.floorMod(to, Spells.all().size());
        if (n == page) return;
        page = n;
        ticks = 0;
        minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 1f, 1f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int r = row(mx, my);
        if (r >= 0) { turn(r); return true; }
        if (mx > width / 2.0 && mx < (width + W) / 2.0) { turn(page + 1); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) { turn(page - (int) Math.signum(dy)); return true; }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (Keys.TOME.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN) { turn(page + 1); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) { turn(page - 1); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
