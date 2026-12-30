package dev.herovr.client.wii;

import dev.herovr.HeroConfig;
import dev.herovr.client.Keys;
import dev.herovr.client.wheel.WheelScreen;
import dev.herovr.gear.Side;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controllers for both hands. R2 and R1 are your right hand's two buttons, L2 and L1 your left one's: powers, or hitting and
 * using. Lowest button jump, right sneak, left inventory, top wheel. D-pad: hotbar, gear, suit. Select powers on and off, start
 * menu, L3 sprint, R3 super mode. The right stick looks around, and so does tilting it, if it can feel that.
 */
final class PadInput {
    private PadInput() {}

    /** One the system knows, like an Xbox controller: no motion and no rumble, but any make. */
    static final class SystemPad {
        final String name;
        Held.Pad now = Held.Pad.NOTHING;
        int hit;
        SystemPad(String name) { this.name = name; }
    }

    private static final Map<Integer, SystemPad> SYSTEM = new HashMap<>();
    /** Mods that already do this: both at once would press everything twice. */
    private static final boolean OTHERS = java.util.stream.Stream.of("controlify", "controllable", "midnightcontrols", "legacy").anyMatch(m -> ModList.get().isLoaded(m));

    static List<SystemPad> system() { return List.copyOf(SYSTEM.values()); }
    static boolean others() { return OTHERS; }

    private static int hex(String guid, int at) { try { return Integer.parseInt(guid.substring(at + 2, at + 4) + guid.substring(at, at + 2), 16); } catch (RuntimeException e) { return 0; } }

    /** Every tick. */
    static void look(boolean all) {
        if (OTHERS || !(all || HeroConfig.WII.get())) { SYSTEM.clear(); return; }
        for (int j = 0; j <= GLFW.GLFW_JOYSTICK_LAST; j++) {
            String guid = GLFW.glfwJoystickPresent(j) && GLFW.glfwJoystickIsGamepad(j) ? GLFW.glfwGetJoystickGUID(j) : null;
            // the ones we read ourselves know more
            if (guid == null || Wii.direct(hex(guid, 8), hex(guid, 16))) { SYSTEM.remove(j); continue; }
            String name = GLFW.glfwGetGamepadName(j);
            SystemPad p = SYSTEM.computeIfAbsent(j, k -> new SystemPad(name == null ? "?" : name));
            try (GLFWGamepadState g = GLFWGamepadState.calloc()) {
                if (!GLFW.glfwGetGamepadState(j, g)) continue;
                int[] order = {Held.SOUTH, Held.EAST, Held.WEST, Held.NORTH, Held.L1, Held.R1, Held.SELECT, Held.START, Held.HOME, Held.L3, Held.R3, Held.UP, Held.RIGHT, Held.DOWN, Held.LEFT};
                int k = 0;
                for (int i = 0; i < order.length; i++) if (g.buttons(i) != 0) k |= order[i];
                if (g.axes(4) > -0.2f) k |= Held.L2;
                if (g.axes(5) > -0.2f) k |= Held.R2;
                p.hit |= k & ~p.now.buttons();
                p.now = new Held.Pad(dead(g.axes(0)), -dead(g.axes(1)), dead(g.axes(2)), -dead(g.axes(3)), k);
                if (p.hit != 0 && !HeroConfig.WII.get()) HeroConfig.WII.set(true); // pressed while the page was open: it's meant to be used
            }
        }
    }

    private static float dead(float v) { return Math.abs(v) < 0.14f ? 0 : v; }

    /** All of them together: sticks, what's down, and what was pressed since the last time. */
    private record All(float lx, float ly, float rx, float ry, int down, int hit, boolean nintendo) {}

    static boolean any() { return !SYSTEM.isEmpty() || Wii.all().stream().anyMatch(h -> h.pad() != null); }

    private static All all() {
        float lx = 0, ly = 0, rx = 0, ry = 0;
        int down = 0, hit = 0;
        boolean nintendo = false;
        for (Held h : Wii.all()) {
            Held.Pad p = h.pad();
            if (p == null) continue;
            int k = h.pressed();
            lx += p.lx(); ly += p.ly(); rx += p.rx(); ry += p.ry();
            down |= p.buttons(); hit |= k;
            nintendo |= k != 0 && h.nintendo();
        }
        for (SystemPad s : SYSTEM.values()) { Held.Pad p = s.now; lx += p.lx(); ly += p.ly(); rx += p.rx(); ry += p.ry(); down |= p.buttons(); hit |= s.hit; s.hit = 0; }
        return new All(Mth.clamp(lx, -1, 1), Mth.clamp(ly, -1, 1), Mth.clamp(rx, -1, 1), Mth.clamp(ry, -1, 1), down | hit, hit, nintendo);
    }

    private static float lookX, lookY, moveX, moveY;
    private static boolean sprint;

    static void world(Minecraft mc, LocalPlayer p, WiiInput.Wants w) {
        All a = all();
        moveX = moveY = 0;
        lookX = a.rx;
        lookY = a.ry;
        w.x += a.lx;
        w.y += a.ly;
        w.power[1][0] |= (a.down & Held.R2) != 0;
        w.power[1][1] |= (a.down & Held.R1) != 0;
        w.power[0][0] |= (a.down & Held.L2) != 0;
        w.power[0][1] |= (a.down & Held.L1) != 0;
        w.leftUses = true;
        w.jump |= (a.down & Held.SOUTH) != 0;
        w.sneak |= (a.down & Held.EAST) != 0;
        if ((a.hit & Held.L3) != 0) sprint = !sprint;
        if (Math.hypot(a.lx, a.ly) < 0.3 && (a.down & Held.L3) == 0) sprint = false;
        w.sprint |= sprint;
        w.slot += ((a.hit & Held.RIGHT) != 0 ? 1 : 0) - ((a.hit & Held.LEFT) != 0 ? 1 : 0);
        if ((a.hit & Held.WEST) != 0) WiiInput.click(mc.options.keyInventory);
        if ((a.hit & Held.NORTH) != 0) WiiInput.click(Keys.WHEEL);
        if ((a.hit & Held.UP) != 0) WiiInput.click(Keys.GEAR);
        if ((a.hit & Held.DOWN) != 0) WiiInput.click(Keys.SUIT);
        if ((a.hit & Held.SELECT) != 0) WiiInput.click(Keys.POWERS);
        if ((a.hit & Held.R3) != 0) WiiInput.click(Keys.SURGE);
        if ((a.hit & (Held.START | Held.HOME)) != 0) mc.setScreen(new PauseScreen(true));
    }

    static void screen(Minecraft mc) {
        Screen screen = mc.screen;
        All a = all();
        lookX = lookY = 0;
        moveX = Math.abs(a.lx) + Math.abs(a.ly) > 0 ? a.lx : a.rx;
        moveY = Math.abs(a.lx) + Math.abs(a.ly) > 0 ? a.ly : a.ry;
        int yes = a.nintendo ? Held.EAST : Held.SOUTH, no = a.nintendo ? Held.SOUTH : Held.EAST;
        if (screen instanceof WheelScreen w) {
            for (Side side : Side.values()) for (int slot = 0; slot < 2; slot++) {
                int b = side == Side.RIGHT ? slot == 0 ? Held.R2 | yes : Held.R1 : slot == 0 ? Held.L2 : Held.L1;
                if ((a.hit & b) != 0) { w.choose(side, slot == 1); return; }
            }
            if ((a.hit & (no | Held.NORTH | Held.START)) != 0) w.onClose();
            return;
        }
        if ((a.hit & (no | Held.START)) != 0) { if (screen.shouldCloseOnEsc()) screen.onClose(); return; }
        boolean items = screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
        if (items && (a.hit & (Held.WEST | Held.HOME)) != 0 && !(screen instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen)) { screen.onClose(); return; }
        if (WiiInput.button(mc, screen, 0, (a.hit & yes) != 0, (a.down & yes) != 0)) return;
        if (WiiInput.button(mc, screen, 1, (a.hit & Held.NORTH) != 0, (a.down & Held.NORTH) != 0)) return;
        // the d-pad goes one slot at a time
        double step = 18 * mc.getWindow().getGuiScale() * mc.getWindow().getScreenWidth() / (double) mc.getWindow().getWidth();
        int dx = ((a.hit & Held.RIGHT) != 0 ? 1 : 0) - ((a.hit & Held.LEFT) != 0 ? 1 : 0), dy = ((a.hit & Held.DOWN) != 0 ? 1 : 0) - ((a.hit & Held.UP) != 0 ? 1 : 0);
        if (dx != 0 || dy != 0) WiiInput.mouse(mc, mc.mouseHandler.xpos() + dx * step, mc.mouseHandler.ypos() + dy * step);
        int roll = ((a.hit & Held.R1) != 0 ? -1 : 0) + ((a.hit & Held.L1) != 0 ? 1 : 0);
        if (roll != 0) screen.mouseScrolled(WiiInput.guiX(mc), WiiInput.guiY(mc), 0, roll);
    }

    private static float curve(float v) { return v * Math.abs(v); }

    /** Every picture: looking around, or the mouse in menus. ticks: how much of one went by. */
    static void frame(Minecraft mc, float ticks) {
        float tx = 0, ty = 0;
        for (Held h : Wii.all()) if (h.pad() != null) { double[] t = h.turned(); tx += (float) t[0]; ty += (float) t[1]; }
        if (!any()) return;
        float k = Math.min(ticks, 2);
        if (mc.screen != null) {
            if (moveX == 0 && moveY == 0) return;
            var win = mc.getWindow();
            if (mc.screen instanceof WheelScreen) { // straight to where the stick points
                double l = Math.hypot(moveX, moveY), r = 74 * win.getGuiScale() * win.getScreenWidth() / win.getWidth();
                if (l > 0.4) WiiInput.mouse(mc, win.getScreenWidth() / 2.0 + moveX / l * r, win.getScreenHeight() / 2.0 - moveY / l * r);
                return;
            }
            double fast = win.getScreenHeight() * 0.075 * k;
            WiiInput.mouse(mc, mc.mouseHandler.xpos() + curve(moveX) * fast, mc.mouseHandler.ypos() - curve(moveY) * fast);
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        float turn = HeroConfig.WII_TURN.get().floatValue();
        double yaw = curve(lookX) * 8.5 * k * turn, pitch = -curve(lookY) * 5.5 * k * turn;
        if (HeroConfig.PAD_TILT.get()) { yaw += tx; pitch -= ty; }
        if (Math.abs(yaw) + Math.abs(pitch) < 0.0005) return;
        p.turn(yaw / 0.15, pitch / 0.15);
    }
}
