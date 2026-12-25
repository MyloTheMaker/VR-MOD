package dev.herovr.client.magic;

import dev.herovr.client.Keys;
import dev.herovr.gear.GearColors;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.magic.Pattern;
import dev.herovr.magic.Sigil;
import dev.herovr.magic.Sigils;
import dev.herovr.magic.Spell;
import dev.herovr.magic.Spells;
import dev.herovr.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The spell tome. First bookmark: the spells, with how to draw the one you picked. Second: the sigils you made
 * yourself. Making one is picking one to three spells on the left and drawing on the right.
 */
public class TomeScreen extends Screen {
    private static final int W = 288, H = 186, ROWS = 8, INK = 0xFF3B2A1A, FAINT = 0xFF8A7350, MID = 0xFF6A5236, RED = 0xFFA02A20, GREEN = 0xFF2E7D36;
    /** It opens where you left it. */
    private static int page, scroll, sigil;
    private static boolean mine;

    private int ticks;

    /** Making one: -2 = not now, -1 = a new one, otherwise the sigil you're changing. */
    private int editing = -2;
    private final List<Spell> parts = new ArrayList<>();
    private final List<double[]> ink = new ArrayList<>();
    private boolean drawing;
    private byte[] shape = {};
    private Component note = Component.empty();
    private boolean good;
    private EditBox name;

    private record Button(int x, int y, int w, Component text, boolean on, Runnable run) {
        boolean at(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + 14; }
    }

    private final List<Button> buttons = new ArrayList<>();

    public TomeScreen() { super(Component.translatable("item.herovr.spell_tome")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { ticks++; }

    private static Component say(String key, Object... args) { return Component.translatable("tome.herovr." + key, args); }
    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private boolean editing() { return editing > -2; }
    private List<Spell> own() { return Sigils.of(minecraft.player).spells(); }
    /** What the left page lists. */
    private List<Spell> list() { return mine && !editing() ? own() : Spells.all(); }
    private int rows() { return mine && !editing() ? ROWS - 1 : ROWS; }

    @Override
    protected void init() {
        String was = name == null ? "" : name.getValue();
        name = new EditBox(font, left() + W / 2 + 12, top() + 9, W / 2 - 24, 14, say("name"));
        name.setMaxLength(Sigil.MAX_NAME);
        name.setValue(was);
        name.visible = editing();
        addRenderableWidget(name);
    }

    private GearColors colors() {
        var stack = Loadout.of(minecraft.player).gear(GearSlot.TOME);
        return GearItem.colors(stack.isEmpty() ? ModContent.TOME.toStack() : stack);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = left(), y = top();
        GearColors c = colors();
        for (int i = 0; i < 2; i++) { // bookmarks
            boolean on = mine == (i == 1);
            g.fill(x + 6 + i * 92, y - (on ? 21 : 18), x + 92 + i * 92, y - 6, 0xFF000000 | (on ? 0xEFE3C8 : 0xB7A27A));
            Component t = say(i == 0 ? "spells" : "sigils");
            g.drawString(font, t, x + 49 + i * 92 - font.width(t) / 2, y - (on ? 17 : 15), on ? INK : MID, false);
        }
        g.fill(x - 7, y - 6, x + W + 7, y + H + 6, 0xFF000000 | c.main());
        for (int[] k : new int[][]{{x - 7, y - 6}, {x + W - 3, y - 6}, {x - 7, y + H - 4}, {x + W - 3, y + H - 4}}) g.fill(k[0], k[1], k[0] + 10, k[1] + 10, 0xFF000000 | c.trim());
        g.fill(x, y, x + W, y + H, 0xFFEFE3C8);
        g.fillGradient(x + W / 2 - 10, y, x + W / 2, y + H, 0x00705838, 0x40705838);
        g.fill(x + W / 2 - 1, y, x + W / 2 + 1, y + H, 0xFFB7A27A);
    }

    private int row(double mx, double my) {
        int x = left() + 10, y = top() + 26, r = (int) Math.floor((my - y) / 16);
        return mx >= x && mx < x + W / 2 - 18 && r >= 0 && r < rows() && r + scroll < list().size() ? r + scroll : -1;
    }

    private void button(int x, int y, int w, Component text, boolean on, Runnable run) { buttons.add(new Button(x, y, w, text, on, run)); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        buttons.clear();
        super.render(g, mx, my, partial);
        int x = left(), y = top(), r = x + W / 2 + 12, wide = W / 2 - 24, foot = y + H - 20;
        List<Spell> list = list();
        page = Mth.clamp(page, 0, Spells.all().size() - 1);
        sigil = Mth.clamp(sigil, 0, Math.max(0, own().size() - 1));
        scroll = Mth.clamp(scroll, 0, Math.max(0, list.size() - rows()));
        int chosen = editing() ? -1 : mine ? sigil : page;
        Component head = editing() ? say("pick", parts.size(), Sigil.MAX_SPELLS) : mine ? say("sigils") : title;
        g.drawString(font, head, x + 12, y + 10, INK, false);
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            Spell s = list.get(i);
            int ry = y + 26 + (i - scroll) * 16;
            boolean on = i == chosen || editing() && parts.contains(s);
            if (on) g.fill(x + 10, ry, x + W / 2 - 10, ry + 15, 0x50A07840);
            else if (row(mx, my) == i) g.fill(x + 10, ry, x + W / 2 - 10, ry + 15, 0x28A07840);
            if (s == null) { g.drawString(font, "?", x + 32, ry + 4, FAINT, false); continue; }
            draw(g, s.pattern().shape, x + 19, ry + 7, 11, 1, 32, on ? INK : FAINT, 1);
            g.drawString(font, shorter(s.displayName(), W / 2 - (editing() ? 58 : 44)), x + 32, ry + 4, on ? INK : MID, false);
            if (editing() && on) g.drawString(font, String.valueOf(parts.indexOf(s) + 1), x + W / 2 - 20, ry + 4, GREEN, false);
        }
        if (list.size() > rows()) {
            int max = list.size() - rows(), at = y + 26 + (rows() * 16 - 24) * scroll / max;
            g.fill(x + W / 2 - 8, y + 26, x + W / 2 - 6, y + 26 + rows() * 16, 0x30705838);
            g.fill(x + W / 2 - 8, at, x + W / 2 - 6, at + 24, 0xFFA08860);
            button(x + 10, foot, 28, Component.literal("▲"), scroll > 0, () -> scroll -= rows() - 1);
            button(x + 42, foot, 28, Component.literal("▼"), scroll < max, () -> scroll += rows() - 1);
        }
        if (editing()) editor(g, r, y, wide, foot);
        else if (mine) {
            boolean room = own().size() < Sigils.MAX;
            button(x + 10, y + 26 + rows() * 16 + 1, W / 2 - 24, say("new"), room, () -> edit(-1, null));
            Spell s = own().isEmpty() ? null : own().get(sigil);
            if (own().isEmpty()) {
                int ty = y + 30;
                for (var line : font.split(say("none"), wide)) { g.drawString(font, line, r, ty, MID, false); ty += 10; }
            } else {
                int ty = s == null ? y + 30 : pattern(g, s, r, y, wide, partial);
                if (s != null) for (Spell part : s.parts()) { g.drawString(font, say("part", part.displayName()), r, ty, INK, false); ty += 11; }
                if (s != null) g.drawString(font, cooldown(s.cooldown()), r, foot - 13, FAINT, false);
                button(r, foot, 56, say("change"), s != null, () -> edit(sigil, null));
                button(r + 62, foot, 56, say("delete"), true, () -> {
                    PacketDistributor.sendToServer(new Net.EditSigil(sigil, new Sigil("", List.of(), new byte[0])));
                    flip();
                });
            }
        } else {
            Spell s = Spells.all().get(page);
            int ty = pattern(g, s, r, y, wide, partial);
            for (var line : font.split(s.description(), wide)) { g.drawString(font, line, r, ty, INK, false); ty += 10; }
            g.drawString(font, cooldown(s.cooldown()), r, foot - 13, FAINT, false);
            button(r, foot, wide, say("merge"), own().size() < Sigils.MAX, () -> edit(-1, s));
        }
        for (Button b : buttons) {
            boolean over = b.on && b.at(mx, my);
            g.fill(b.x, b.y, b.x + b.w, b.y + 14, b.on ? 0xFF8A6A40 : 0xFFC9B78F);
            g.fill(b.x + 1, b.y + 1, b.x + b.w - 1, b.y + 13, over ? 0xFFFFF6DC : 0xFFE2D2AC);
            g.drawString(font, b.text, b.x + (b.w - font.width(b.text)) / 2, b.y + 3, b.on ? INK : 0xFFB09C74, false);
        }
        g.drawCenteredString(font, say(editing() ? "help_draw" : "help"), width / 2, y + H + 9, 0xFFE8DDBF);
    }

    private String shorter(Component t, int wide) {
        String s = t.getString();
        return font.width(s) <= wide ? s : font.plainSubstrByWidth(s, wide - font.width("...")).stripTrailing() + "...";
    }

    private static Component cooldown(int ticks) { return say("cooldown", String.format(Locale.ROOT, "%.0f", ticks / 20f)); }

    /** The name and the pattern drawing itself. Returns where to go on writing. */
    private int pattern(GuiGraphics g, Spell s, int r, int y, int wide, float partial) {
        int cx = r + wide / 2, cy = y + 62;
        g.drawString(font, s.displayName(), cx - font.width(s.displayName()) / 2, y + 10, INK, false);
        int c = colors().glow(), glow = 0xFF000000 | Mth.color((c >> 16 & 255) * 0.7f / 255, (c >> 8 & 255) * 0.6f / 255, (c & 255) * 0.8f / 255);
        draw(g, s.pattern().shape, cx, cy, 66, 1, 130, 0xFFCDBB94, 3);
        draw(g, s.pattern().shape, cx, cy, 66, Math.min(1, ((ticks + partial) % 60) / 45f), 130, glow, 3);
        double[] p = placed(s.pattern().shape, cx, cy, 66, 90)[0];
        g.fill((int) p[0] - 3, (int) p[1] - 3, (int) p[0] + 4, (int) p[1] + 4, 0xFF3E9A46);
        return y + 102;
    }

    // ---------------------------------------------------------------- making a sigil

    private void edit(int which, Spell first) {
        editing = which;
        parts.clear();
        ink.clear();
        drawing = false;
        shape = new byte[0];
        note = say("draw");
        good = false;
        name.setValue("");
        if (which >= 0) {
            Sigil s = Sigils.of(minecraft.player).list.get(which);
            parts.addAll(s.parts());
            name.setValue(s.name());
            shape = s.shape();
            judge();
        } else if (first != null) {
            parts.add(first);
            scroll = Mth.clamp(page - 3, 0, Spells.all().size());
        } else scroll = 0;
        name.visible = true;
        flip();
    }

    private void stop() {
        editing = -2;
        name.visible = false;
        name.setFocused(false);
        setFocused(null);
        mine = true;
        scroll = 0;
        flip();
    }

    private static final int PAD_H = 82;
    private boolean pad(double mx, double my) { int x = left() + W / 2 + 12, y = top() + 27; return mx >= x && mx < x + W / 2 - 24 && my >= y && my < y + PAD_H; }

    private void editor(GuiGraphics g, int r, int y, int wide, int foot) {
        name.setHint(Component.literal(shorter(Sigil.name("", parts), wide - 8)).withStyle(net.minecraft.ChatFormatting.GRAY));
        int py = y + 27;
        g.fill(r, py, r + wide, py + PAD_H, 0xFFB7A27A);
        g.fill(r + 1, py + 1, r + wide - 1, py + PAD_H - 1, 0xFFF8F0DA);
        if (drawing && ink.size() > 1) {
            double[][] p = Pattern.resample(ink.toArray(new double[0][]), (int) Mth.clamp(Pattern.length(ink.toArray(new double[0][])) * 1.2, 2, 500));
            for (double[] q : p) g.fill((int) q[0] - 1, (int) q[1] - 1, (int) q[0] + 2, (int) q[1] + 2, INK);
        } else if (shape.length > 0) draw(g, Pattern.unpack(shape), r + wide / 2.0, py + PAD_H / 2.0, PAD_H - 18, 1, 150, good ? GREEN : RED, 3);
        int ty = py + PAD_H + 5;
        for (var line : font.split(note, wide)) { g.drawString(font, line, r, ty, good ? GREEN : shape.length > 0 ? RED : MID, false); ty += 10; }
        if (!parts.isEmpty()) g.drawString(font, cooldown(Sigil.cooldown(parts)), r, foot - 13, FAINT, false);
        button(r, foot, 56, say("back"), true, this::stop);
        button(r + 62, foot, 58, say("save"), good && !parts.isEmpty(), () -> {
            PacketDistributor.sendToServer(new Net.EditSigil(editing, new Sigil(name.getValue(), parts.stream().map(Spell::id).toList(), shape)));
            sigil = editing >= 0 ? editing : own().size();
            minecraft.player.playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8f, 1.2f);
            stop();
        });
    }

    private void judge() {
        Spell other = Sigils.of(minecraft.player).clash(Pattern.unpack(shape), editing);
        good = other == null;
        note = good ? say("fine") : say("clash", other.displayName());
    }

    private void drawn() {
        drawing = false;
        double[][] p = ink.toArray(new double[0][]);
        if (p.length < 3 || Pattern.length(p) < 40) { note = shape.length > 0 ? note : say("draw"); return; }
        for (double[] q : p) q[1] = -q[1]; // up is up
        shape = Pattern.pack(p);
        ink.clear();
        judge();
        minecraft.player.playSound(good ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.FIRE_EXTINGUISH, good ? 1f : 0.3f, 1.4f);
    }

    // ---------------------------------------------------------------- drawing shapes

    /** A shape scaled to fit a box of that size, as evenly spaced points on the screen. */
    private static double[][] placed(double[][] shape, double cx, double cy, double size, int n) {
        double[][] p = Pattern.resample(shape, n);
        double x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
        for (double[] q : p) { x0 = Math.min(x0, q[0]); x1 = Math.max(x1, q[0]); y0 = Math.min(y0, q[1]); y1 = Math.max(y1, q[1]); }
        double k = size / Math.max(x1 - x0, y1 - y0);
        for (double[] q : p) { q[0] = cx + (q[0] - (x0 + x1) / 2) * k; q[1] = cy - (q[1] - (y0 + y1) / 2) * k; }
        return p;
    }

    private static void draw(GuiGraphics g, double[][] shape, double cx, double cy, double size, float upTo, int n, int color, int thick) {
        double[][] p = placed(shape, cx, cy, size, n);
        int last = Math.min(n, (int) Math.ceil(n * upTo));
        for (int i = 0; i < last; i++) {
            int x = (int) Math.round(p[i][0] - thick / 2.0), y = (int) Math.round(p[i][1] - thick / 2.0);
            g.fill(x, y, x + thick, y + thick, color);
        }
    }

    // ---------------------------------------------------------------- input

    private void flip() {
        ticks = 0;
        minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 1f, 1f);
    }

    private void turn(int to) {
        int size = list().size(), now = mine ? sigil : page;
        if (size == 0) return;
        int n = Math.floorMod(to, size);
        if (n == now) return;
        if (mine) sigil = n; else page = n;
        if (n < scroll) scroll = n;
        if (n >= scroll + rows()) scroll = n - rows() + 1;
        flip();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (Button b : List.copyOf(buttons)) if (b.on && b.at(mx, my)) { b.run.run(); return true; }
        if (super.mouseClicked(mx, my, button)) return true;
        if (editing()) { name.setFocused(false); setFocused(null); }
        int r = row(mx, my);
        if (editing()) {
            if (pad(mx, my)) {
                drawing = true;
                ink.clear();
                ink.add(new double[]{mx, my});
                return true;
            }
            if (r >= 0) {
                Spell s = Spells.all().get(r);
                if (!parts.remove(s) && parts.size() < Sigil.MAX_SPELLS) parts.add(s);
                minecraft.player.playSound(SoundEvents.BOOK_PUT, 0.6f, 1.4f);
                return true;
            }
            return false;
        }
        for (int i = 0; i < 2; i++) if (my >= top() - 21 && my < top() - 6 && mx >= left() + 6 + i * 92 && mx < left() + 92 + i * 92) {
            if (mine != (i == 1)) { mine = i == 1; scroll = 0; flip(); }
            return true;
        }
        if (r >= 0) { turn(r); return true; }
        if (mx > width / 2.0 && mx < (width + W) / 2.0) { turn((mine ? sigil : page) + 1); return true; }
        return false;
    }

    @Override public void mouseMoved(double mx, double my) { stroke(mx, my); }
    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) { stroke(mx, my); return drawing || super.mouseDragged(mx, my, button, dx, dy); }

    private void stroke(double mx, double my) {
        if (!drawing || ink.size() >= 600) return;
        int x = left() + W / 2 + 13, y = top() + 28;
        double[] q = {Mth.clamp(mx, x, x + W / 2 - 26), Mth.clamp(my, y, y + PAD_H - 2)}, l = ink.get(ink.size() - 1);
        if (Math.hypot(q[0] - l[0], q[1] - l[1]) >= 1) ink.add(q);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drawing) { stroke(mx, my); drawn(); return true; }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (editing()) scroll -= (int) Math.signum(dy) * 2; else turn((mine ? sigil : page) - (int) Math.signum(dy));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (editing()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { stop(); return true; }
            return super.keyPressed(key, scan, mods);
        }
        if (Keys.TOME.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        int now = mine ? sigil : page;
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN) { turn(now + 1); return true; }
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) { turn(now - 1); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
