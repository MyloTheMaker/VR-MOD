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
        float lastYaw;
        double turned;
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
        s.lastYaw = p.getYRot();
        s.turned = 0;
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
            s.turned += Mth.wrapDegrees(p.getYRot() - s.lastYaw);
            s.lastYaw = p.getYRot();
            pt = new double[]{s.turned / 40, -p.getXRot() / 40};
            off = p.getEyePosition().add(p.getLookAngle().scale(1.6)).subtract(p.position());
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
        Spell now = match(s);
        if (now != s.looksLike) {
            s.looksLike = now;
            if (now != null) {
                p.displayClientMessage(now.displayName(), true);
                VRClient.rumble(side, 0.05f, 0.7f);
            }
        } else VRClient.rumble(side, 0.03f, 0.12f);
    }

    private static Spell match(Stroke s) {
        double[][] d = s.pts.toArray(new double[0][]);
        return d.length < 4 || Pattern.length(d) < 0.25 ? null : Spells.recognize(d);
    }

    public static void finish(LocalPlayer p, Side side) {
        Stroke s = STROKES[side.ordinal()];
        if (!s.on) return;
        s.on = false;
        Spell spell = match(s);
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

    public static void clear() { for (Stroke s : STROKES) s.on = false; }

    public static void render(PoseStack pose, MultiBufferSource buffers, Camera camera, LocalPlayer p, float partial) {
        int glow = 0;
        for (Side side : Side.values()) {
            Stroke s = STROKES[side.ordinal()];
            if (!s.on || s.trail.size() < 2) continue;
            if (glow == 0) glow = GearItem.glow(Loadout.of(p), GearSlot.TOME, 0xBE78FF);
            Vec3 at = p.getPosition(partial);
            float width = s.hand ? 0.007f * VRClient.worldScale() : 0.012f;
            boolean known = s.looksLike != null;
            for (int i = 1; i < s.trail.size(); i++) {
                Vec3 a = at.add(s.trail.get(i - 1)), b = at.add(s.trail.get(i));
                Beams.ribbon(buffers, pose, camera, a, b, width * (known ? 2.2f : 1.6f), 0x60000000 | glow);
                Beams.ribbon(buffers, pose, camera, a, b, width * 0.7f, known ? 0xFFFFFFFF : 0xD0000000 | glow);
            }
        }
    }
}
