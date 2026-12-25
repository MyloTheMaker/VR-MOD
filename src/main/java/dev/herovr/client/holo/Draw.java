package dev.herovr.client.holo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What holograms are made of: flat colored shapes and text that always faces you, in the world. */
final class Draw {
    final PoseStack pose;
    final MultiBufferSource buffers;
    final Camera camera;
    final Vec3 cam, right, up, look;
    private final Matrix4f m;

    Draw(PoseStack pose, MultiBufferSource buffers, Camera camera) {
        this.pose = pose;
        this.buffers = buffers;
        this.camera = camera;
        cam = camera.getPosition();
        look = new Vec3(camera.getLookVector());
        up = new Vec3(camera.getUpVector());
        right = look.cross(up);
        m = pose.last().pose();
    }

    static int alpha(int color, double a) { return (int) Math.clamp((color >>> 24) * a, 0, 255) << 24 | color & 0xFFFFFF; }
    static int solid(int color, int a) { return a << 24 | color & 0xFFFFFF; }

    /** through: also seen through walls. */
    void quad(boolean through, int color, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        if (color >>> 24 < 4) return;
        VertexConsumer vc = buffers.getBuffer(through ? RenderType.textBackgroundSeeThrough() : RenderType.debugQuads());
        // the see-through kind only shows its front, so it gets two
        for (Vec3 v : through ? new Vec3[]{a, b, c, d, d, c, b, a} : new Vec3[]{a, b, c, d}) {
            vc.addVertex(m, (float) (v.x - cam.x), (float) (v.y - cam.y), (float) (v.z - cam.z)).setColor(color);
            if (through) vc.setLight(LightTexture.FULL_BRIGHT);
        }
    }

    void line(boolean through, Vec3 a, Vec3 b, double width, int color) {
        Vec3 side = b.subtract(a).cross(a.subtract(cam));
        if (side.lengthSqr() < 1e-12) return;
        side = side.normalize().scale(width);
        quad(through, color, a.add(side), a.subtract(side), b.subtract(side), b.add(side));
    }

    /** A rectangle facing you: x and y from the middle at, in blocks. */
    void rect(boolean through, Vec3 at, double x0, double y0, double x1, double y1, int color) {
        quad(through, color, at.add(right.scale(x0)).add(up.scale(y0)), at.add(right.scale(x0)).add(up.scale(y1)), at.add(right.scale(x1)).add(up.scale(y1)), at.add(right.scale(x1)).add(up.scale(y0)));
    }

    /** align: 0 = starts there, 0.5 = middle, 1 = ends there. size = height of a line in blocks. */
    void text(boolean through, String s, Vec3 at, double size, float align, int color) {
        Font font = Minecraft.getInstance().font;
        if (color >>> 24 < 8 || s.isEmpty()) return;
        float k = (float) (size / 9);
        pose.pushPose();
        pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
        pose.mulPose(camera.rotation());
        pose.scale(k, -k, k);
        font.drawInBatch(Component.literal(s), -font.width(s) * align, -4, color, false, pose.last().pose(), buffers, through ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** Points on a circle: a and b span its plane. */
    static Vec3 round(Vec3 c, Vec3 a, Vec3 b, double angle, double r) { return c.add(a.scale(Math.cos(angle) * r)).add(b.scale(Math.sin(angle) * r)); }

    void circle(boolean through, Vec3 c, Vec3 a, Vec3 b, double r, double width, int n, int color) {
        for (int i = 0; i < n; i++) line(through, round(c, a, b, i * Math.PI * 2 / n, r), round(c, a, b, (i + 1) * Math.PI * 2 / n, r), width, color);
    }
}
