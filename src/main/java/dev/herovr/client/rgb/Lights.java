package dev.herovr.client.rgb;

import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.ability.Ability;
import dev.herovr.ability.HeroMeter;
import dev.herovr.client.Cooling;
import dev.herovr.client.Keys;
import dev.herovr.client.PowerInput;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Your RGB keyboard as part of the suit: it glows in your gear's color, F1 to F12 are your health, the number row is the hero
 * meter, every key that does something is lit (dark while its power recharges), and powers and hits send waves over it.
 * A thread of its own talks to the keyboard, so the game never waits for it. Another kind of keyboard is another Device.
 */
public final class Lights {
    private Lights() {}

    interface Device {
        String name();
        void show(Picture p) throws IOException;
        void close();
    }

    /** One picture: a color for every place, and for the keys that have a name. */
    record Picture(int[] spots, Map<Integer, Integer> keys) {
        int spot(int row, int column) { return spots[row * Board.COLUMNS + column]; }
        int key(int code) { return keys.getOrDefault(code, 0); }
    }

    private static volatile Picture next;
    private static volatile String found;
    private static volatile Thread thread;
    private static volatile boolean wanted;

    /** For the settings page. */
    public static Component status() {
        String f = found;
        return !HeroConfig.RGB.get() ? Component.translatable("rgb.herovr.off") : f == null ? Component.translatable("rgb.herovr.none") : Component.translatable("rgb.herovr.on", f);
    }

    /** Every tick, in menus too. */
    public static void tick(Minecraft mc) {
        wanted = HeroConfig.RGB.get();
        if (!wanted) return;
        if (thread == null) {
            thread = new Thread(Lights::run, "HeroVR keyboard lights");
            thread.setDaemon(true);
            thread.start();
        }
        next = draw(mc);
    }

    // ---------------------------------------------------------------- talking to it

    static final int OPENRGB = Integer.getInteger("herovr.openrgb", 6742);
    static final String RAZER = System.getProperty("herovr.razer", "http://localhost:54235/razer/chromasdk");

    static List<Device> find() {
        List<Device> all = new ArrayList<>();
        try { all.add(new OpenRgb(OPENRGB)); } catch (IOException | RuntimeException ignored) {}
        if (all.isEmpty()) try { all.add(new Chroma(RAZER)); } catch (IOException | RuntimeException ignored) {}
        return all;
    }

    private static void run() {
        List<Device> on = List.of();
        try {
            while (wanted) {
                if (on.isEmpty()) {
                    on = find();
                    if (on.isEmpty()) { for (int i = 0; i < 50 && wanted; i++) Thread.sleep(100); continue; }
                    found = String.join(", ", on.stream().map(Device::name).toList());
                    HeroVR.LOG.info("Keyboard lights: {}", found);
                }
                Picture p = next;
                next = null;
                if (p != null) try { for (Device d : on) d.show(p); } catch (IOException | RuntimeException e) {
                    HeroVR.LOG.info("Keyboard lights lost: {}", e.toString());
                    on.forEach(Device::close);
                    on = List.of();
                    found = null;
                }
                Thread.sleep(60);
            }
        } catch (InterruptedException ignored) {} finally {
            on.forEach(Device::close);
            found = null;
            thread = null;
        }
    }

    // ---------------------------------------------------------------- what it shows

    private record Wave(int row, int column, int color, long born) {}
    private static final List<Wave> WAVES = new ArrayList<>();
    private static final Ability[] WAS = new Ability[2];
    private static float health = -1, hurt;
    private static long time;
    private static int flash, flashColor;

    /** Something big happened: all keys for a moment. */
    public static void flash(int color, int ticks) { if (ticks >= flash) { flash = ticks; flashColor = color; } }

    private static int dim(int c, double k) { return (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k); }
    private static int mix(int a, int b, double k) { k = Math.clamp(k, 0, 1); int c = 0; for (int s = 0; s <= 16; s += 8) c |= (int) Math.round((a >> s & 255) * (1 - k) + (b >> s & 255) * k) << s; return c; }
    private static int hue(double h) { return java.awt.Color.HSBtoRGB((float) h, 1, 1) & 0xFFFFFF; }

    /** The color you're wearing: suit first, then whatever else glows. */
    private static int color(Loadout l) {
        for (GearSlot s : new GearSlot[]{GearSlot.SUIT, GearSlot.wrist(Side.RIGHT), GearSlot.wrist(Side.LEFT), GearSlot.HEAD, GearSlot.BACK, GearSlot.BELT})
            if (l.gear(s).getItem() instanceof GearItem) return GearItem.colors(l.gear(s)).glow() & 0xFFFFFF;
        return 0x2B8FB0;
    }

    private static void wave(int key, int color) { Board.Key k = Board.KEYS.get(key); WAVES.add(k == null ? new Wave(3, 11, color, time) : new Wave(k.row(), k.column(), color, time)); }

    private static int code(KeyMapping k) {
        String s = k.saveString();
        if (!s.startsWith("key.keyboard.")) return -1;
        var key = com.mojang.blaze3d.platform.InputConstants.getKey(s);
        return key.getValue();
    }

    private static Picture draw(Minecraft mc) {
        time++;
        LocalPlayer p = mc.player;
        Loadout l = p == null ? null : Loadout.of(p);
        int base = l == null ? 0x2B8FB0 : color(l);
        boolean surge = HeroMeter.left > 0;
        Map<Integer, Integer> keys = new HashMap<>();
        if (p != null) {
            float h = p.getHealth() + p.getAbsorptionAmount();
            if (health >= 0 && h < health - 0.2f) hurt = Math.min(1, hurt + 0.4f + (health - h) / 10);
            health = h;
            hurt *= 0.86f;
            for (Side side : Side.values()) { // a power goes off: a wave from its key
                Ability a = PowerInput.active(side);
                if (a != null && a != WAS[side.ordinal()]) wave(code(Keys.power(side)), GearItem.glow(l, GearSlot.wrist(side), base));
                WAS[side.ordinal()] = a;
            }
            var o = mc.options;
            for (KeyMapping k : new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight}) keys.put(code(k), k.isDown() ? 0xFFFFFF : mix(base, 0xFFFFFF, 0.45));
            for (KeyMapping k : new KeyMapping[]{o.keyJump, o.keyShift, o.keySprint}) keys.put(code(k), k.isDown() ? 0xFFFFFF : dim(base, 0.7));
            if (!l.isBare()) {
                for (KeyMapping k : new KeyMapping[]{Keys.WHEEL, Keys.GEAR, Keys.SUIT, Keys.SECOND}) keys.put(code(k), 0xFFC46B);
                keys.put(code(Keys.POWERS), l.powers() ? 0x40FF60 : 0xFF3020);
                for (Side side : Side.values()) {
                    Ability a = l.selected(side);
                    if (a == null) continue;
                    float wait = Cooling.left(p, side, a, 0);
                    keys.put(code(Keys.power(side)), wait > 0 ? mix(0xFF2010, 0x301008, wait) : mix(GearItem.glow(l, GearSlot.wrist(side), base), 0xFFFFFF, 0.3));
                }
                if (HeroMeter.mine >= HeroMeter.FULL) keys.put(code(Keys.SURGE), time / 4 % 2 == 0 ? 0xFFFFFF : HeroMeter.color(l) & 0xFFFFFF);
                double full = surge ? HeroMeter.left / (double) HeroMeter.LASTS : HeroMeter.mine / HeroMeter.FULL;
                for (int i = 0; i < 10; i++) keys.put((int) "1234567890".charAt(i), dim(HeroMeter.color(l) & 0xFFFFFF, Math.clamp(full * 10 - i, 0.06, 1)));
            }
            double life = p.getHealth() / Math.max(1, p.getMaxHealth());
            boolean low = life < 0.3 && time / 6 % 2 == 0;
            for (int i = 0; i < 12; i++) keys.put(290 + i, low ? 0x300000 : dim(mix(0xFF1800, 0x20FF30, life * 1.3 - 0.3), Math.clamp(life * 12 - i, 0.05, 1)));
            keys.remove(-1);
        } else health = -1;
        WAVES.removeIf(w -> time - w.born > 26);
        int[] spots = new int[Board.ROWS * Board.COLUMNS];
        for (int y = 0; y < Board.ROWS; y++) for (int x = 0; x < Board.COLUMNS; x++)
            spots[y * Board.COLUMNS + x] = over(surge ? hue(time * 0.02 + x * 0.045 + y * 0.03) : dim(base, 0.2 + 0.13 * Math.sin(time * 0.09 - x * 0.35 + y * 0.5)), y, x);
        Map<Integer, Integer> all = new HashMap<>();
        for (Board.Key k : Board.KEYS.values()) {
            Integer own = keys.get(k.code());
            int c = own == null ? spots[k.row() * Board.COLUMNS + k.column()] : over(own, k.row(), k.column());
            all.put(k.code(), c);
            spots[k.row() * Board.COLUMNS + k.column()] = c;
        }
        if (flash > 0) flash--;
        return new Picture(spots, all);
    }

    /** Waves, hits and flashes on top. */
    private static int over(int c, int row, int column) {
        for (Wave w : WAVES) {
            double age = time - w.born, off = Math.hypot((row - w.row) * 1.4, column - w.column) - age * 0.95;
            if (Math.abs(off) < 2.2) c = mix(c, mix(w.color, 0xFFFFFF, 0.35), (1 - Math.abs(off) / 2.2) * (1 - age / 27));
        }
        c = mix(c, 0xFF0000, hurt);
        return flash > 0 ? mix(c, flashColor, Math.min(1, flash / 4.0)) : c;
    }

    /** For tests/Tools: a picture with one color on one key. */
    static Picture only(int code, int color) {
        int[] s = new int[Board.ROWS * Board.COLUMNS];
        Board.Key k = Board.KEYS.get(code);
        s[k.row() * Board.COLUMNS + k.column()] = color;
        return new Picture(s, Map.of(code, color));
    }
}
