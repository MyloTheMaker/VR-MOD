package dev.herovr.client.mech;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.herovr.suit.MechMode.Part;
import dev.herovr.suit.MechMode.Piece;
import dev.herovr.suit.MechMode.Way;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The plating of a mechanical suit: an ordinary 64x64 skin (any skin works) on a body a bit bigger than yours, cut into
 * twelve hollow pieces that can be drawn one by one, or pixel by pixel. Everything is measured in skin pixels from where
 * the body part turns, like the player model, so +Y is down and -Z is the front.
 */
final class Shell {
    private Shell() {}

    /** A flat stretch of the skin. Its pixel (i, j) starts at o + i * a + j * b. */
    private record Face(float[] o, float[] a, float[] b, float[] n, int u, int v, int w, int h, boolean outer, float[][] when) {
        float at(int axis, float i, float j) { return o[axis] + a[axis] * i + b[axis] * j; }
    }

    /** How many orders the pixels can come in. Has to be before the pieces are built. */
    private static final int ORDERS = Way.values().length - Way.CHEST.ordinal();

    private static final Map<Piece, List<Face>> WIDE = new EnumMap<>(Piece.class), SLIM = new EnumMap<>(Piece.class);

    static { build(WIDE, 4); build(SLIM, 3); }

    private static void build(Map<Piece, List<Face>> to, int arm) {
        for (Piece q : Piece.values()) to.put(q, new ArrayList<>());
        box(to, Part.HEAD, -4, -8, -4, 8, 8, 8, 0, 0, 32, 0, 4);
        box(to, Part.BODY, -4, 0, -2, 8, 12, 4, 16, 16, 16, 32, 4);
        // thin-armed skins are stretched to the same armor
        box(to, Part.ARM_R, -3, -2, -2, 4, 12, 4, 40, 16, 40, 32, arm);
        box(to, Part.ARM_L, -1, -2, -2, 4, 12, 4, 32, 48, 48, 48, arm);
        box(to, Part.LEG_R, -2, 0, -2, 4, 12, 4, 0, 16, 0, 32, 4);
        box(to, Part.LEG_L, -2, 0, -2, 4, 12, 4, 16, 48, 0, 48, 4);
    }

    private static Piece piece(Part p, int face, float y, float z, int row) {
        return switch (p) {
            case HEAD -> face == 0 && row >= 1 ? Piece.MASK : Piece.HELMET;
            case BODY -> z < 0 ? Piece.CHEST : Piece.BACKPLATE;
            case ARM_R -> y < 4 ? Piece.SHOULDER_R : Piece.GAUNTLET_R;
            case ARM_L -> y < 4 ? Piece.SHOULDER_L : Piece.GAUNTLET_L;
            case LEG_R -> y < 6 ? Piece.THIGH_R : Piece.BOOT_R;
            case LEG_L -> y < 6 ? Piece.THIGH_L : Piece.BOOT_L;
        };
    }

    /** px: how many pixels wide its picture is (limbs of thin skins have 3 for a width of 4). */
    private static void box(Map<Piece, List<Face>> to, Part part, float x, float y, float z, int w, int h, int d, int u, int v, int u2, int v2, int arm) {
        boolean limb = part == Part.ARM_L || part == Part.ARM_R;
        int pw = limb ? arm : w;
        float sx = w / (float) pw;
        for (int layer = 0; layer < 2; layer++) {
            float g = (part == Part.HEAD ? 0.62f : 0.42f) + layer * 0.38f; // clear of the outer layer of your own skin
            int U = layer == 0 ? u : u2, V = layer == 0 ? v : v2;
            Object[][] faces = { // corner, along the picture, down the picture, out, picture
                {new float[]{x, y, z}, new float[]{sx, 0, 0}, new float[]{0, 1, 0}, new float[]{0, 0, -1}, new int[]{U + d, V + d, pw, h}},
                {new float[]{x + w, y, z + d}, new float[]{-sx, 0, 0}, new float[]{0, 1, 0}, new float[]{0, 0, 1}, new int[]{U + 2 * d + pw, V + d, pw, h}},
                {new float[]{x, y, z + d}, new float[]{0, 0, -1}, new float[]{0, 1, 0}, new float[]{-1, 0, 0}, new int[]{U, V + d, d, h}},
                {new float[]{x + w, y, z}, new float[]{0, 0, 1}, new float[]{0, 1, 0}, new float[]{1, 0, 0}, new int[]{U + d + pw, V + d, d, h}},
                {new float[]{x, y, z + d}, new float[]{sx, 0, 0}, new float[]{0, 0, -1}, new float[]{0, -1, 0}, new int[]{U + d, V, pw, d}},
                {new float[]{x, y + h, z + d}, new float[]{sx, 0, 0}, new float[]{0, 0, -1}, new float[]{0, 1, 0}, new int[]{U + d + pw, V, pw, d}}};
            float[] mid = {x + w / 2f, y + h / 2f, z + d / 2f}, grow = {(w + 2 * g) / w, (h + 2 * g) / h, (d + 2 * g) / d};
            for (int f = 0; f < 6; f++) {
                float[] o = (float[]) faces[f][0], a = (float[]) faces[f][1], b = (float[]) faces[f][2], n = (float[]) faces[f][3];
                int[] t = (int[]) faces[f][4];
                // which pixels belong to which piece: always a rectangle
                Map<Piece, int[]> parts = new EnumMap<>(Piece.class);
                for (int i = 0; i < t[2]; i++) for (int j = 0; j < t[3]; j++) {
                    float cy = o[1] + a[1] * (i + 0.5f) + b[1] * (j + 0.5f), cz = o[2] + a[2] * (i + 0.5f) + b[2] * (j + 0.5f);
                    int[] r = parts.computeIfAbsent(piece(part, f, cy, cz, j), k -> new int[]{99, 99, 0, 0});
                    r[0] = Math.min(r[0], i); r[1] = Math.min(r[1], j); r[2] = Math.max(r[2], i + 1); r[3] = Math.max(r[3], j + 1);
                }
                for (var e : parts.entrySet()) {
                    int[] r = e.getValue();
                    int pwide = r[2] - r[0], phigh = r[3] - r[1];
                    float[] o2 = new float[3], a2 = new float[3], b2 = new float[3];
                    float[][] when = new float[ORDERS][pwide * phigh];
                    for (int c = 0; c < 3; c++) {
                        o2[c] = mid[c] + (o[c] + a[c] * r[0] + b[c] * r[1] - mid[c]) * grow[c];
                        a2[c] = a[c] * grow[c];
                        b2[c] = b[c] * grow[c];
                    }
                    for (int i = 0; i < pwide; i++) for (int j = 0; j < phigh; j++) {
                        float px = o[0] + a[0] * (r[0] + i + 0.5f) + b[0] * (r[1] + j + 0.5f), py = o[1] + a[1] * (r[0] + i + 0.5f) + b[1] * (r[1] + j + 0.5f), pz = o[2] + a[2] * (r[0] + i + 0.5f) + b[2] * (r[1] + j + 0.5f);
                        for (int k = 0; k < ORDERS; k++) when[k][i + j * pwide] = when(Way.values()[Way.CHEST.ordinal() + k], part, e.getKey(), px, py, pz, (t[0] + r[0] + i) * 31 + (t[1] + r[1] + j) * 57) + layer * 0.05f;
                    }
                    to.get(e.getKey()).add(new Face(o2, a2, b2, n, t[0] + r[0], t[1] + r[1], pwide, phigh, layer == 1, when));
                }
            }
        }
    }

    private static float noise(int seed) {
        int h = seed * 0x9E3779B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        return (h >>> 13 & 1023) / 1023f;
    }

    /** When it gets to a pixel (0 to 1). x, y, z in the body part, like everything here. */
    private static float when(Way way, Part part, Piece q, float x, float y, float z, int seed) {
        float n = noise(seed), tall = switch (part) { case ARM_L, ARM_R -> y + 2; case LEG_L, LEG_R -> y + 12; default -> y; }; // -8 = top of the head, 24 = the soles
        float d = switch (way) {
            // out from the middle of the chest, round to the back, down the limbs, and up over the face last
            case CHEST -> (switch (part) {
                case BODY -> (float) Math.hypot(x, y - 4) + (z + 2) * 1.5f;
                case ARM_L, ARM_R -> 6 + (y + 2) * 1.15f;
                case LEG_L, LEG_R -> 9 + y * 1.1f;
                case HEAD -> q == Piece.MASK ? 15 + Math.abs(x) * 0.5f - y * 0.7f : 7 + -y * 1.1f - z * 0.3f;
            } + (n - 0.5f) * 4) / 25;
            // up in fingers that run ahead of the rest
            case CREEP -> (24 - tall) / 36 + 0.13f * (float) Math.sin(x * 1.9 + z * 2.3 + part.ordinal() * 2) + (n - 0.5f) * 0.05f;
            case FLICKER -> n;
            case RISE -> (24 - tall) / 34 + 0.04f * (float) Math.sin(x * 1.3 + z) + (n - 0.5f) * 0.1f;
            case STRIKE -> (tall + 8) / 35 + (n - 0.5f) * 0.16f;
            // whole crystals at a time
            case GROW -> (24 - tall) / 42 + 0.3f * noise((int) Math.floor((x + 20) / 2.6) * 7 + (int) Math.floor((tall + 20) / 2.6) * 131 + (int) Math.floor((z + 20) / 2.6) * 1777 + part.ordinal() * 9176);
            // from the hands, in threads
            case SPIN -> switch (part) {
                case ARM_L, ARM_R -> (10 - y) / 12 * 0.42f;
                case BODY -> 0.4f + y / 12 * 0.25f;
                case LEG_L, LEG_R -> 0.6f + y / 12 * 0.3f;
                case HEAD -> 0.55f - y / 8 * 0.33f;
            } + 0.05f * (float) Math.sin((x + z) * 3 + y * 2);
            default -> 0;
        };
        return Math.clamp(d, 0.01f, 0.93f);
    }

    /** About when a piece is covered. */
    static float covered(Piece q, Way way) {
        float sum = 0;
        int n = 0;
        for (Face f : WIDE.get(q)) for (float v : f.when[way.ordinal() - Way.CHEST.ordinal()]) { sum += v; n++; }
        return sum / Math.max(1, n);
    }

    static final float ALL = Float.NaN;

    /** swarm: ALL, or how far the pixels have come (0 to 1). color is what fresh ones glow in. */
    static void draw(Piece q, PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation skin, boolean slim, @Nullable ResourceLocation glow, Way way, float swarm, int color) {
        PoseStack.Pose at = pose.last();
        List<Face> faces = (slim ? SLIM : WIDE).get(q);
        boolean all = Float.isNaN(swarm), slime = way == Way.CREEP;
        int order = all ? 0 : way.ordinal() - Way.CHEST.ordinal();
        float pop = switch (way) { case CREEP -> 1.5f; case GROW -> 1.9f; case FLICKER -> 0.1f; case SPIN -> 0.4f; default -> 0.75f; }, lasts = way == Way.GROW ? 0.16f : way == Way.RISE ? 0.2f : 0.09f;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
        for (Face f : faces) {
            if (all) { quad(vc, at, f, 0, 0, f.w, f.h, light); continue; }
            for (int j = 0; j < f.h; j++) for (int i = 0; i < f.w; i++) if (swarm >= f.when[order][i + j * f.w] + 0.05f) quad(vc, at, f, i, j, i + 1, j + 1, light);
        }
        if (!all) {
            VertexConsumer hot = buffers.getBuffer(RenderType.debugQuads());
            for (Face f : faces) if (!f.outer) for (int j = 0; j < f.h; j++) for (int i = 0; i < f.w; i++) {
                float age = (swarm - f.when[order][i + j * f.w]) / lasts;
                if (age < 0 || age > 1) continue;
                // it pops out, white, and cools down to the plating
                float out = 0.15f + pop * (1 - age), k = slime ? 0 : way == Way.RISE ? (1 - age) * 0.6f : 1 - age;
                int c = (int) (255 * Math.min(1, 1.6f * (1 - age) + 0.1f)) << 24;
                for (int s = 0; s <= 16; s += 8) c |= (int) ((color >> s & 255) + (255 - (color >> s & 255)) * k * k) << s;
                for (int[] p : CORNERS) hot.addVertex(at, (f.at(0, i + p[0], j + p[1]) + f.n[0] * out) / 16, (f.at(1, i + p[0], j + p[1]) + f.n[1] * out) / 16, (f.at(2, i + p[0], j + p[1]) + f.n[2] * out) / 16).setColor(c);
            }
        }
        if (glow != null && all) {
            VertexConsumer g = buffers.getBuffer(RenderType.entityTranslucentEmissive(glow));
            for (Face f : faces) quad(g, at, f, 0, 0, f.w, f.h, LightTexture.FULL_BRIGHT);
        }
    }

    private static final int[][] CORNERS = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};

    private static void quad(VertexConsumer vc, PoseStack.Pose at, Face f, int i0, int j0, int i1, int j1, int light) {
        for (int[] p : CORNERS) {
            int i = p[0] == 0 ? i0 : i1, j = p[1] == 0 ? j0 : j1;
            vc.addVertex(at, f.at(0, i, j) / 16, f.at(1, i, j) / 16, f.at(2, i, j) / 16).setColor(-1).setUv((f.u + i) / 64f, (f.v + j) / 64f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, f.n[0], f.n[1], f.n[2]);
        }
    }
}
