package dev.herovr.client.wii;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Connecting controllers, and seeing at a glance whether they're read right. */
public class WiiScreen extends Screen {
    private static final int W = 290, H = 214, EDGE = 0xFF2B8FB0, LINE = 0xFF2C3A46, TEXT = 0xFFD0DCE2, DIM = 0xFF9FB0BA;
    private final Screen back;
    private int left, top, page;
    /** Somebody said no: nothing is looked for until it's opened again. */
    private boolean stopped;

    public WiiScreen(Screen back) { super(Component.translatable("wii.herovr.title")); this.back = back; }

    @Override protected void init() { left = (width - W) / 2; top = (height - H) / 2; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(back); }

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= left + x && mx < left + x + w && my >= top + y && my < top + y + h; }

    private void button(GuiGraphics g, int mx, int my, int x, int y, int w, String key, boolean on) {
        g.fill(left + x, top + y, left + x + w, top + y + 15, !on ? 0xFF1C242C : in(mx, my, x, y, w, 15) ? EDGE : LINE);
        g.drawCenteredString(font, Component.translatable("wii.herovr." + key), left + x + w / 2, top + y + 4, on ? TEXT : 0xFF5A6670);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = left + 9;
        g.drawString(font, title, x, top + 9, 0xFFE6F2F7, false);
        button(g, mx, my, W - 52, 5, 44, "done", true);
        if (!stopped) Wii.pageAt = net.minecraft.Util.getMillis();
        List<Object> all = list();
        page = Math.clamp(page, 0, Math.max(0, (all.size() - 1) / 2));
        for (int i = 0; i < 2; i++) card(g, 9 + i * 138, all.size() > page * 2 + i ? all.get(page * 2 + i) : null);
        if (all.size() > 2) button(g, mx, my, W - 112, 5, 54, "more", true);
        button(g, mx, my, 9, 122, 88, Wii.pairing() ? "searching_now" : "connect", Wii.possible() && !Wii.pairing());
        button(g, mx, my, 101, 122, 88, "swap", Wii.canSwap());
        button(g, mx, my, 193, 122, 88, "off", !all.isEmpty());
        g.fill(left, top + 143, left + W, top + 144, LINE);
        int y = top + 149;
        String s = Wii.possible() ? Wii.status() : "unsupported";
        if (!all.isEmpty() && !Wii.pairing()) s = PadInput.others() ? "others" : "connected";
        boolean help = s.equals("idle") || s.equals("connected") && !Wii.pairing();
        g.drawString(font, Component.translatable("wii.herovr.status." + s), x, y, s.equals("connected") ? 0xFF8CF07A : 0xFFFFC46B, false);
        y += 13;
        boolean hands = Wii.playing();
        for (var l : font.split(Component.translatable(help && !all.isEmpty() ? hands ? "wii.herovr.buttons" : "wii.herovr.pad_buttons" : "wii.herovr.how"), W - 18)) { g.drawString(font, l, x, y, DIM, false); y += 10; }
    }

    private static List<Object> list() { List<Object> l = new ArrayList<>(Wii.all()); l.addAll(PadInput.system()); return l; }

    /** One controller: its hand, what it has, and what it's doing right now. */
    private void card(GuiGraphics g, int cx, Object which) {
        int x = left + cx, y = top + 26, w = 134, h = 90;
        g.fill(x, y, x + w, y + h, 0xFF0F1419);
        if (which == null) { g.drawCenteredString(font, Component.translatable("wii.herovr.empty"), x + w / 2, y + 40, 0xFF5A6670); return; }
        if (which instanceof PadInput.SystemPad p) {
            g.drawString(font, Component.translatable("wii.herovr.both"), x + 5, y + 5, 0xFF7FE9FF, false);
            g.drawString(font, font.plainSubstrByWidth(p.name, w - 10), x + 5, y + 78, DIM, false);
            pad(g, x, y, p.now);
            return;
        }
        Held r = (Held) which;
        Remote.State s = r.now();
        g.drawString(font, Component.translatable("wii.herovr." + Wii.describe(r).get(0)), x + 5, y + 5, 0xFF7FE9FF, false);
        if (s.battery() >= 0) { String b = s.battery() + "%"; g.drawString(font, b, x + w - 5 - font.width(b), y + 5, s.battery() < 20 ? 0xFFFF7A6B : DIM, false); }
        String has = Wii.describe(r).stream().skip(1).map(k -> Component.translatable("wii.herovr." + k).getString()).collect(Collectors.joining(", "));
        g.drawString(font, font.plainSubstrByWidth(has, w - 10), x + 5, y + 78, DIM, false);
        if (r.pad() != null) { pad(g, x, y, r.pad()); return; }
        if (r.board() != null) { board(g, x, y, r.board()); return; }
        int fx = x + 5, fy = y + 17, fw = 84, fh = 56;
        g.fill(fx, fy, fx + fw, fy + fh, 0xFF1A222B);
        g.fill(fx + fw / 2, fy + 4, fx + fw / 2 + 1, fy + fh - 4, LINE);
        g.fill(fx + 4, fy + fh / 2, fx + fw - 4, fy + fh / 2 + 1, LINE);
        // the remote itself: turned and tilted as you hold it, longer the faster it goes
        var pose = g.pose();
        pose.pushPose();
        pose.translate(fx + fw / 2f + Math.clamp(s.yaw() / 40f, -1, 1) * (fw / 2f - 6), fy + fh / 2f - Math.clamp(s.pitch() / 45f, -1, 1) * (fh / 2f - 6), 0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(s.roll()));
        boolean fast = Math.hypot(Math.hypot(s.right(), s.up()), s.ahead()) > 1.7;
        g.fill(-6, -2, 6, 3, fast ? 0xFFFFC46B : 0xFFE6F2F7);
        g.fill(-1, -5, 1, -2, EDGE);
        pose.popPose();
        String[] names = {"A", "B", "1", "2", "+", "-", "H", "C", "Z"};
        int[] bits = {Remote.A, Remote.B, Remote.ONE, Remote.TWO, Remote.PLUS, Remote.MINUS, Remote.HOME, Remote.C, Remote.Z};
        for (int i = 0; i < (s.nunchuk() ? 9 : 7); i++) {
            int bx = x + 93 + i % 3 * 13, by = y + 17 + i / 3 * 13;
            g.fill(bx, by, bx + 12, by + 12, (s.buttons() & bits[i]) != 0 ? EDGE : 0xFF1A222B);
            g.drawCenteredString(font, names[i], bx + 6, by + 2, TEXT);
        }
        int px = x + 105, py = y + 64;
        g.fill(px - 9, py - 7, px + 10, py + 8, 0xFF1A222B);
        int dx = Math.round(s.stickX() * 7) + ((s.buttons() & Remote.RIGHT) != 0 ? 7 : 0) - ((s.buttons() & Remote.LEFT) != 0 ? 7 : 0), dy = -Math.round(s.stickY() * 5) + ((s.buttons() & Remote.DOWN) != 0 ? 5 : 0) - ((s.buttons() & Remote.UP) != 0 ? 5 : 0);
        g.fill(px + dx - 1, py + dy - 1, px + dx + 2, py + dy + 2, 0xFFFFC46B);
    }

    private static void spot(GuiGraphics g, int x, int y, int w, int h, boolean on) { g.fill(x, y, x + w, y + h, on ? 0xFFFFC46B : LINE); }

    /** Two sticks, and every button where it is. */
    private static void pad(GuiGraphics g, int x, int y, Held.Pad p) {
        int k = p.buttons();
        spot(g, x + 12, y + 18, 26, 5, (k & Held.L2) != 0); spot(g, x + 12, y + 25, 26, 4, (k & Held.L1) != 0);
        spot(g, x + 96, y + 18, 26, 5, (k & Held.R2) != 0); spot(g, x + 96, y + 25, 26, 4, (k & Held.R1) != 0);
        four(g, x + 25, y + 45, k, Held.UP, Held.RIGHT, Held.DOWN, Held.LEFT);
        four(g, x + 109, y + 45, k, Held.NORTH, Held.EAST, Held.SOUTH, Held.WEST);
        spot(g, x + 55, y + 38, 7, 4, (k & Held.SELECT) != 0); spot(g, x + 72, y + 38, 7, 4, (k & Held.START) != 0); spot(g, x + 64, y + 26, 6, 6, (k & Held.HOME) != 0);
        stick(g, x + 49, y + 62, p.lx(), p.ly(), (k & Held.L3) != 0);
        stick(g, x + 85, y + 62, p.rx(), p.ry(), (k & Held.R3) != 0);
    }

    private static void four(GuiGraphics g, int x, int y, int k, int up, int right, int down, int left) {
        spot(g, x - 3, y - 11, 6, 6, (k & up) != 0); spot(g, x + 5, y - 3, 6, 6, (k & right) != 0); spot(g, x - 3, y + 5, 6, 6, (k & down) != 0); spot(g, x - 11, y - 3, 6, 6, (k & left) != 0);
    }

    private static void stick(GuiGraphics g, int x, int y, float sx, float sy, boolean in) {
        g.fill(x - 11, y - 11, x + 12, y + 12, 0xFF1A222B);
        int a = x + Math.round(sx * 7), b = y - Math.round(sy * 7);
        g.fill(a - 4, b - 4, a + 5, b + 5, in ? 0xFFFFC46B : EDGE);
    }

    /** Where your weight is. */
    private void board(GuiGraphics g, int x, int y, Held.Board b) {
        g.fill(x + 20, y + 20, x + 114, y + 66, 0xFF1A222B);
        g.fill(x + 66, y + 24, x + 67, y + 62, LINE);
        g.fill(x + 24, y + 42, x + 110, y + 43, LINE);
        int a = x + 66 + Math.round(b.x() * 38), c = y + 42 - Math.round(b.y() * 17);
        if (b.on()) g.fill(a - 3, c - 3, a + 4, c + 4, b.jump() ? 0xFF8CF07A : 0xFFFFC46B);
        else g.drawCenteredString(font, Component.translatable("wii.herovr.step_on"), x + 67, y + 48, DIM);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        g.fill(left, top, left + W, top + H, 0xF0181E26);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, W - 52, 5, 44, 15)) { click(); onClose(); return true; }
        if (in(mx, my, W - 112, 5, 54, 15) && list().size() > 2) { click(); page = (page + 1) * 2 >= list().size() ? 0 : page + 1; return true; }
        if (in(mx, my, 9, 122, 88, 15) && !Wii.pairing()) { click(); stopped = false; Wii.pair(); return true; }
        if (in(mx, my, 101, 122, 88, 15) && Wii.canSwap()) { click(); Wii.swap(); return true; }
        if (in(mx, my, 193, 122, 88, 15) && !list().isEmpty()) { click(); stopped = true; Wii.pageAt = 0; Wii.off(); return true; }
        return super.mouseClicked(mx, my, button);
    }

    private void click() { minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1)); }
}
