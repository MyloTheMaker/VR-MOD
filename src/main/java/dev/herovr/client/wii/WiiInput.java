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
    private static void click(KeyMapping k) { KeyMapping.click(InputConstants.getKey(k.saveString())); }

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

    /** A hand's two buttons: its powers, or else hitting and using. */
    private static void hand(Minecraft mc, LocalPlayer p, Side side, boolean first, boolean second, boolean[] vanilla) {
        for (int slot = 0; slot < 2; slot++) {
            boolean down = slot == 0 ? first : second, on = POWER[side.ordinal()][slot];
            if (down && !on && !vanillaHeld(slot) && ready(p, side, slot) && !(slot == 1 && PowerInput.atUsableBlock(p))) { power(side, slot, true); continue; }
            if (!down) power(side, slot, false);
            else if (!on) vanilla[slot] = true;
        }
    }

    private static boolean vanillaHeld(int slot) { Minecraft mc = Minecraft.getInstance(); return HELD.contains(slot == 0 ? mc.options.keyAttack : mc.options.keyUse); }

    /** Every tick, before the powers are worked out. */
    public static void tick(Minecraft mc) {
        if (!Wii.playing()) { if (!HELD.isEmpty()) release(); return; }
        Side main = null;
        for (Side s : Side.values()) if (Wii.has(s) && (main == null || mc.player != null && s == Side.of(mc.player.getMainArm()))) main = s;
        if (mc.screen != null || mc.player == null) { release(); screen(mc, main); return; }
        dragging = -1;
        LocalPlayer p = mc.player;
        boolean two = Wii.has(main.opposite()), stick = false, wii = false;
        for (Side s : Side.values()) if (Wii.state(s) != null) stick |= Wii.state(s).nunchuk();
        float x = 0, y = 0;
        boolean jump = false, sneak = false;
        boolean[] vanilla = new boolean[2];
        for (Side side : Side.values()) {
            Remote r = Wii.remote(side);
            if (r == null) continue;
            Remote.State s = r.now();
            int hit = r.pressed(), down = s.buttons() | hit;
            hand(mc, p, side, (down & Remote.B) != 0, (down & Remote.A) != 0, vanilla);
            if (s.nunchuk()) {
                x += s.stickX();
                y += s.stickY();
                if (two) { jump |= (down & Remote.Z) != 0; sneak |= (down & Remote.C) != 0; }
                else hand(mc, p, side.opposite(), (down & Remote.Z) != 0, (down & Remote.C) != 0, vanilla);
            }
            jump |= (down & Remote.ONE) != 0;
            if (side != main || !two && !stick) { // it's what walks
                x += ((down & Remote.RIGHT) != 0 ? 1 : 0) - ((down & Remote.LEFT) != 0 ? 1 : 0);
                y += ((down & Remote.UP) != 0 ? 1 : 0) - ((down & Remote.DOWN) != 0 ? 1 : 0);
            } else {
                jump |= (down & Remote.UP) != 0;
                sneak |= (down & Remote.DOWN) != 0;
                int turn = ((hit & Remote.RIGHT) != 0 ? 1 : 0) - ((hit & Remote.LEFT) != 0 ? 1 : 0);
                if (turn != 0) p.getInventory().selected = Math.floorMod(p.getInventory().selected + turn, 9);
            }
            if (home(r, side, s)) { if ((mc.screen == null)) mc.setScreen(new PauseScreen(true)); return; }
            if ((hit & Remote.PLUS) != 0) click(side == main ? Keys.WHEEL : Keys.GEAR);
            if ((hit & Remote.MINUS) != 0) click(side == main ? mc.options.keyInventory : Keys.SUIT);
            if ((hit & Remote.TWO) != 0) { if (side == main) click(Keys.POWERS); else sprint = !sprint; }
        }
        if (Math.abs(y) < 0.3) sprint = false;
        key(mc.options.keyUp, y > 0.35);
        key(mc.options.keyDown, y < -0.35);
        key(mc.options.keyLeft, x < -0.35);
        key(mc.options.keyRight, x > 0.35);
        key(mc.options.keySprint, sprint || stick && Math.hypot(x, y) > 0.92 && y > 0.5);
        key(mc.options.keyJump, jump);
        key(mc.options.keyShift, sneak);
        key(mc.options.keyAttack, vanilla[0]);
        key(mc.options.keyUse, vanilla[1]);
        gestures(p);
    }

    /** Home: true once when it was only tapped. Held, the remote's middle is set anew. */
    private static boolean home(Remote r, Side side, Remote.State s) {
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
            Remote r = Wii.remote(side);
            if (r == null) continue;
            Remote.State s = r.now();
            int hit = r.pressed();
            if (home(r, side, s) || screen instanceof WheelScreen && (hit & Remote.PLUS) != 0) { if (screen.shouldCloseOnEsc()) screen.onClose(); return; }
            if (screen instanceof WheelScreen w && (hit & (Remote.A | Remote.B)) != 0) { w.choose(side, (hit & Remote.B) == 0); return; }
            if (side != main) continue;
            var win = mc.getWindow();
            double mx = mc.mouseHandler.xpos() * win.getGuiScaledWidth() / win.getScreenWidth(), my = mc.mouseHandler.ypos() * win.getGuiScaledHeight() / win.getScreenHeight();
            for (int button = 0; button < 2; button++) {
                int bit = button == 0 ? Remote.A : Remote.B;
                if ((hit & bit) != 0 && dragging < 0) { dragging = button; screen.mouseClicked(mx, my, button); if (mc.screen != screen) return; }
                if (dragging == button && (s.buttons() & bit) == 0) { dragging = -1; screen.mouseReleased(mx, my, button); if (mc.screen != screen) return; }
            }
            int roll = ((hit & Remote.UP) != 0 ? 1 : 0) - ((hit & Remote.DOWN) != 0 ? 1 : 0);
            if (roll != 0) screen.mouseScrolled(mx, my, 0, roll);
        }
    }

    /** Every picture: moves the mouse in menus, and turns your view when you point towards the edge. */
    public static void frame(Minecraft mc, float ticks) {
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
            double ox = mc.mouseHandler.xpos(), oy = mc.mouseHandler.ypos();
            lastX = x;
            lastY = y;
            GLFW.glfwSetCursorPos(win.getWindow(), x, y);
            ((dev.herovr.mixin.MouseSpot) mc.mouseHandler).herovr$x(x);
            ((dev.herovr.mixin.MouseSpot) mc.mouseHandler).herovr$y(y);
            if (dragging >= 0) { double k = (double) win.getGuiScaledWidth() / w; mc.screen.mouseDragged(x * k, y * k, dragging, (x - ox) * k, (y - oy) * k); }
            return;
        }
        lastX = -1;
        if (p == null || mc.isPaused()) return;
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
