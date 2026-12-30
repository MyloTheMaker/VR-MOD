package dev.herovr.client;

import dev.herovr.HeroConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** HeroVR's settings: click a switch, drag a slider, right-click for the default. A new one is a line in ROWS and two in the language file. */
public class SettingsScreen extends Screen {
    private static final int W = 270, H = 226, TOP = 24, ROW = 15, EDGE = 0xFF2B8FB0, PANEL = 0xFF0F1419, LINE = 0xFF2C3A46;

    /** value null = a heading. Sliders show their value times "times". */
    private record Row(String key, ModConfigSpec.ConfigValue<?> value, double min, double max, double step, double times, String unit) {
        static Row head(String key) { return new Row(key, null, 0, 0, 0, 0, ""); }
        static Row on(String key, ModConfigSpec.BooleanValue v) { return new Row(key, v, 0, 0, 0, 0, ""); }
        static Row of(String key, ModConfigSpec.DoubleValue v, double min, double max, double step, double times, String unit) { return new Row(key, v, min, max, step, times, unit); }
        /** A line that opens something. */
        static Row go(String key) { return new Row(key, null, 0, 0, 0, 0, "go"); }
        boolean opens() { return unit.equals("go"); }
        Component label() { return Component.translatable("setting.herovr." + key); }
    }

    private static final List<Row> ROWS = List.of(
        Row.head("vr"),
        Row.on("vr_tilt", HeroConfig.VR_TILT),
        Row.of("vr_tilt_amount", HeroConfig.VR_TILT_AMOUNT, 5, 60, 5, 1, "\u00b0"),
        Row.on("flipping", HeroConfig.FLIPPING),
        Row.on("vr_motions", HeroConfig.VR_MOTIONS),
        Row.on("vr_grip", HeroConfig.VR_GRIP),
        Row.on("vr_pull", HeroConfig.VR_PULL),
        Row.of("vr_pull_distance", HeroConfig.VR_PULL_DISTANCE, 0.05, 0.6, 0.01, 100, " cm"),
        Row.of("vr_turn", HeroConfig.VR_SWING_TURN, 0, 0.9, 0.05, 100, "%"),
        Row.on("haptics", HeroConfig.HAPTICS),
        Row.head("wii"),
        Row.go("wii_open"),
        Row.on("wii_motions", HeroConfig.WII_MOTIONS),
        Row.of("wii_turn", HeroConfig.WII_TURN, 0.3, 2.5, 0.1, 100, "%"),
        Row.on("pad_tilt", HeroConfig.PAD_TILT),
        Row.head("keyboard"),
        Row.on("rgb", HeroConfig.RGB),
        Row.head("swinging"),
        Row.of("momentum", HeroConfig.SWING_MOMENTUM, 0, 2, 0.1, 100, "%"),
        Row.of("max_speed", HeroConfig.SWING_MAX_SPEED, 1, 5, 0.1, 20, " b/s"),
        Row.on("aim_assist", HeroConfig.AIM_ASSIST),
        Row.of("repulsor", HeroConfig.REPULSOR_LAUNCH, 0, 2, 0.1, 100, "%"),
        Row.head("feel"),
        Row.on("words", HeroConfig.WORDS),
        Row.on("hammer_armor", HeroConfig.HAMMER_ARMOR),
        Row.on("trails", HeroConfig.TRAILS),
        Row.of("holo_size", HeroConfig.HOLO_SIZE, 0.6, 1.6, 0.1, 100, "%"),
        Row.head("flat"),
        Row.of("shake", HeroConfig.SHAKE, 0, 2, 0.1, 100, "%"),
        Row.of("flat_turn", HeroConfig.SWING_TURN, 0, 0.9, 0.05, 100, "%"),
        Row.of("lean", HeroConfig.CAMERA_LEAN, 0, 2, 0.1, 100, "%"),
        Row.on("mouse", HeroConfig.MOUSE_POWERS));

    private final Screen back;
    private int left, top, scroll, dragging = -1;

    public SettingsScreen(Screen back) {
        super(Component.translatable("setting.herovr.title"));
        this.back = back;
    }

    @Override protected void init() { left = (width - W) / 2; top = (height - H) / 2; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(back); }
    @Override public void removed() { HeroConfig.SPEC.save(); }

    private int shown() { return (H - TOP - 44) / ROW; }
    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= left + x && mx < left + x + w && my >= top + y && my < top + y + h; }

    private int rowAt(double mx, double my) {
        if (!in(mx, my, 8, TOP, W - 20, shown() * ROW)) return -1;
        int i = (int) ((my - top - TOP) / ROW) + scroll;
        return i < ROWS.size() ? i : -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        int x = left, y = top, over = rowAt(mx, my);
        g.drawString(font, title, x + 9, y + 9, 0xFFE6F2F7, false);
        boolean close = in(mx, my, W - 52, 5, 44, 14);
        g.fill(x + W - 52, y + 5, x + W - 8, y + 19, close ? EDGE : LINE);
        g.drawCenteredString(font, Component.translatable("setting.herovr.done"), x + W - 30, y + 8, 0xFFD0DCE2);
        for (int n = 0; n < shown() && n + scroll < ROWS.size(); n++) {
            Row r = ROWS.get(n + scroll);
            int ry = y + TOP + n * ROW;
            if (r.opens()) {
                boolean at = n + scroll == over;
                g.fill(x + 12, ry + 1, x + W - 16, ry + ROW - 1, at ? EDGE : LINE);
                g.drawCenteredString(font, r.label(), x + W / 2 - 2, ry + 3, 0xFFE6F2F7);
                continue;
            }
            if (r.value == null) {
                g.drawString(font, r.label(), x + 9, ry + 4, 0xFF7FE9FF, false);
                g.fill(x + 13 + font.width(r.label()), ry + 8, x + W - 16, ry + 9, LINE);
                continue;
            }
            if (n + scroll == over) g.fill(x + 8, ry, x + W - 12, ry + ROW - 1, 0xFF222C36);
            g.drawString(font, r.label(), x + 12, ry + 3, 0xFFD0DCE2, false);
            if (r.value.get() instanceof Boolean b) {
                int sx = x + W - 46;
                g.fill(sx, ry + 2, sx + 28, ry + 12, b ? EDGE : LINE);
                g.fill(b ? sx + 18 : sx + 1, ry + 3, b ? sx + 27 : sx + 10, ry + 11, b ? 0xFFE6F2F7 : 0xFF8A97A0);
            } else {
                double v = (Double) r.value.get();
                float k = (float) Mth.clamp((v - r.min) / (r.max - r.min), 0, 1);
                int sx = x + SLIDER, w = SLIDE_W;
                g.fill(sx, ry + 6, sx + w, ry + 8, LINE);
                g.fill(sx, ry + 6, sx + Math.round(w * k), ry + 8, EDGE);
                int kx = sx + Math.round((w - 4) * k);
                g.fill(kx, ry + 2, kx + 4, ry + 12, n + scroll == dragging ? 0xFFFFFFFF : 0xFFD0DCE2);
                String t = String.format(Locale.ROOT, "%.0f%s", v * r.times, r.unit);
                g.drawString(font, t, x + W - 16 - font.width(t), ry + 3, 0xFF9FB0BA, false);
            }
        }
        if (ROWS.size() > shown()) {
            int h = shown() * ROW, bar = h * shown() / ROWS.size(), at = (h - bar) * scroll / (ROWS.size() - shown());
            g.fill(x + W - 9, y + TOP, x + W - 6, y + TOP + h, PANEL);
            g.fill(x + W - 9, y + TOP + at, x + W - 6, y + TOP + at + bar, EDGE);
        }
        g.fill(x, y + H - 42, x + W, y + H - 41, LINE);
        Component help = over >= 0 && ROWS.get(over).key.equals("rgb") ? dev.herovr.client.rgb.Lights.status() : over >= 0 && (ROWS.get(over).value != null || ROWS.get(over).opens()) ? Component.translatable("setting.herovr." + ROWS.get(over).key + ".desc") : Component.translatable("setting.herovr.help");
        int ty = y + H - 36;
        for (var l : font.split(help, W - 18)) { g.drawString(font, l, x + 9, ty, 0xFF9FB0BA, false); ty += 10; }
    }

    private static final int SLIDER = 148, SLIDE_W = 66;

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, EDGE);
        g.fill(left, top, left + W, top + H, 0xF0181E26);
    }

    @SuppressWarnings("unchecked")
    private static void set(Row r, Object v) { if (!r.value.get().equals(v)) ((ModConfigSpec.ConfigValue<Object>) r.value).set(v); }

    private void slide(Row r, double mx) {
        double k = Mth.clamp((mx - left - SLIDER - 2) / (SLIDE_W - 4), 0, 1), v = r.min + k * (r.max - r.min);
        set(r, Mth.clamp(Math.round(v / r.step) * r.step, r.min, r.max));
    }

    private void click(float pitch) { minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch)); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (in(mx, my, W - 52, 5, 44, 14)) { click(1); onClose(); return true; }
        int i = rowAt(mx, my);
        if (i >= 0 && ROWS.get(i).opens()) { click(1); minecraft.setScreen(new dev.herovr.client.wii.WiiScreen(this)); return true; }
        if (i < 0 || ROWS.get(i).value == null) return super.mouseClicked(mx, my, button);
        Row r = ROWS.get(i);
        if (button == 1) set(r, r.value.getDefault());
        else if (r.value.get() instanceof Boolean b) set(r, !b);
        else if (mx >= left + SLIDER - 4 && mx < left + SLIDER + SLIDE_W + 4) { dragging = i; slide(r, mx); }
        else return true;
        click(1.2f);
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging < 0) return super.mouseDragged(mx, my, button, dx, dy);
        slide(ROWS.get(dragging), mx);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) { dragging = -1; return super.mouseReleased(mx, my, button); }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Mth.clamp(scroll - (int) Math.signum(dy) * 2, 0, Math.max(0, ROWS.size() - shown()));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (Keys.SETTINGS.matches(key, scan)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
