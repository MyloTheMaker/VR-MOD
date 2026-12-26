package dev.herovr.client.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.ability.Ability;
import dev.herovr.client.VRClient;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.vr.Aim;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * The wheel in VR, two ways. Grab your chest and it opens in front of you and stays there: point at an icon with either
 * hand (or reach for it) and squeeze to give it to that hand; squeeze anywhere else to close it. Or the quick way:
 * squeeze your other wrist, move your hand towards an icon and let go.
 */
public final class VrWheel {
    private VrWheel() {}

    private static final double DEAD = 0.055;

    private static boolean open, stays;
    /** Only for the quick way: the hand that points, and whose ability it picks. */
    private static Side finger, target;
    /** Opened with the grip alone: you're picking for the grip. */
    private static boolean second;
    private static List<WheelEntry> entries = List.of();
    /** Relative to the player, so it comes along when you move. */
    private static Vec3 center;
    private static Vec3 right, up;
    /** What each hand is on, and where on the wheel it points (null = nowhere near). */
    private static final int[] HOVER = {-1, -1};
    private static final double[][] SPOT = new double[2][];
    private static float[] grow = new float[0], lastGrow = grow;
    private static int age, idle;

    public static boolean isOpen() { return open; }
    public static boolean stays() { return open && stays; }

    private static double radius() { return stays ? 0.21 : 0.15; }

    private static void begin(LocalPlayer p, Vec3 at, Vec3 from, boolean stay, Side... sides) {
        stays = stay;
        entries = WheelEntry.list(p, sides);
        center = at.subtract(p.position());
        Vec3 away = at.subtract(from).normalize();
        right = away.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        up = right.cross(away).normalize();
        HOVER[0] = HOVER[1] = -1;
        SPOT[0] = SPOT[1] = null;
        grow = new float[entries.size()];
        lastGrow = grow;
        age = idle = 0;
        open = true;
        p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.2f, 1.6f);
    }

    /** The quick way. finger = the hand that points, target = the side whose ability you're picking. */
    public static boolean open(Side finger, Side target) {
        LocalPlayer p = Minecraft.getInstance().player;
        Aim hand = VRClient.hand(finger), head = VRClient.head();
        if (p == null || hand == null || head == null || hand.pos().distanceToSqr(head.pos()) < 1e-4) return false;
        VrWheel.finger = finger;
        VrWheel.target = target;
        second = dev.herovr.client.Grip.only(finger);
        begin(p, hand.pos(), head.pos(), false, target);
        return true;
    }

    /** The chest way: in front of your face, and it stays. */
    public static boolean openFront() {
        LocalPlayer p = Minecraft.getInstance().player;
        Aim head = VRClient.head();
        if (p == null || head == null) return false;
        Vec3 fwd = new Vec3(head.dir().x, 0, head.dir().z);
        if (fwd.lengthSqr() < 1e-4) return false;
        float s = VRClient.worldScale();
        begin(p, head.pos().add(fwd.normalize().scale(0.55 * s)).add(0, -0.12 * s, 0), head.pos(), true, Side.values());
        return true;
    }

    public static void close(boolean choose) {
        if (!open) return;
        open = false;
        LocalPlayer p = Minecraft.getInstance().player;
        if (choose && !stays && p != null && HOVER[finger.ordinal()] >= 0) choose(p, HOVER[finger.ordinal()], target, second);
    }

    /** A squeeze while the staying wheel is open. */
    public static void squeeze(LocalPlayer p, Side side) {
        int i = HOVER[side.ordinal()];
        open = false;
        if (i < 0) {
            p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.15f, 0.8f);
            return;
        }
        Ability a = entries.get(i).ability();
        boolean fits = a == null || !a.handed || Loadout.of(p).provides(a, side);
        choose(p, i, fits ? side : side.opposite(), dev.herovr.client.Grip.only(side)); // it's on the other wrist: then that's the hand you mean
    }

    private static void choose(LocalPlayer p, int i, Side side, boolean second) {
        if (i >= entries.size()) return;
        entries.get(i).choose(p, second, side);
        VRClient.rumble(side, 0.1f, 1f);
        p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.35f, 1.2f);
    }

    public static void tick() {
        if (!open) return;
        age++;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !VRClient.standing() || Minecraft.getInstance().screen != null) { open = false; return; }
        boolean any = false;
        for (Side side : Side.values()) {
            int i = side.ordinal();
            Aim hand = VRClient.hand(side);
            if (hand == null || (!stays && side != finger)) { HOVER[i] = -1; SPOT[i] = null; continue; }
            SPOT[i] = spot(p, hand);
            int now = -1;
            if (SPOT[i] != null) {
                double d = Math.hypot(SPOT[i][0], SPOT[i][1]);
                if (d > DEAD && (!stays || d < radius() + 0.09))
                    now = Math.floorMod((int) Math.round(Math.atan2(SPOT[i][0], SPOT[i][1]) / (Math.PI * 2) * entries.size()), entries.size());
            }
            if (now != HOVER[i] && now >= 0) VRClient.rumble(side, 0.03f, 0.5f);
            HOVER[i] = now;
            any |= now >= 0;
        }
        idle = any ? 0 : idle + 1;
        if (stays && idle > 300) open = false; // forgotten about
        lastGrow = grow.clone();
        for (int i = 0; i < grow.length; i++) grow[i] += ((HOVER[0] == i || HOVER[1] == i ? 1 : 0) - grow[i]) * 0.45f;
    }

    /** Where a hand is on the wheel {right, up}: where it points, or where it is once it has reached the wheel. */
    private static double[] spot(LocalPlayer p, Aim hand) {
        double s = VRClient.worldScale();
        Vec3 d = hand.pos().subtract(p.position().add(center)).scale(1 / s), back = right.cross(up);
        double depth = d.dot(back);
        if (stays && depth > 0.03) {
            double along = -hand.dir().dot(back);
            if (along < 0.15) return null;
            d = d.add(hand.dir().scale(depth / along));
        }
        return new double[]{d.dot(right), d.dot(up)};
    }

    public static void render(MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!open || p == null) return;
        Loadout l = Loadout.of(p);
        float in = Math.min(1, (age + partial) / 5f);
        in = 1 - (1 - in) * (1 - in) * (1 - in);
        float s = VRClient.worldScale() * in;
        Vec3 at = VRClient.feet(p, partial).add(center).subtract(camera.getPosition());
        Vec3 back = right.cross(up);
        // x = right, y = down, z = towards you: the same way round as text on a sign
        Matrix4f m = new Matrix4f(
            (float) right.x, (float) right.y, (float) right.z, 0,
            (float) -up.x, (float) -up.y, (float) -up.z, 0,
            (float) back.x, (float) back.y, (float) back.z, 0,
            (float) at.x, (float) at.y, (float) at.z, 1).scale(s);
        int n = entries.size();
        double turn = (1 - in) * -0.9; // spins into place
        VertexConsumer bg = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        for (int i = 0; i < n; i++) {
            float[] c = place(i, n, turn);
            float g = Mth.lerp(partial, lastGrow[i], grow[i]), r = 0.028f + 0.01f * g;
            boolean lit = target(l, entries.get(i));
            octagon(bg, m, c[0], c[1], r + 0.003f, g > 0.3f ? 0xE07FE9FF : lit ? 0xC0419DB5 : 0x80404C58);
            octagon(bg, m, c[0], c[1], r, g > 0.3f ? 0xF02B8FB0 : lit ? 0xD0265468 : 0xC0141A22);
        }
        for (Side side : Side.values()) {
            double[] spot = SPOT[side.ordinal()];
            if (spot != null && Math.hypot(spot[0], spot[1]) < radius() + 0.12) octagon(bg, m, (float) spot[0], (float) -spot[1], 0.005f, side == Side.LEFT ? 0xFF7FE9FF : 0xFFFFC46B);
        }
        buffers.endBatch();
        for (int i = 0; i < n; i++) {
            float[] c = place(i, n, turn);
            float r = 0.021f + 0.009f * Mth.lerp(partial, lastGrow[i], grow[i]);
            VertexConsumer vc = buffers.getBuffer(RenderType.textSeeThrough(entries.get(i).icon()));
            vc.addVertex(m, c[0] - r, c[1] - r, 0.002f).setColor(-1).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
            vc.addVertex(m, c[0] - r, c[1] + r, 0.002f).setColor(-1).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
            vc.addVertex(m, c[0] + r, c[1] + r, 0.002f).setColor(-1).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
            vc.addVertex(m, c[0] + r, c[1] - r, 0.002f).setColor(-1).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
        }
        // which hand has what
        if (stays) for (int i = 0; i < n; i++) {
            Ability a = entries.get(i).ability();
            if (a == null || !a.handed) continue;
            float[] c = place(i, n, turn);
            String left = entries.get(i).mark(l, Side.LEFT), right = entries.get(i).mark(l, Side.RIGHT);
            if (left != null) text(mc, buffers, m, Component.literal(left), c[0] - 0.024f, c[1] + 0.02f, 0.0018f, 0xFF7FE9FF, 0);
            if (right != null) text(mc, buffers, m, Component.literal(right), c[0] + 0.024f, c[1] + 0.02f, 0.0018f, 0xFFFFC46B, 0);
        }
        int h = HOVER[0] >= 0 ? HOVER[0] : HOVER[1];
        Component title = h >= 0 ? entries.get(h).name(l)
            : Component.translatable(stays ? "wheel.herovr.vr_help" : target == Side.LEFT ? "wheel.herovr.left" : "wheel.herovr.right");
        var lines = h >= 0 && stays ? mc.font.getSplitter().splitLines(entries.get(h).description(), 230, net.minecraft.network.chat.Style.EMPTY) : java.util.List.<net.minecraft.network.chat.FormattedText>of();
        float more = Math.max(0, lines.size() - 1) * 0.015f;
        text(mc, buffers, m, title, 0, (float) -(radius() + 0.08) - more, 0.0026f, 0xFFFFFFFF, 0x80000000);
        for (int i = 0; i < lines.size(); i++) text(mc, buffers, m, Component.literal(lines.get(i).getString()), 0, (float) -(radius() + 0.05) - more + i * 0.015f, 0.0014f, 0xFFB8C4CC, 0x60000000);
        buffers.endBatch();
    }

    private static boolean target(Loadout l, WheelEntry e) { return stays ? e.lit(l, Side.LEFT) || e.lit(l, Side.RIGHT) : e.lit(l, target); }

    private static void text(Minecraft mc, MultiBufferSource buffers, Matrix4f m, Component t, float x, float y, float size, int color, int back) {
        PoseStack pose = new PoseStack();
        pose.last().pose().set(m);
        pose.translate(x, y, 0.003);
        pose.scale(size, size, size);
        mc.font.drawInBatch(t, -mc.font.width(t) / 2f, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, back, LightTexture.FULL_BRIGHT);
    }

    private static float[] place(int i, int n, double turn) {
        double a = i * Math.PI * 2 / n + turn;
        return new float[]{(float) (Math.sin(a) * radius()), (float) (-Math.cos(a) * radius())};
    }

    /** Rounder than a square, still only quads. */
    private static void octagon(VertexConsumer vc, Matrix4f m, float x, float y, float r, int color) {
        float k = r * 0.42f;
        quad(vc, m, x - k, y - r, x - k, y + r, x + k, y + r, x + k, y - r, color);
        quad(vc, m, x - r, y - k, x - r, y + k, x - k, y + r, x - k, y - r, color);
        quad(vc, m, x + k, y - r, x + k, y + r, x + r, y + k, x + r, y - k, color);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color) {
        vc.addVertex(m, x0, y0, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, x1, y1, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, x2, y2, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, x3, y3, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }
}
