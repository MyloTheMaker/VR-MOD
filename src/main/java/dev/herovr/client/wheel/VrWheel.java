package dev.herovr.client.wheel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * The wheel in VR: a ring of icons floating around your hand. Touch your other wrist and squeeze, move your hand
 * towards an icon, let go. Letting go in the middle changes nothing.
 */
public final class VrWheel {
    private VrWheel() {}

    private static final double RADIUS = 0.15, DEAD = 0.055;

    private static boolean open;
    private static Side finger, target;
    private static List<WheelEntry> entries = List.of();
    /** Relative to the player, so it comes along when you move. */
    private static Vec3 center;
    private static Vec3 right, up;
    private static int hover = -1, age;

    public static boolean isOpen() { return open; }

    /** finger = the hand that points, target = the side whose ability you're picking. */
    public static boolean open(Side finger, Side target) {
        LocalPlayer p = Minecraft.getInstance().player;
        Aim hand = VRClient.hand(finger), head = VRClient.head();
        if (p == null || hand == null || head == null) return false;
        VrWheel.finger = finger;
        VrWheel.target = target;
        entries = WheelEntry.list(p, target);
        center = hand.pos().subtract(p.position());
        Vec3 away = hand.pos().subtract(head.pos());
        away = away.lengthSqr() < 1e-4 ? head.dir() : away.normalize();
        right = away.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
        up = right.cross(away).normalize();
        hover = -1;
        age = 0;
        open = true;
        p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.2f, 1.6f);
        return true;
    }

    public static void close(boolean choose) {
        if (!open) return;
        open = false;
        LocalPlayer p = Minecraft.getInstance().player;
        if (choose && p != null && hover >= 0 && hover < entries.size()) {
            entries.get(hover).choose(p, target);
            VRClient.rumble(target, 0.1f, 1f);
            p.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.35f, 1.2f);
        }
    }

    public static void tick() {
        if (!open) return;
        age++;
        LocalPlayer p = Minecraft.getInstance().player;
        Aim hand = VRClient.hand(finger);
        if (p == null || hand == null || Minecraft.getInstance().screen != null) { close(false); return; }
        Vec3 d = hand.pos().subtract(p.position().add(center)).scale(1 / VRClient.worldScale());
        double x = d.dot(right), y = d.dot(up);
        int now = -1;
        if (Math.sqrt(x * x + y * y) > DEAD)
            now = Math.floorMod((int) Math.round(Math.atan2(x, y) / (Math.PI * 2) * entries.size()), entries.size());
        if (now != hover && now >= 0) VRClient.rumble(finger, 0.03f, 0.5f);
        hover = now;
    }

    public static void render(MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (!open || p == null) return;
        Loadout l = Loadout.of(p);
        float s = VRClient.worldScale() * Math.min(1, (age + partial) / 3f);
        Vec3 at = p.getPosition(partial).add(center).subtract(camera.getPosition());
        Vec3 back = right.cross(up);
        // x = right, y = down, z = towards you: the same way round as text on a sign
        Matrix4f m = new Matrix4f(
            (float) right.x, (float) right.y, (float) right.z, 0,
            (float) -up.x, (float) -up.y, (float) -up.z, 0,
            (float) back.x, (float) back.y, (float) back.z, 0,
            (float) at.x, (float) at.y, (float) at.z, 1).scale(s);
        int n = entries.size();
        VertexConsumer bg = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        for (int i = 0; i < n; i++) {
            float[] c = place(i, n);
            float r = i == hover ? 0.036f : 0.028f;
            panel(bg, m, c[0], c[1], r, i == hover ? 0xE02B8FB0 : entries.get(i).lit(l, target) ? 0xC0265468 : 0xA0141A22);
        }
        buffers.endBatch();
        for (int i = 0; i < n; i++) {
            float[] c = place(i, n);
            float r = i == hover ? 0.031f : 0.024f;
            VertexConsumer vc = buffers.getBuffer(RenderType.textSeeThrough(entries.get(i).icon()));
            vc.addVertex(m, c[0] - r, c[1] - r, 0.002f).setColor(-1).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
            vc.addVertex(m, c[0] - r, c[1] + r, 0.002f).setColor(-1).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
            vc.addVertex(m, c[0] + r, c[1] + r, 0.002f).setColor(-1).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
            vc.addVertex(m, c[0] + r, c[1] - r, 0.002f).setColor(-1).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
        }
        Component title = hover >= 0 ? entries.get(hover).name(l)
            : Component.translatable(target == Side.LEFT ? "wheel.herovr.left" : "wheel.herovr.right");
        PoseStack text = new PoseStack();
        text.last().pose().set(m);
        text.translate(0, -(RADIUS + 0.075), 0.002);
        text.scale(0.0026f, 0.0026f, 0.0026f);
        mc.font.drawInBatch(title, -mc.font.width(title) / 2f, 0, 0xFFFFFFFF, false, text.last().pose(), buffers,
            Font.DisplayMode.SEE_THROUGH, 0x80000000, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
    }

    private static float[] place(int i, int n) {
        double a = i * Math.PI * 2 / n;
        return new float[]{(float) (Math.sin(a) * RADIUS), (float) (-Math.cos(a) * RADIUS)};
    }

    private static void panel(VertexConsumer vc, Matrix4f m, float x, float y, float r, int color) {
        vc.addVertex(m, x - r, y - r, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, x - r, y + r, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, x + r, y + r, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        vc.addVertex(m, x + r, y - r, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }
}
