package dev.herovr.client.magic;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.client.Beams;
import dev.herovr.client.PowerInput;
import dev.herovr.client.VRClient;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.magic.Pattern;
import dev.herovr.magic.Spell;
import dev.herovr.magic.Spells;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Drawing spells: hold the button and move your hand (flat screen: look around), and let go to cast. The drawing is
 * flattened onto an upright sheet in front of where you faced when you began, then matched against every spell.
 */
public final class Drawing {
    private Drawing() {}

    private static final class Stroke {
        boolean on;
        Vec3 right;
        double turned, tilted;
        /** Where a Wii Remote pointed when it began. */
        dev.herovr.client.wii.Remote.State from;
        boolean hand;
        /** On the sheet: x right, y up. In blocks with real hands, in tens of degrees without. */
        final List<double[]> pts = new ArrayList<>();
        /** Where the glow goes, relative to you. */
        final List<Vec3> trail = new ArrayList<>();
        Spell looksLike;
    }

    private static final Stroke[] STROKES = {new Stroke(), new Stroke()};

    public static void start(LocalPlayer p, Side side) {
        Stroke s = STROKES[side.ordinal()];
        s.pts.clear();
        s.trail.clear();
        s.looksLike = null;
        s.hand = VRClient.standing();
        Aim head = VRClient.head();
        Vec3 look = head != null ? head.dir() : p.getLookAngle();
        Vec3 r = new Vec3(-look.z, 0, look.x);
        s.right = r.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : r.normalize();
        s.turned = s.tilted = 0;
        s.from = dev.herovr.client.wii.Wii.state(side);
        if (!s.hand && !steady()) { yaw = p.getYRot(); pitch = p.getXRot(); }
        s.on = true;
        p.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.25f, 1.8f);
        add(p, side, s);
    }

    private static void add(LocalPlayer p, Side side, Stroke s) {
        Vec3 off;
        double[] pt;
        if (s.hand) {
            Aim a = VRClient.hand(side);
            if (a == null) return;
            off = a.pos().subtract(p.position());
            pt = new double[]{off.dot(s.right) / VRClient.worldScale(), off.y / VRClient.worldScale()};
        } else {
            pt = new double[]{s.turned / 40, -s.tilted / 40};
            off = Vec3.ZERO;
        }
        if (!s.pts.isEmpty()) {
            double[] l = s.pts.get(s.pts.size() - 1);
            if (Math.hypot(pt[0] - l[0], pt[1] - l[1]) < 0.008) return; // holding still
        }
        if (s.pts.size() < 400) { s.pts.add(pt); s.trail.add(off); }
    }

    public static void tick(LocalPlayer p, Side side) {
        Stroke s = STROKES[side.ordinal()];
        if (!s.on) return;
        int before = s.pts.size();
        add(p, side, s);
        if (s.pts.size() == before) return;
        Spell now = match(p, s);
        if (now != s.looksLike) {
            s.looksLike = now;
            if (now != null) {
                p.displayClientMessage(now.displayName(), true);
                VRClient.rumble(side, 0.05f, 0.7f);
            }
        } else VRClient.rumble(side, 0.03f, 0.12f);
    }

    private static Spell match(LocalPlayer p, Stroke s) {
        double[][] d = s.pts.toArray(new double[0][]);
        return d.length < 4 || Pattern.length(d) < 0.25 ? null : Spells.recognize(p, d);
    }

    public static void finish(LocalPlayer p, Side side) {
        Stroke s = STROKES[side.ordinal()];
        if (!s.on) return;
        s.on = false;
        Spell spell = match(p, s);
        if (spell == null) {
            if (s.pts.size() > 4) {
                p.displayClientMessage(Component.translatable("message.herovr.no_spell"), true);
                p.playSound(SoundEvents.FIRE_EXTINGUISH, 0.2f, 1.8f);
            }
            return;
        }
        // your hand ends up pointing anywhere after a big shape, so then it goes where you look instead
        Aim aim = PowerInput.aim(p, side), head = VRClient.head();
        Vec3 look = head != null ? head.dir() : p.getLookAngle();
        Vec3 dir = aim.dir().dot(look) > 0.8 ? aim.dir() : look;
        PacketDistributor.sendToServer(new Net.Cast(spell.id(), side, aim.pos(), dir));
    }

    /** Where you looked when you started drawing with the mouse. Your view stays there and the mouse draws. */
    private static float yaw, pitch;

    /** Is the mouse drawing right now? */
    public static boolean steady() { return STROKES[0].on && !STROKES[0].hand || STROKES[1].on && !STROKES[1].hand; }
    /** Where the drawing has got to, for the hand that draws it: {right, up}. */
    public static double[] tip(Side side) {
        Stroke s = STROKES[side.ordinal()];
        return s.on ? new double[]{Mth.clamp(s.turned / 40, -1.4, 1.4), Mth.clamp(-s.tilted / 40, -1.2, 1.2)} : new double[2];
    }

    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }

    /** Every frame: turns mouse movement into drawing instead of looking. */
    public static void frame(LocalPlayer p) {
        if (!steady()) return;
        float dx = Mth.wrapDegrees(p.getYRot() - yaw), dy = p.getXRot() - pitch;
        for (Side side : Side.values()) {
            Stroke s = STROKES[side.ordinal()];
            if (!s.on || s.hand) continue;
            var wii = s.from == null ? null : dev.herovr.client.wii.Wii.state(side);
            if (wii != null) { // the remote draws, not your view
                double t = Mth.wrapDegrees(wii.yaw() - s.from.yaw()), d = s.from.pitch() - wii.pitch();
                boolean moved = Math.abs(t - s.turned) + Math.abs(d - s.tilted) > 0.05;
                s.turned = t;
                s.tilted = d;
                if (moved) add(p, side, s);
                continue;
            }
            s.turned += dx;
            s.tilted += dy;
            if (dx != 0 || dy != 0) add(p, side, s);
        }
        p.setYRot(yaw); p.setXRot(pitch);
        p.yRotO = p.yHeadRot = p.yHeadRotO = yaw;
        p.xRotO = pitch;
    }

    /** The mouse drawing, in the middle of the screen. */
    public static void overlay(GuiGraphics g, LocalPlayer p) {
        for (Side side : Side.values()) {
            Stroke s = STROKES[side.ordinal()];
            if (!s.on || s.hand) continue;
            int glow = GearItem.glow(Loadout.of(p), GearSlot.TOME, 0xBE78FF), cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
            boolean known = s.looksLike != null;
            double[][] pts = s.pts.toArray(new double[0][]);
            if (pts.length < 2) continue;
            int n = (int) Math.min(700, Math.max(2, Pattern.length(pts) * 70));
            double[][] dots = Pattern.resample(pts, n);
            for (int pass = 0; pass < 2; pass++) for (double[] d : dots) {
                int x = cx + (int) Math.round(d[0] * 70), y = cy - (int) Math.round(d[1] * 70);
                if (pass == 0) g.fill(x - 2, y - 2, x + 3, y + 3, 0x40000000 | glow);
                else g.fill(x - 1, y - 1, x + 1, y + 1, known ? 0xFFFFFFFF : 0xFF000000 | glow);
            }
            if (known) g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font, s.looksLike.displayName(), cx, cy + 62, 0xFFFFFFFF);
        }
    }

    public static void clear() { for (Stroke s : STROKES) s.on = false; }

    public static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, LocalPlayer p, float partial) {
        int glow = 0;
        for (Side side : Side.values()) {
            Stroke s = STROKES[side.ordinal()];
            if (!s.on || !s.hand || s.trail.size() < 2) continue;
            if (glow == 0) glow = GearItem.glow(Loadout.of(p), GearSlot.TOME, 0xBE78FF);
            Vec3 at = VRClient.feet(p, partial);
            float width = s.hand ? 0.007f * VRClient.worldScale() : 0.012f;
            boolean known = s.looksLike != null;
            Aim live = VRClient.renderHand(side); // right up to your hand, between ticks
            if (live != null) Beams.ribbon(buffers, pose, camera, at.add(s.trail.get(s.trail.size() - 1)), live.pos(), width * 0.7f, 0xD0000000 | glow);
            for (int i = 1; i < s.trail.size(); i++) {
                Vec3 a = at.add(s.trail.get(i - 1)), b = at.add(s.trail.get(i));
                Beams.ribbon(buffers, pose, camera, a, b, width * (known ? 2.2f : 1.6f), 0x60000000 | glow);
                Beams.ribbon(buffers, pose, camera, a, b, width * 0.7f, known ? 0xFFFFFFFF : 0xD0000000 | glow);
            }
        }
    }
}
