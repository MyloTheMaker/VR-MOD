package dev.herovr.client.wii;

import com.mojang.blaze3d.platform.InputConstants;
import dev.herovr.HeroConfig;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.HeroMeter;
import dev.herovr.client.HeroVRClient;
import dev.herovr.client.Keys;
import dev.herovr.client.PowerInput;
import dev.herovr.client.magic.Drawing;
import dev.herovr.client.wheel.WheelScreen;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

/**
 * What Wii Remotes do in the game. Your main one: B power or hit, A second power or use, + wheel, - inventory, 2 powers on
 * and off, Home menu (held: straight ahead is here). D-pad: walk if there's no other way to, otherwise jump, sneak and the
 * hotbar. The other one: B and A the same for that hand, D-pad walks, - suit, + gear, 2 sprint. 1 always jumps.
 * A Nunchuk's stick walks; Z and C are your other hand if that has no remote, or else jump and sneak.
 */
public final class WiiInput {
    private WiiInput() {}

    /** Keys we hold down, so we only ever let go of our own. */
    private static final Set<KeyMapping> HELD = new HashSet<>();
    private static final boolean[][] POWER = new boolean[2][2];
    private static final int[] HOME = new int[2];
    private static boolean sprint;

    private static void key(KeyMapping k, boolean down) {
        if (down == HELD.contains(k)) return;
        if (down) HELD.add(k); else HELD.remove(k);
        k.setDown(down);
        if (down) click(k);
    }

    /** As if it was pressed once. */
    static void click(KeyMapping k) { KeyMapping.click(InputConstants.getKey(k.saveString())); }

    static void release() {
        for (KeyMapping k : Set.copyOf(HELD)) key(k, false);
        for (Side s : Side.values()) for (int i = 0; i < 2; i++) power(s, i, false);
        sprint = false;
    }

    private static void power(Side side, int slot, boolean down) {
        if (POWER[side.ordinal()][slot] == down) return;
        POWER[side.ordinal()][slot] = down;
        if (down) PowerInput.vrPress(side, slot == 1); else PowerInput.vrRelease(side, slot == 1);
    }

    /** Has this hand a power for that button, and is it free for it? */
    private static boolean ready(LocalPlayer p, Side side, int slot) {
        Loadout l = Loadout.of(p);
        return l.powers() && l.selected(side, slot == 1) != null && p.getItemInHand(VR.handOf(p, side)).isEmpty() && !p.isShiftKeyDown() && !p.isSpectator();
    }

    /** What all controllers together want this tick. */
    static final class Wants {
        float x, y;
        int slot;
        boolean jump, sneak, sprint, leftUses;
        /** For each hand its two buttons: its powers, or else hitting and using. */
        final boolean[][] power = new boolean[2][2];
    }

    private static void hand(LocalPlayer p, Side side, Wants w, boolean[] vanilla) {
        for (int slot = 0; slot < 2; slot++) {
            boolean down = w.power[side.ordinal()][slot], on = POWER[side.ordinal()][slot];
            int does = slot == 0 && !(w.leftUses && side == Side.LEFT) ? 0 : 1;
            if (down && !on && !vanillaHeld(does) && ready(p, side, slot) && !(slot == 1 && PowerInput.atUsableBlock(p))) { power(side, slot, true); continue; }
            if (!down) power(side, slot, false);
            else if (!on) vanilla[does] = true;
        }
    }

    private static boolean vanillaHeld(int slot) { Minecraft mc = Minecraft.getInstance(); return HELD.contains(slot == 0 ? mc.options.keyAttack : mc.options.keyUse); }

    private static Held.Board board() { for (Held h : Wii.all()) if (h.board() != null) return h.board(); return null; }

    /** Every tick, before the powers are worked out. */
    public static void tick(Minecraft mc) {
        boolean hands = Wii.playing(), pads = !dev.herovr.client.VRClient.active() && PadInput.any();
        Held.Board board = dev.herovr.client.VRClient.active() ? null : board();
        if (!hands && !pads && board == null) { if (used) release(); used = false; return; }
        used = true;
        Side main = null;
        for (Side s : Side.values()) if (Wii.has(s) && (main == null || mc.player != null && s == Side.of(mc.player.getMainArm()))) main = s;
        if (mc.screen != null || mc.player == null) {
            release();
            if (hands) screen(mc, main);
            if (pads && mc.screen != null) PadInput.screen(mc);
            return;
        }
        dragging = -1;
        LocalPlayer p = mc.player;
        Wants w = new Wants();
        lookX = lookY = 0;
        if (hands) hands(mc, main, w);
        if (pads && mc.screen == null) PadInput.world(mc, p, w);
        if (mc.screen != null) return;
        if (board != null && board.on()) { w.x += board.x(); w.y += board.y(); w.jump |= board.jump(); w.sprint |= board.y() > 0.95; }
        boolean[] vanilla = new boolean[2];
        for (Side side : Side.values()) hand(p, side, w, vanilla);
        if (w.slot != 0) p.getInventory().selected = Math.floorMod(p.getInventory().selected + w.slot, 9);
        key(mc.options.keyUp, w.y > 0.35);
        key(mc.options.keyDown, w.y < -0.35);
        key(mc.options.keyLeft, w.x < -0.35);
        key(mc.options.keyRight, w.x > 0.35);
        key(mc.options.keySprint, w.sprint);
        key(mc.options.keyJump, w.jump);
        key(mc.options.keyShift, w.sneak);
        key(mc.options.keyAttack, vanilla[0]);
        key(mc.options.keyUse, vanilla[1]);
        if (hands) gestures(p);
    }

    private static boolean used;
    /** The main hand's stick, if the other hand has one to walk with. */
    private static float lookX, lookY;

    private static void hands(Minecraft mc, Side main, Wants w) {
        boolean two = Wii.has(main.opposite()), stick = false;
        for (Side s : Side.values()) if (Wii.state(s) != null) stick |= Wii.state(s).nunchuk();
        boolean walks = two && Wii.state(main.opposite()) != null && Wii.state(main.opposite()).nunchuk();
        float x = 0, y = 0;
        for (Side side : Side.values()) {
            Held r = Wii.remote(side);
            if (r == null) continue;
            Remote.State s = r.now();
            int hit = r.pressed(), down = s.buttons() | hit;
            w.power[side.ordinal()][0] |= (down & Remote.B) != 0;
            w.power[side.ordinal()][1] |= (down & Remote.A) != 0;
            if (s.nunchuk()) {
                if (side == main && walks) { lookX = s.stickX(); lookY = s.stickY(); } else { x += s.stickX(); y += s.stickY(); }
                if (two) { w.jump |= (down & Remote.Z) != 0; w.sneak |= (down & Remote.C) != 0; }
                else {
                    w.power[side.opposite().ordinal()][0] |= (down & Remote.Z) != 0;
                    w.power[side.opposite().ordinal()][1] |= (down & Remote.C) != 0;
                }
            }
            w.jump |= (down & Remote.ONE) != 0;
            if (side != main || !two && !stick) { // it's what walks
                x += ((down & Remote.RIGHT) != 0 ? 1 : 0) - ((down & Remote.LEFT) != 0 ? 1 : 0);
                y += ((down & Remote.UP) != 0 ? 1 : 0) - ((down & Remote.DOWN) != 0 ? 1 : 0);
            } else {
                w.jump |= (down & Remote.UP) != 0;
                w.sneak |= (down & Remote.DOWN) != 0;
                w.slot += ((hit & Remote.RIGHT) != 0 ? 1 : 0) - ((hit & Remote.LEFT) != 0 ? 1 : 0);
            }
            if (home(r, side, s)) { mc.setScreen(new PauseScreen(true)); return; }
            if ((hit & Remote.PLUS) != 0) click(side == main ? Keys.WHEEL : Keys.GEAR);
            if ((hit & Remote.MINUS) != 0) click(side == main ? mc.options.keyInventory : Keys.SUIT);
            if ((hit & Remote.TWO) != 0) { if (side == main) click(Keys.POWERS); else sprint = !sprint; }
        }
        if (Math.abs(y) < 0.3) sprint = false;
        w.x += x;
        w.y += y;
        w.sprint |= sprint || stick && Math.hypot(x, y) > 0.92 && y > 0.5;
    }

    /** Home: true once when it was only tapped. Held, the remote's middle is set anew. */
    private static boolean home(Held r, Side side, Remote.State s) {
        int i = side.ordinal();
        if ((s.buttons() & Remote.HOME) != 0) {
            if (++HOME[i] == 12) { r.centre(); r.rumble(0.12f); }
            return false;
        }
        boolean tap = HOME[i] > 0 && HOME[i] < 12;
        HOME[i] = 0;
        return tap;
    }

    // ---------------------------------------------------------------- menus: it's the mouse

    private static double lastX = -1, lastY = -1;
    private static int dragging = -1;

    private static void screen(Minecraft mc, Side main) {
        Screen screen = mc.screen;
        if (screen == null) return;
        for (Side side : Side.values()) {
            Held r = Wii.remote(side);
            if (r == null) continue;
            Remote.State s = r.now();
            int hit = r.pressed();
            if (home(r, side, s) || screen instanceof WheelScreen && (hit & Remote.PLUS) != 0) { if (screen.shouldCloseOnEsc()) screen.onClose(); return; }
            if (screen instanceof WheelScreen w && (hit & (Remote.A | Remote.B)) != 0) { w.choose(side, (hit & Remote.B) == 0); return; }
            if (side != main) continue;
            for (int button = 0; button < 2; button++) {
                int bit = button == 0 ? Remote.A : Remote.B;
                if (button(mc, screen, button, (hit & bit) != 0, (s.buttons() & bit) != 0)) return;
            }
            int roll = ((hit & Remote.UP) != 0 ? 1 : 0) - ((hit & Remote.DOWN) != 0 ? 1 : 0);
            if (roll != 0) screen.mouseScrolled(guiX(mc), guiY(mc), 0, roll);
        }
    }

    static double guiX(Minecraft mc) { return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth(); }
    static double guiY(Minecraft mc) { return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight(); }

    /** A mouse button for this screen. True when that led somewhere else. */
    static boolean button(Minecraft mc, Screen screen, int button, boolean hit, boolean down) {
        if (hit && dragging < 0) { dragging = button; screen.mouseClicked(guiX(mc), guiY(mc), button); if (mc.screen != screen) return true; }
        if (dragging == button && !down) { dragging = -1; screen.mouseReleased(guiX(mc), guiY(mc), button); return mc.screen != screen; }
        return false;
    }

    /** Puts the mouse there. */
    static void mouse(Minecraft mc, double x, double y) {
        var win = mc.getWindow();
        x = Mth.clamp(x, 1, win.getScreenWidth() - 2);
        y = Mth.clamp(y, 1, win.getScreenHeight() - 2);
        double ox = mc.mouseHandler.xpos(), oy = mc.mouseHandler.ypos();
        GLFW.glfwSetCursorPos(win.getWindow(), x, y);
        ((dev.herovr.mixin.MouseSpot) mc.mouseHandler).herovr$x(x);
        ((dev.herovr.mixin.MouseSpot) mc.mouseHandler).herovr$y(y);
        if (dragging < 0 || mc.screen == null) return;
        double k = (double) win.getGuiScaledWidth() / win.getScreenWidth();
        mc.screen.mouseDragged(x * k, y * k, dragging, (x - ox) * k, (y - oy) * k);
    }

    /** Every picture: moves the mouse in menus, and turns your view when you point towards the edge. */
    public static void frame(Minecraft mc, float ticks) {
        if (!dev.herovr.client.VRClient.active()) PadInput.frame(mc, ticks);
        if (!Wii.playing()) return;
        LocalPlayer p = mc.player;
        Side main = p == null ? Side.RIGHT : Side.of(p.getMainArm());
        if (!Wii.has(main)) main = main.opposite();
        Remote.State s = Wii.state(main);
        if (s == null) return;
        if (mc.screen != null) {
            var win = mc.getWindow();
            double w = win.getScreenWidth(), h = win.getScreenHeight();
            double x = Mth.clamp(w / 2 + s.yaw() / 40 * w, 1, w - 2), y = Mth.clamp(h / 2 - s.pitch() / 26 * h, 1, h - 2);
            if (Math.hypot(x - lastX, y - lastY) < 1.2) return; // so a real mouse can still be used
            if (lastX >= 0) { x = Mth.lerp(0.6, mc.mouseHandler.xpos(), x); y = Mth.lerp(0.6, mc.mouseHandler.ypos(), y); }
            lastX = x;
            lastY = y;
            mouse(mc, x, y);
            return;
        }
        lastX = -1;
        if (p == null || mc.isPaused()) return;
        if (lookX != 0 || lookY != 0) { // two sticks: this one looks around
            float turn = HeroConfig.WII_TURN.get().floatValue() * Math.min(ticks, 2);
            p.turn(lookX * Math.abs(lookX) * 11 * turn / 0.15, -lookY * Math.abs(lookY) * 7 * turn / 0.15);
            return;
        }
        long t = net.minecraft.Util.getMillis();
        if (Math.abs(s.yaw() - stillYaw) + Math.abs(s.pitch() - stillPitch) > 0.4 || s.buttons() != 0) { stillYaw = s.yaw(); stillPitch = s.pitch(); movedAt = t; }
        if (t - movedAt > 6000) return; // it lies on the table: the mouse has your view
        if (Drawing.steady() || PowerInput.waiting(main) || s.spin() > 220 || Math.abs(s.pitch()) > 55) return; // that's a move, not a look
        float k = Math.min(ticks, 2), dy = edge(s.yaw(), 13, 28) * 7 * HeroConfig.WII_TURN.get().floatValue() * k;
        // up and down your view goes along with your hand, and is level again when that is
        float want = -Mth.clamp((Math.abs(s.pitch()) - 8) * 1.25f, 0, 70) * Math.signum(s.pitch()), dx = (want - p.getXRot()) * Math.min(1, 0.13f * k);
        if (Math.abs(dy) + Math.abs(dx) > 0.001) p.turn(dy / 0.15, dx / 0.15);
    }

    private static float stillYaw, stillPitch;
    private static long movedAt;

    /** 0 inside the middle, up to 1 far outside it. */
    private static float edge(float a, float in, float out) {
        float k = Mth.clamp((Math.abs(a) - in) / (out - in), 0, 1);
        return k * k * Math.signum(a);
    }

    // ---------------------------------------------------------------- moves without a button

    private static final int[] WAIT = new int[2], UP = new int[2];
    private static int clap;

    /** Punches and slams with strength bracers, swings with the axe and the hammer, and calling them back with your hand up. */
    private static void gestures(LocalPlayer p) {
        Loadout l = Loadout.of(p);
        if (clap > 0) clap--;
        Vec3[] v = new Vec3[2];
        for (Side s : Side.values()) { v[s.ordinal()] = Wii.velocity(p, s); if (WAIT[s.ordinal()] > 0) WAIT[s.ordinal()]--; }
        boolean strong = l.powers() && (l.provides(Abilities.POWER_PUNCH, Side.LEFT) || l.provides(Abilities.POWER_PUNCH, Side.RIGHT));
        if (strong && clap == 0 && Wii.has(Side.LEFT) && Wii.has(Side.RIGHT)) {
            Vec3 r = Vec3.directionFromRotation(0, p.getYRot() + 90);
            if (v[0].dot(r) > 0.09 && v[1].dot(r) < -0.09) { // towards each other
                clap = 20;
                WAIT[0] = WAIT[1] = 10;
                Aim a = Wii.hand(p, Side.LEFT, 1), b = Wii.hand(p, Side.RIGHT, 1);
                send(2, l.provides(Abilities.POWER_PUNCH, Side.LEFT) ? Side.LEFT : Side.RIGHT, a.pos().lerp(b.pos(), 0.5), p.getLookAngle(), (v[0].length() + v[1].length()) * 2);
                return;
            }
        }
        boolean allUp = HeroMeter.mine >= HeroMeter.FULL;
        for (Side side : Side.values()) {
            Remote.State s = Wii.state(side);
            int i = side.ordinal();
            if (s == null) continue;
            allUp &= s.pitch() > 62;
            Aim h = Wii.hand(p, side, 1);
            var worn = l.gear(GearSlot.wrist(side));
            boolean hammer = worn.is(ModContent.MJOLNIR.get()), axe = worn.is(ModContent.STORM_AXE.get());
            UP[i] = s.pitch() > 58 && s.spin() < 90 && PowerInput.active(side) == null ? UP[i] + 1 : 0;
            boolean out = axe && l.isOn(Abilities.AXE_THROW) || hammer && (l.isOn(Abilities.HAMMER_THROW) || l.isOn(Abilities.HAMMER_TUCK));
            boolean calls = out || worn.isEmpty() && dev.herovr.ability.Hammer.side(p) == null && p.getItemInHand(VR.handOf(p, side)).isEmpty();
            if (calls && UP[i] == 10) {
                PacketDistributor.sendToServer(new Net.Gesture(axe ? 5 : 6, side, h.pos(), h.dir(), 1));
                if (out) Wii.rumble(side, 0.2f, 1);
            }
            double speed = v[i].length();
            if (WAIT[i] > 0 || speed < 0.1 || PowerInput.active(side) != null || PowerInput.waiting(side) || !p.getItemInHand(VR.handOf(p, side)).isEmpty()) continue;
            Vec3 way = v[i].scale(1 / speed);
            if ((hammer || axe) && l.powers() && !out && speed > 0.13) { WAIT[i] = 9; send(4, side, h.pos(), way.scale(0.4).add(h.dir()).normalize(), (speed - 0.13) / 0.25 + 0.3); }
            else if (l.powers() && l.provides(Abilities.POWER_PUNCH, side)) {
                if (way.y < -0.75) { WAIT[i] = 16; send(1, side, h.pos(), way, (speed - 0.13) / 0.2); }
                else if (way.dot(h.dir()) > 0.5) { WAIT[i] = 8; send(0, side, h.pos(), h.dir(), (speed - 0.06) / 0.12); }
            }
        }
        if (allUp && UP[Wii.has(Side.RIGHT) ? 1 : 0] == 24) HeroVRClient.surge(p);
    }

    private static void send(int kind, Side side, Vec3 pos, Vec3 dir, double strength) {
        Wii.rumble(side, 0.1f, 1);
        PacketDistributor.sendToServer(new Net.Gesture(kind, side, pos, dir, (float) Math.clamp(strength, 0.15, 1)));
    }

    // ---------------------------------------------------------------- hitting and using goes where you point

    private static float yaw, pitch, yawO, pitchO;
    private static boolean borrowed;

    private static Side pointing(LocalPlayer p) { Side m = Side.of(p.getMainArm()); return Wii.has(m) ? m : m.opposite(); }

    /** For as long as the game works out what you hit, you look where your main hand points. */
    public static void borrow() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (borrowed || p == null || !Wii.playing() || mc.screen != null) return;
        Remote.State s = Wii.state(pointing(p));
        if (s == null) return;
        borrowed = true;
        yaw = p.getYRot(); pitch = p.getXRot(); yawO = p.yRotO; pitchO = p.xRotO;
        p.setYRot(yaw + s.yaw()); p.yRotO = yawO + s.yaw();
        p.setXRot(Mth.clamp(pitch - s.pitch(), -90, 90)); p.xRotO = Mth.clamp(pitchO - s.pitch(), -90, 90);
    }

    public static void giveBack() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!borrowed) return;
        borrowed = false;
        if (p == null) return;
        p.setYRot(yaw); p.setXRot(pitch); p.yRotO = yawO; p.xRotO = pitchO;
    }
}
