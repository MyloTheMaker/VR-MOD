package dev.herovr.client.mech;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.client.Beams;
import dev.herovr.client.GearRender;
import dev.herovr.client.HeldLooks;
import dev.herovr.client.VRClient;
import dev.herovr.client.anim.Anims;
import dev.herovr.client.suit.SuitLooks;
import dev.herovr.entity.MechEntity;
import dev.herovr.gear.GearItem;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.gear.Side;
import dev.herovr.suit.MechItem;
import dev.herovr.suit.MechMode;
import dev.herovr.suit.MechMode.Part;
import dev.herovr.suit.MechMode.Piece;
import dev.herovr.suit.MechState;
import dev.herovr.suit.SuitItem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Mechanical suits on people: plating (Shell) plus bits that stick out (models/worn/mech_*), and all four ways of getting
 * it on. Pieces that are on you go on the player model and on your own arms; pieces still in the air are drawn in the world.
 */
public final class MechLooks {
    private MechLooks() {}

    private static ModelResourceLocation model(String n) { return ModelResourceLocation.standalone(HeroVR.id("worn/" + n)); }
    /** The bits that stick out, one kind of each per build: models/worn/(build)_part_(piece). */
    private static final String[] BUILDS = {"mech", "titan", "shard", "ronin", "arsenal", "skyhawk", "leviathan", "excavator", "railgun", "clockwork", "rampage", "blight", "brute", "hive", "remedy", "thunder", "bones"}, BITS = {"helmet", "chest", "back", "shoulder", "gauntlet", "boot", "light"};
    private static final Map<String, ModelResourceLocation> BIT = new java.util.HashMap<>();
    static { for (String b : BUILDS) for (String x : BITS) BIT.put(b + x, model(b + "_part_" + x)); }
    private static final ModelResourceLocation CASE = model("mech_part_case"), FAN = model("titan_part_fan"),
        BARRELS = model("arsenal_part_barrels"), TURBINE = model("skyhawk_part_turbine"), WING = model("skyhawk_part_wing"), PROPELLER = model("leviathan_part_propeller"),
        BORE = model("excavator_part_bore"), COIL = model("railgun_part_coil"), GEAR = model("clockwork_part_gear"), COG = model("clockwork_part_cog"), KEY = model("clockwork_part_key"), HEAP = model("bones_part_heap"), HEAP_ARM = model("bones_part_heap_arm");
    /** A bony hand, wrist down: here on the pieces that climb, and in client/GraveHands. */
    public static final ModelResourceLocation HAND = model("bones_part_hand");
    public static final List<ModelResourceLocation> MODELS;
    static { var all = new java.util.ArrayList<>(BIT.values()); all.add(CASE); all.add(HAND); all.addAll(List.of(FAN, BARRELS, TURBINE, WING, PROPELLER, BORE, COIL, GEAR, COG, KEY, HEAP, HEAP_ARM)); MODELS = List.copyOf(all); }

    /** Which bits a suit has. Null: smooth all over. */
    private static String build(MechMode m) {
        return switch (m) { case SYMBIOTE, PHANTOM -> null; case TITAN -> "titan"; case MAGMA, CRYSTAL -> "shard"; case RONIN, STORM -> "ronin";
            case ARSENAL, SKYHAWK, LEVIATHAN, EXCAVATOR, RAILGUN, CLOCKWORK, RAMPAGE, BLIGHT, BRUTE, HIVE, REMEDY, THUNDER, BONES -> m.name().toLowerCase(java.util.Locale.ROOT); default -> "mech"; };
    }

    /** Skins with a second picture of what glows. */
    private static final Set<String> GLOWING = Set.of("bones", "vanguard", "courier", "scatter", "swarm", "symbiote", "titan", "phantom", "magma", "storm", "crystal", "weaver", "ronin", "arsenal", "skyhawk", "leviathan", "excavator", "railgun", "clockwork", "rampage", "blight", "brute", "hive", "remedy", "thunder");

    // ---------------------------------------------------------------- how far everyone is

    private static final class Seen { MechState state = MechState.OFF; float age; float plate, plateLast, wings, wingsLast, heap, heapLast;
        /** Per piece: 1 = on, less = somebody threw it and it's on its way back. */
        final float[] back = new float[Piece.values().length]; { java.util.Arrays.fill(back, 1); } }
    private static final Map<Player, Seen> SEEN = new WeakHashMap<>();

    private static Seen seen(Player p) { return SEEN.computeIfAbsent(p, k -> new Seen()); }

    public static void clear() { SEEN.clear(); }

    public static void tick(Minecraft mc) {
        for (Player p : mc.level.players()) {
            MechState now = p.getData(ModContent.MECH);
            Seen s = seen(p);
            if (now != s.state) { // the first look tells when it began, then your own clock counts
                s.state = now;
                s.age = Mth.clamp(mc.level.getGameTime() - now.start(), 0, 200);
            } else s.age++;
            s.wingsLast = s.wings;
            s.wings += ((p.onGround() || p.isInWater() ? 0 : 1) - s.wings) * 0.25f;
            s.heapLast = s.heap;
            s.heap = Mth.clamp(s.heap + (Loadout.of(p).isOn(Abilities.OSSUARY) ? 0.07f : -0.1f), 0, 1);
            int out = p.getData(ModContent.BONES_OUT);
            for (int i = 0; i < s.back.length; i++) s.back[i] = (out & 1 << i) != 0 ? 0 : Math.min(1, s.back[i] + 1 / 22f);
            s.plateLast = s.plate;
            s.plate = Mth.clamp(s.plate + (Loadout.of(p).isOn(Abilities.FACEPLATE) ? 0.2f : -0.2f), 0, 1);
        }
    }

    /** What to draw: the suit and how many ticks along it is (full = all on). */
    private record Now(ItemStack stack, MechMode mode, float t, boolean full) {}

    private static Now now(Player p, Loadout l, float partial) {
        if (l.isOn(Abilities.SHADE_FORM)) return null;
        if (l.armored()) { ItemStack s = l.own(GearSlot.SUIT); MechMode m = ((MechItem) s.getItem()).mode; return new Now(s, m, m.total, true); }
        Seen s = seen(p);
        if (s.state.phase() == MechState.NONE || !(s.state.stack().getItem() instanceof MechItem m)) return null;
        return new Now(s.state.stack(), m.mode, s.state.time(s.age + partial), false);
    }

    /** The bulky ones are so much bigger than you that you'd show in their joints. */
    public static boolean fills(Player p) {
        Loadout l = SuitLooks.loadout(p);
        return l.armored() && l.own(GearSlot.SUIT).getItem() instanceof MechItem m && (m.mode.bulk() > 0.4f || m.mode == MechMode.BONES && seen(p).heap > 0.5f);
    }

    /** Is there any of it on that arm yet? */
    public static boolean on(Player p, Side side) {
        Now n = now(p, Loadout.of(p), 0);
        return n != null && (n.full || n.mode.way.pixels() || n.mode == MechMode.SENTRY || n.mode.amount(side == Side.RIGHT ? Piece.GAUNTLET_R : Piece.GAUNTLET_L, n.t) > 0);
    }

    // ---------------------------------------------------------------- one piece

    private record Look(ResourceLocation skin, boolean slim, ResourceLocation glow) {}

    private static Look look(ItemStack stack) {
        String name = MechItem.skin(stack);
        PlayerSkin s = SuitLooks.resolve(name);
        if (s == null) { name = ((MechItem) stack.getItem()).plating(); s = SuitLooks.resolve(name); } // still on its way
        String own = name.startsWith("herovr:") ? name.substring(7) : "";
        return new Look(s.texture(), s.model() == PlayerSkin.Model.SLIM, GLOWING.contains(own) ? HeroVR.id("textures/suit/" + own + "_glow.png") : null);
    }

    /** pose: where the body part turns, +Y down. swarm: Shell.ALL or how far the pixels are. */
    private static void piece(Piece q, ItemStack stack, Look look, PoseStack pose, MultiBufferSource buffers, int light, float swarm) {
        float big = stack.getItem() instanceof MechItem m ? m.mode.bulk() + (m.mode == MechMode.BONES ? 0.62f * heaped : 0) : 0;
        if (big > 0) {
            pose.pushPose();
            bulk(q, pose, big);
            one(q, stack, look, pose, buffers, light, swarm);
            pose.popPose();
        } else one(q, stack, look, pose, buffers, light, swarm);
    }

    /** Your own arm has to stay where your hand is, so it only gets thicker. */
    private static boolean ownArm;

    /** A titan isn't built like you: huge arms and shoulders, a barrel of a chest, thick legs and a small head sunk into it. */
    private static void bulk(Piece q, PoseStack pose, float f) {
        int side = q.name().endsWith("_R") ? -1 : 1;
        switch (q.part) {
            case HEAD -> pose.scale(1 + 0.04f * f, 1 + 0.02f * f, 1 + 0.08f * f); // beside the rest that's small, and your own has to fit in
            case BODY -> { pose.translate(0, -0.6f * f / 16, 0); pose.scale(1 + 0.4f * f, 1 + 0.06f * f, 1 + 0.75f * f); }
            case ARM_L, ARM_R -> {
                boolean low = q == Piece.GAUNTLET_L || q == Piece.GAUNTLET_R;
                if (!ownArm) pose.translate(side * 4.6f * f / 16, (low ? 0.6f : -0.6f) * f / 16, 0);
                float w = 1 + (low ? 0.5f : 0.3f) * f, mid = side / 16f;
                pose.translate(mid, 0, 0);
                pose.scale(w, ownArm ? 1 : 1 + (low ? 0.16f : 0.2f) * f, 1 + (low ? 0.6f : 0.45f) * f);
                pose.translate(-mid, 0, 0);
            }
            case LEG_L, LEG_R -> {
                boolean low = q == Piece.BOOT_L || q == Piece.BOOT_R;
                pose.translate(side * 2.5f * f / 16, 0, 0);
                pose.scale(1 + (low ? 0.22f : 0.12f) * f, 1, 1 + (low ? 0.5f : 0.45f) * f);
            }
        }
    }

    /** For whoever is being drawn: how far open the wings are, and whether the guns are going. */
    private static float spread = 0.4f;
    private static boolean firing;
    /** How many more bones than usual, 0 to 1. */
    private static float heaped;
    private static float heap(Player p, float partial) { Seen s = seen(p); float h = Mth.lerp(partial, s.heapLast, s.heap); return h * h * (3 - 2 * h); }

    /** A part that turns. x, y, z: its middle, from the middle of the model it's on. Speed in degrees a millisecond. */
    private static void spin(ItemStack stack, ModelResourceLocation m, Axis axis, float x, float y, float z, float sx, float sy, double speed, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        pose.scale(sx, sy, 1);
        pose.mulPose(axis.rotationDegrees((float) (net.minecraft.Util.getMillis() % 3600000 * speed % 360)));
        GearRender.draw(stack, m, pose, buffers, light);
        pose.popPose();
    }

    private static void moving(MechMode mode, Piece q, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        // bodies of bulky suits are stretched sideways; undo that, or wheels turn into eggs
        float f = mode.bulk(), sx = 1 / (1 + 0.4f * f) * 1.2f, sy = 1 / (1 + 0.06f * f) * 1.2f;
        boolean back = q == Piece.BACKPLATE, hand = q == Piece.GAUNTLET_L || q == Piece.GAUNTLET_R;
        switch (mode) {
            case TITAN -> { if (back) spin(stack, FAN, Axis.ZP, 0, 0, 0, 0.86f, 1.1f, 0.5, pose, buffers, light); }
            case ARSENAL -> { if (back) for (int i = -1; i <= 1; i += 2) spin(stack, BARRELS, Axis.ZP, i * 6.6f, 7.6f, -3.4f, sx / 1.2f, sy / 1.2f, i * (firing ? 1.9 : 0.09), pose, buffers, light); }
            case SKYHAWK -> {
                if (!back) return;
                for (int i = -1; i <= 1; i += 2) {
                    spin(stack, TURBINE, Axis.ZP, i * 2.6f, -0.6f, 3.9f, 1, 1, i * (0.3 + spread), pose, buffers, light);
                    pose.pushPose();
                    pose.translate(i * 2.4f / 16, 2.6f / 16, 3.4f / 16);
                    if (i < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
                    pose.mulPose(Axis.ZP.rotationDegrees(62 - 58 * spread)); // folded up, or out flat
                    pose.mulPose(Axis.YP.rotationDegrees(-i * (24 - 14 * spread)));
                    GearRender.draw(stack, WING, pose, buffers, light);
                    pose.popPose();
                }
            }
            case BONES -> {
                if (heaped <= 0.01f || !back && q != Piece.SHOULDER_L && q != Piece.SHOULDER_R) return;
                pose.pushPose();
                pose.scale(heaped, heaped, heaped);
                GearRender.draw(stack, back ? HEAP : HEAP_ARM, pose, buffers, light);
                pose.popPose();
            }
            case LEVIATHAN -> { if (back) spin(stack, PROPELLER, Axis.ZP, 0, -3, 4.6f, sx, sy, 0.45, pose, buffers, light); }
            case EXCAVATOR -> { if (hand) spin(stack, BORE, Axis.YP, 0, 0, 0, 1, 1, firing ? 1.6 : 0.16, pose, buffers, light); }
            case RAILGUN -> { if (hand) for (int i = 0; i < 2; i++) spin(stack, COIL, Axis.YP, 0, i * 3.2f - 1.4f, 0, 1, 1, (i == 0 ? 0.22 : -0.22) * (firing ? 5 : 1), pose, buffers, light); }
            case CLOCKWORK -> {
                if (back) {
                    spin(stack, GEAR, Axis.ZP, -1.6f, 1.2f, 3.6f, sx / 1.2f, sy / 1.2f, 0.06, pose, buffers, light);
                    spin(stack, COG, Axis.ZP, 3.1f, -2.6f, 3.5f, sx / 1.2f, sy / 1.2f, -0.1, pose, buffers, light);
                    spin(stack, KEY, Axis.ZP, 0, -6.4f, 5, sx / 1.2f, sy / 1.2f, 0.03, pose, buffers, light);
                } else if (q == Piece.CHEST) { spin(stack, COG, Axis.ZP, -3, -4.2f, -3.2f, sx / 1.2f, sy / 1.2f, 0.1, pose, buffers, light); spin(stack, COG, Axis.ZP, 2.4f, -5.4f, -3.3f, sx / 1.2f, sy / 1.2f, -0.1, pose, buffers, light); }
            }
            default -> {}
        }
    }

    private static void one(Piece q, ItemStack stack, Look look, PoseStack pose, MultiBufferSource buffers, int light, float swarm) {
        MechMode mode = ((MechItem) stack.getItem()).mode;
        MechMode.Way way = mode.way;
        int color = way == MechMode.Way.CREEP ? (mode == MechMode.SYMBIOTE ? 0x0A0E10 : GearItem.colors(stack).main()) : way == MechMode.Way.RISE ? 0xFF7A1E : GearItem.colors(stack).glow();
        if (!Float.isNaN(swarm) && !way.pixels()) way = MechMode.Way.FLICKER; // a faceplate
        Shell.draw(q, pose, buffers, light, look.skin, look.slim, look.glow, way, swarm, color);
        String build = build(mode), bit = switch (q) {
            case HELMET -> "helmet"; case CHEST -> "chest"; case BACKPLATE -> "back"; case SHOULDER_L, SHOULDER_R -> "shoulder"; case GAUNTLET_L, GAUNTLET_R -> "gauntlet"; case BOOT_L, BOOT_R -> "boot";
            default -> null;
        };
        if (build == null || bit == null || !SuitItem.data(stack).showGear()) return;
        ModelResourceLocation m = BIT.get(build + bit);
        float grow = Float.isNaN(swarm) ? 1 : Mth.clamp((swarm - Shell.covered(q, way)) * 5, 0, 1);
        if (grow <= 0) return;
        boolean left = q == Piece.SHOULDER_L || q == Piece.GAUNTLET_L;
        pose.pushPose();
        // models are made for the right arm, around the middle of the piece (the chest's around its light)
        float y = switch (q) { case CHEST, BACKPLATE -> 4; case HELMET -> -4; default -> q.y; };
        pose.translate(q.x / 16, y / 16, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        if (left) pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(grow, grow, grow);
        GearRender.draw(stack, m, pose, buffers, light);
        moving(mode, q, stack, pose, buffers, light);
        if (q == Piece.CHEST) GearRender.draw(stack, BIT.get(build + "light"), pose, buffers, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void turn(PoseStack pose, float x, float y, float z, float degrees) {
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.XP.rotationDegrees(degrees));
        pose.translate(-x / 16, -y / 16, -z / 16);
    }

    /** Folding out of the case: 0 = folded away, 1 = in place. */
    private static void unfold(PoseStack pose, Piece q, float k) {
        float ease = 1 - (1 - k) * (1 - k), back = 1 - ease + 0.12f * Mth.sin(ease * Mth.PI) * (1 - ease);
        switch (q) {
            case CHEST -> { pose.translate(0, 5 / 16f, -2.6f / 16); pose.scale(0.25f + 0.75f * ease, 0.15f + 0.85f * ease, 1); pose.translate(0, -5 / 16f, 2.6f / 16); }
            case BACKPLATE -> turn(pose, 0, -0.5f, 0, back * 170); // over the shoulders
            case HELMET -> turn(pose, 0, 0, 4.5f, -back * 130);
            case MASK -> plate(pose, 1 - ease);
            default -> { // slides down out of the piece above it
                float top = q.arm() ? q.y - 3 : q.y - 3;
                turn(pose, q.x, top, 0, -back * 70);
                pose.translate(0, top / 16, 0);
                pose.scale(1, Math.max(0.06f, ease), 1);
                pose.translate(0, -top / 16, 0);
            }
        }
    }

    /** The faceplate, 1 = up on your forehead. */
    private static void plate(PoseStack pose, float up) {
        if (up <= 0) return;
        float s = 1 + 0.1f * up;
        turn(pose, 0, -5.5f, 0, -82 * up);
        pose.translate(0, -5.5f / 16, 0);
        pose.scale(s, s, s);
        pose.translate(0, 5.5f / 16, 0);
    }

    /** Open at the back so someone can get in: 1 = wide open. */
    private static void opened(PoseStack pose, Piece q, float o) {
        if (o <= 0) return;
        float e = o * o * (3 - 2 * o);
        switch (q) {
            case BACKPLATE -> { pose.translate(0, -e / 16, e * 1.5f / 16); turn(pose, 0, 0, 2, 118 * e); }
            case HELMET, MASK -> { pose.translate(0, -e / 16, -e * 1.5f / 16); turn(pose, 0, 0, -4, 42 * e); }
            case CHEST -> pose.translate(0, 0, -1.2f * e / 16);
            case SHOULDER_L, GAUNTLET_L, THIGH_L, BOOT_L -> pose.translate(e * (q.arm() ? 1.6f : 0.8f) / 16, 0, 0);
            default -> pose.translate(-e * (q.arm() ? 1.6f : 0.8f) / 16, 0, 0);
        }
    }

    // ---------------------------------------------------------------- on someone

    /** One piece that's on (or going on) a body part whose pose is already there. */
    private static void worn(Now n, Look look, Piece q, PoseStack pose, MultiBufferSource buffers, int light, float plate) {
        float k = n.full ? 1 : n.mode.amount(q, n.t);
        pose.pushPose();
        if (n.full && q == Piece.MASK && plate > 0 && n.mode.way.pixels()) { if (plate < 1) piece(q, n.stack, look, pose, buffers, light, (1 - plate) * 1.06f); } // melts away
        else if (n.full) { if (q == Piece.MASK) plate(pose, plate * plate * (3 - 2 * plate)); piece(q, n.stack, look, pose, buffers, light, Shell.ALL); }
        else switch (n.mode.way) {
            default -> piece(q, n.stack, look, pose, buffers, light, n.t / n.mode.total * 1.06f);
            case SENTRY -> { opened(pose, q, 1 - n.t / (n.mode.total - 3)); piece(q, n.stack, look, pose, buffers, light, Shell.ALL); }
            case CASE -> { if (k > 0) { unfold(pose, q, k); piece(q, n.stack, look, pose, buffers, light, Shell.ALL); } }
            // still flying ones are drawn in the world; one that just locked on flashes
            case PARTS, DROP, ORBIT, CRATE, FLYBY, WHIRL, BURROW, MAGNET, CLOCK, CRAWL -> { if (k >= 1) piece(q, n.stack, look, pose, buffers, n.mode != MechMode.BONES && n.t - n.mode.locks(q) < 3 ? LightTexture.FULL_BRIGHT : light, Shell.ALL); }
        }
        pose.popPose();
    }

    public static void layer(PlayerModel<AbstractClientPlayer> model, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, Loadout l, float partial) {
        Now n = now(p, l, partial);
        if (n == null) return;
        Look look = look(n.stack);
        Seen s = seen(p);
        float plate = Mth.lerp(partial, s.plateLast, s.plate);
        boolean ownEyes = p == Minecraft.getInstance().player && VRClient.ownEyes();
        spread = n.full ? Mth.lerp(partial, s.wingsLast, s.wings) : 0;
        firing = busy(p);
        heaped = heap(p, partial);
        for (Piece q : Piece.values()) {
            if (away(n, s, q)) continue;
            if (ownEyes && (q.arm() || q.part == Part.HEAD)) continue; // your hands are drawn on their own
            pose.pushPose();
            switch (q) {
                // Vivecraft's own model bends at the elbow; this finds the hand on both
                case GAUNTLET_R -> model.translateToHand(Side.RIGHT.arm(), pose);
                case GAUNTLET_L -> model.translateToHand(Side.LEFT.arm(), pose);
                default -> (switch (q.part) { case HEAD -> model.head; case BODY -> model.body; case ARM_R -> model.rightArm; case ARM_L -> model.leftArm; case LEG_R -> model.rightLeg; case LEG_L -> model.leftLeg; }).translateAndRotate(pose);
            }
            worn(n, look, q, pose, buffers, light, plate);
            pose.popPose();
        }
    }

    /** Thrown, and not back on you yet. */
    private static boolean away(Now n, Seen s, Piece q) { return n.full && n.mode == MechMode.BONES && s.back[q.ordinal()] < 1; }

    private static boolean busy(Player p) {
        for (Side side : Side.values()) { var a = Anims.held(p, side); if (a == Abilities.MINIGUN || a == Abilities.TUNNEL_BORE || a == Abilities.DRILL || a == Abilities.RAILGUN) return true; }
        return false;
    }

    /** Your own arm: first person on a flat screen, or your real hand in VR. pose: at the shoulder, +Y down the arm. */
    public static void arm(AbstractClientPlayer p, Side side, PoseStack pose, MultiBufferSource buffers, int light) {
        Now n = now(p, Loadout.of(p), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if (n == null) return;
        Look look = look(n.stack);
        firing = busy(p);
        heaped = heap(p, 1);
        Seen s = seen(p);
        ownArm = true;
        try {
            for (Piece q : Piece.values()) if (q.part == (side == Side.RIGHT ? Part.ARM_R : Part.ARM_L) && !away(n, s, q)) worn(n, look, q, pose, buffers, light, 0);
        } finally { ownArm = false; }
    }

    /** An empty one. pose: at its feet, +Y up, facing -Z. */
    static void standing(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, float open, float lean) {
        if (!(stack.getItem() instanceof MechItem)) return;
        Look look = look(stack);
        heaped = 0;
        pose.pushPose();
        pose.scale(-0.9375f, -0.9375f, 0.9375f);
        pose.translate(0, -1.501f, 0);
        for (Piece q : Piece.values()) {
            pose.pushPose();
            pivot(pose, q.part);
            if (q.arm()) pose.mulPose(Axis.ZP.rotationDegrees((q.part == Part.ARM_R ? 1 : -1) * (6 + 10 * open)));
            if (q.part == Part.HEAD) pose.mulPose(Axis.XP.rotationDegrees(-60 * Math.max(0, lean)));
            opened(pose, q, open);
            piece(q, stack, look, pose, buffers, light, Shell.ALL);
            pose.popPose();
        }
        pose.popPose();
    }

    private static Vec3 pivot(Part part) {
        return switch (part) {
            case HEAD, BODY -> Vec3.ZERO;
            case ARM_R -> new Vec3(-5, 2, 0); case ARM_L -> new Vec3(5, 2, 0);
            case LEG_R -> new Vec3(-1.9, 12, 0); case LEG_L -> new Vec3(1.9, 12, 0);
        };
    }
    private static void pivot(PoseStack pose, Part part) { Vec3 v = pivot(part); pose.translate(v.x / 16, v.y / 16, v.z / 16); }

    // ---------------------------------------------------------------- in the world

    public static void world(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        for (Player p : mc.level.players()) {
            if (p.isInvisible() || p.isSpectator()) continue;
            Loadout l = Loadout.of(p);
            Now n = now(p, l, partial);
            if (n == null) continue;
            Vec3 feet = p == mc.player ? VRClient.feet(mc.player, partial) : p.getPosition(partial);
            float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
            if (n.full) boots(pose, buffers, camera, p, l, feet, yaw, partial);
            if (n.full && n.mode == MechMode.BONES) returning(mc, pose, buffers, camera, p, n, feet, yaw, partial);
            if (!n.full && n.mode.way.flies()) flying(mc, pose, buffers, camera, p, n, feet, yaw, partial);
            if (!n.full && n.mode == MechMode.ARSENAL) crate(pose, buffers, camera, p, n, feet, yaw);
            if (!n.full && n.mode == MechMode.CASE && n.t < 20) briefcase(mc, pose, buffers, camera, p, n, feet, yaw, partial);
        }
        for (var e : mc.level.entitiesForRendering()) if (e instanceof MechEntity m && m.mode() != MechEntity.WAITING && (m.mode() == MechEntity.ARRIVING || m.getPosition(partial).distanceTo(m.position()) > 0.02)) {
            Vec3 at = m.getPosition(partial), v = m.position().subtract(new Vec3(m.xo, m.yo, m.zo)), r = Vec3.directionFromRotation(0, m.getYRot() + 90);
            Vec3 down = v.scale(-Math.min(0.6, 1 / Math.max(0.1, v.length()))).add(0, -0.35, 0);
            for (int s = -1; s <= 1; s += 2) flame(pose, buffers, camera, at.add(r.scale(s * 0.13)), down, GearItem.colors(m.stack()).glow(), m.tickCount + partial);
        }
    }

    private static void flame(PoseStack pose, MultiBufferSource buffers, Camera camera, Vec3 at, Vec3 way, int color, float time) {
        Vec3 end = at.add(way.scale(1 + 0.18 * Math.sin(time * 2.9)));
        for (int i = 0; i < 3; i++) Beams.ribbon(buffers, pose, camera, at.lerp(end, i / 3.0), at.lerp(end, (i + 1) / 3.0), 0.085f * (1 - i * 0.28f), 0x70000000 | color);
        Beams.ribbon(buffers, pose, camera, at, at.lerp(end, 0.55), 0.035f, 0xE0FFFFFF);
    }

    /** Flying in it: jets out of the boots. */
    private static void boots(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Loadout l, Vec3 feet, float yaw, float partial) {
        boolean thrust = Anims.held(p, Side.LEFT) == Abilities.REPULSOR_THRUST || Anims.held(p, Side.RIGHT) == Abilities.REPULSOR_THRUST;
        if (!thrust && !(l.isOn(Abilities.JET_FLIGHT) && l.builtIn(GearSlot.BACK)) || p.onGround() || p.isInWater()) return;
        Vec3 r = Vec3.directionFromRotation(0, yaw + 90), v = p.position().subtract(new Vec3(p.xo, p.yo, p.zo));
        double s = p.getScale();
        for (int i = -1; i <= 1; i += 2) flame(pose, buffers, camera, feet.add(r.scale(i * 0.13 * s)).add(0, 0.05, 0), new Vec3(-v.x * 0.5, -0.4 * s - Math.max(0, v.y) * 0.4, -v.z * 0.5), GearItem.colors(l.own(GearSlot.SUIT)).glow(), p.tickCount + partial);
    }

    /** The middle of a piece on someone standing there. */
    private static Vec3 target(Minecraft mc, Player p, Piece q, Vec3 feet, float yaw, float partial) {
        if (q.arm() && p == mc.player && (VRClient.active() || mc.options.getCameraType().isFirstPerson())) { // right to the hand you see
            var a = HeldLooks.aim(mc, p, q.part == Part.ARM_R ? Side.RIGHT : Side.LEFT, partial);
            return a.pos().subtract(a.dir().scale(q.name().startsWith("SHOULDER") ? 0.35 : 0.1));
        }
        Vec3 v = pivot(q.part);
        double k = 0.9375 / 16 * p.getScale(), x = (v.x + q.x) * k, y = (24.016 - v.y - q.y) * k, z = (v.z + q.z) * k;
        Vec3 f = Vec3.directionFromRotation(0, yaw), r = Vec3.directionFromRotation(0, yaw + 90);
        return feet.add(r.scale(-x)).add(0, y, 0).add(f.scale(-z));
    }

    /** 0 to 1 in so many pulls, with a rest after each. */
    private static double heave(double k, int pulls) {
        double x = Mth.clamp(k, 0, 1) * pulls, whole = Math.floor(x), part = Mth.clamp((x - whole) / 0.6, 0, 1);
        return Math.min(1, (whole + part * part * (3 - 2 * part)) / pulls);
    }

    /** Where a piece is k of the way (0 to 1) to its place. They come from ahead, high up, and swing round. */
    private static Vec3 path(MechMode mode, Vec3 feet, Vec3 to, float yaw, Piece q, double k, double size) {
        if (mode.way == MechMode.Way.DROP) { // straight down, faster and faster
            double a = q.ordinal() * 2.4, r = 5 * (1 - k);
            return to.add(Math.cos(a) * r, 46 * (1 - k * k), Math.sin(a) * r);
        }
        int i = q.ordinal();
        Vec3 fwd = Vec3.directionFromRotation(0, yaw), right = Vec3.directionFromRotation(0, yaw + 90), mid = feet.add(0, size, 0);
        switch (mode.way) {
            case CRATE -> { // out of the lid and over to you
                double e = k * k * (3 - 2 * k);
                return crate(feet, yaw).add(0, 0.9, 0).lerp(to, e).add(right.scale(((i % 5) - 2) * 0.7 * Math.sin(Math.PI * k))).add(0, 2.3 * Math.sin(Math.PI * k), 0);
            }
            case FLYBY -> { // from behind, over your head, up round a loop and back
                double u = 1 - k;
                Vec3 a = mid.add(fwd.scale(-46)).add(0, 9, 0), b = mid.add(fwd.scale(4)).add(0, 1, 0), c = mid.add(fwd.scale(36)).add(0, 26, 0);
                return a.scale(u * u * u).add(b.scale(3 * u * u * k)).add(c.scale(3 * u * k * k)).add(to.scale(k * k * k)).add(right.scale((i % 4 - 1.5) * 1.5 * u)).add(0, (i / 4 - 1) * 0.9 * u, 0);
            }
            case WHIRL -> {
                double a = i * 0.7 + k * k * 15, r = 9 * Math.pow(1 - k, 0.8), e = k * k;
                Vec3 round = new Vec3(feet.x + Math.cos(a) * r, feet.y + 0.3 + (to.y - feet.y) * e + 0.5 * Math.sin(a * 2) * (1 - k), feet.z + Math.sin(a) * r);
                return round.add((to.x - feet.x) * e, 0, (to.z - feet.z) * e);
            }
            case BURROW -> { // up out of the ground and over
                double a = i * 2.4, u = 1 - k;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                return feet.add(out.scale(2.2 * size)).add(0, -1.4, 0).scale(u * u).add(feet.add(out.scale(2.7 * size)).add(0, 5.4 * size, 0).scale(2 * u * k)).add(to.scale(k * k));
            }
            case MAGNET -> {
                double a = i * 2.4, rise = Mth.clamp(k / 0.15, 0, 1), pull = Math.pow(Mth.clamp((k - 0.55) / 0.45, 0, 1), 3), shake = 0.12 * k * (1 - pull);
                Vec3 hang = feet.add(Math.cos(a) * 5, -1 + rise * (1.8 + (i * 0.618 % 1) * 2.4), Math.sin(a) * 5).add(shake * Math.sin(k * 190 + i), shake * Math.cos(k * 230 + i), 0);
                return hang.lerp(to, pull);
            }
            case CLOCK -> { // a clock face behind you; the last tick is into place
                double ticks = k * 12, whole = Math.floor(ticks), part = Mth.clamp((ticks - whole) / 0.35, 0, 1), a = Math.toRadians(30 * (i + whole + part * part * (3 - 2 * part)));
                Vec3 face = feet.add(right.scale(Math.sin(a) * 1.7 * size)).add(0, (1.9 + Math.cos(a) * 1.7) * size, 0).add(fwd.scale(-0.55 * size));
                return face.lerp(to, Mth.clamp((ticks - 11) / 0.9, 0, 1));
            }
            case CRAWL -> { // out of the ground, over to your feet, and up you
                double a = i * 2.4 + 0.6, wide = 2.5 * size;
                if (k < 0.12) return feet.add(Math.cos(a) * wide, (-0.5 + 0.62 * k / 0.12) * size, Math.sin(a) * wide);
                if (k < 0.45) {
                    double u = heave((k - 0.12) / 0.33, 5), r = wide + (0.42 * size - wide) * u;
                    return feet.add(Math.cos(a + u * 0.5) * r, 0.12 * size, Math.sin(a + u * 0.5) * r);
                }
                double u = heave((k - 0.45) / 0.55, 5), b = a + 0.5 + u * 1.6, r = 0.42 * size, high = Math.max(0.12 * size, to.y - feet.y), in = Mth.clamp((u - 0.75) / 0.25, 0, 1);
                return feet.add(Math.cos(b) * r, 0.12 * size + (high - 0.12 * size) * Math.min(1, u * 1.1), Math.sin(b) * r).lerp(to, in * in * (3 - 2 * in));
            }
            default -> {}
        }
        if (mode.way == MechMode.Way.ORBIT) {
            double a = q.ordinal() * Math.PI / 6 + k * k * 11, in = Mth.clamp((k - 0.8) / 0.2, 0, 1), r = 1.5 * size * Mth.clamp(k * 5, 0.1, 1);
            Vec3 round = feet.add(Math.cos(a) * r, (0.35 + 0.115 * q.ordinal()) * size, Math.sin(a) * r);
            return round.lerp(to, in * in * (3 - 2 * in));
        }
        double far = Math.pow(1 - k, 1.6), h = (q.ordinal() * 0.618) % 1, a = Math.toRadians(yaw + 90 + (h - 0.5) * 150 + far * 70 * (h > 0.5 ? 1 : -1));
        return to.add(Math.cos(a) * 26 * far, (5 + 9 * ((h * 7) % 1)) * Math.pow(1 - k, 1.2) * (k < 0.75 ? 1 : (1 - k) * 4), Math.sin(a) * 26 * far);
    }

    /** Thrown bones crawl back up. */
    private static void returning(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Now n, Vec3 feet, float yaw, float partial) {
        Seen s = seen(p);
        for (Piece q : Piece.values()) {
            float b = s.back[q.ordinal()];
            if (b > 0 && b < 1) flying(mc, pose, buffers, camera, p, n, feet, yaw, partial, q, Math.min(0.999f, 0.4f + 0.6f * (b + partial / 22f)));
        }
    }

    /** The arm a piece of bone pulls itself along with: the hand is always one pull ahead. */
    private static void arm(Now n, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Vec3 feet, Vec3 to, float yaw, Piece q, float k, Vec3 at, int light) {
        double pull = k < 0.45 ? 0.066 : 0.11, ahead = Math.min(0.999, k + pull * 0.55);
        Vec3 hand = path(n.mode, feet, to, yaw, q, ahead, p.getScale()), way = hand.subtract(at);
        if (k < 0.12) { way = new Vec3(0, 0.34 * p.getScale(), 0); hand = at.add(way); } // reaching up out of the earth
        double far = way.length();
        if (far < 0.05) return;
        if (far > 0.5 * p.getScale()) hand = at.add(way = way.scale(0.5 * p.getScale() / far));
        int l = GearItem.colors(n.stack).main(), bright = Math.max(light & 0xFFFF, light >> 16) * 200 / 240 + 55, tint = 0xFF000000 | (l >> 16 & 255) * bright / 255 << 16 | (l >> 8 & 255) * bright / 255 << 8 | (l & 255) * bright / 255;
        Vec3 side = way.cross(new Vec3(0, 1, 0.01)).normalize().scale(0.028);
        Beams.ribbon(buffers, pose, camera, at.add(side), hand.add(side), 0.02f, tint);
        Beams.ribbon(buffers, pose, camera, at.subtract(side), hand.subtract(side), 0.02f, tint);
        Vec3 o = hand.subtract(camera.getPosition()), d = way.normalize();
        float s = 0.62f * p.getScale();
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(d.x, d.z)));
        pose.mulPose(Axis.XP.rotation((float) Math.acos(Mth.clamp(d.y, -1, 1))));
        pose.scale(s, s, s);
        GearRender.draw(n.stack, HAND, pose, buffers, light);
        pose.popPose();
    }

    private static void flying(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Now n, Vec3 feet, float yaw, float partial) {
        heaped = 0;
        for (Piece q : Piece.values()) {
            float k = n.mode.amount(q, n.t);
            if (k > 0 && k < 1) flying(mc, pose, buffers, camera, p, n, feet, yaw, partial, q, k);
        }
    }

    private static void flying(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Now n, Vec3 feet, float yaw, float partial, Piece q, float k) {
        Look look = look(n.stack);
        int glow = GearItem.colors(n.stack).glow();
        boolean own = p == mc.player && (VRClient.active() || mc.options.getCameraType().isFirstPerson());
        Vec3 to = target(mc, p, q, feet, yaw, partial), at = path(n.mode, feet, to, yaw, q, k, p.getScale()), o = at.subtract(camera.getPosition());
        if (own && o.length() < 0.45 && !q.arm()) return; // not inside your eyes
        Vec3 behind = path(n.mode, feet, to, yaw, q, Math.max(0, k - 0.05), p.getScale()), way = behind.subtract(at);
        float s = 0.9375f * p.getScale(), tumble = (float) Math.pow(1 - k, 1.3) * (switch (n.mode.way) { case DROP -> 90; case CLOCK, FLYBY -> 0; case MAGNET -> 120; case CRATE -> 360; case CRAWL -> 110; default -> 540; }) * (q.ordinal() % 2 == 0 ? 1 : -1);
        int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(at.x, Math.max(at.y, feet.y) + 0.3, at.z));
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw + tumble));
        pose.mulPose(Axis.XP.rotationDegrees(tumble * 0.6f));
        pose.scale(-s, -s, s);
        pose.translate(-q.x / 16, -q.y / 16, -q.z / 16);
        piece(q, n.stack, look, pose, buffers, light, Shell.ALL);
        pose.popPose();
        if (n.mode.way == MechMode.Way.CRAWL) { arm(n, pose, buffers, camera, p, feet, to, yaw, q, k, at, light); return; }
        if (way.length() > 0.02) {
            Vec3 tail = at.add(way.normalize().scale(Math.min(1.6, way.length() * 1.5)));
            Beams.ribbon(buffers, pose, camera, at, tail, 0.07f, 0x60000000 | glow);
            Beams.ribbon(buffers, pose, camera, at, at.lerp(tail, 0.6), 0.03f, 0xD0FFFFFF);
        }
    }

    /** Where the supply crate stands. */
    private static Vec3 crate(Vec3 feet, float yaw) { return feet.add(Vec3.directionFromRotation(0, yaw).scale(3)); }

    private static void crate(PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Now n, Vec3 feet, float yaw) {
        float end = Mth.clamp((n.mode.total - n.t) / 10, 0, 1), k = Mth.clamp(n.t / 14, 0, 1), s = 2.1f * end;
        if (s <= 0 || n.t <= 0) return;
        double shake = n.t > 14 && n.t < 17 ? Math.sin(n.t * 9) * 0.04 : 0;
        Vec3 at = crate(feet, yaw).add(shake, 0.62 * end + 34 * (1 - k * k), 0), o = at.subtract(camera.getPosition());
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw)); // its front is towards you
        pose.scale(s, s, s * 1.6f);
        GearRender.draw(n.stack, CASE, pose, buffers, LevelRenderer.getLightColor(p.level(), BlockPos.containing(at.add(0, 0.5, 0))));
        pose.popPose();
        if (k < 1) for (int i = -1; i <= 1; i += 2) flame(pose, buffers, camera, at.add(Vec3.directionFromRotation(0, yaw + 90).scale(i * 0.5)), new Vec3(0, 2.4, 0), GearItem.colors(n.stack).glow(), n.t);
    }

    /** Out at your side, up against your chest, and gone as the suit comes out of it. */
    private static void briefcase(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Camera camera, Player p, Now n, Vec3 feet, float yaw, float partial) {
        double s = p.getScale();
        Vec3 f = Vec3.directionFromRotation(0, yaw), hand;
        if (p == mc.player && (VRClient.active() || mc.options.getCameraType().isFirstPerson())) { var a = HeldLooks.aim(mc, p, Side.RIGHT, partial); hand = a.pos().add(a.dir().scale(VRClient.active() ? 0 : 0.35)).add(0, -0.2 * s, 0); }
        else hand = feet.add(Vec3.directionFromRotation(0, yaw + 90).scale(0.42 * s)).add(f.scale(0.3 * s)).add(0, 0.62 * s, 0);
        float k = Mth.clamp((n.t - 6) / 6, 0, 1), show = Math.min(Mth.clamp(n.t / 3, 0, 1), Mth.clamp((20 - n.t) / 6, 0, 1));
        k = k * k * (3 - 2 * k);
        Vec3 at = hand.lerp(feet.add(0, 1.08 * s, 0).add(f.scale(0.36 * s)), k), o = at.subtract(camera.getPosition());
        pose.pushPose();
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw + 90 * (1 - k)));
        float z = 0.9f * (float) s * show;
        pose.scale(z, z, z);
        GearRender.draw(n.stack, CASE, pose, buffers, LevelRenderer.getLightColor(p.level(), BlockPos.containing(at)));
        pose.popPose();
    }

    // ---------------------------------------------------------------- on your screen

    /** Flat screen: the faceplate closes in front of your eyes. */
    public static void hud(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || VRClient.active() || !mc.options.getCameraType().isFirstPerson()) return;
        Now n = now(mc.player, Loadout.of(mc.player), partial);
        if (n == null || n.full) return;
        float at = n.mode == MechMode.SENTRY ? n.mode.total - 5 : n.mode.way.pixels() ? n.mode.total - 6 : n.mode.locks(Piece.MASK) - 3, t = n.t - at;
        if (t < -4 || t > 5) return;
        float shut = t < 0 ? 1 + t / 4 : 1 - t / 5;
        int w = g.guiWidth(), h = g.guiHeight(), bar = (int) (h / 2f * shut * shut), glow = GearItem.colors(n.stack).glow();
        g.fill(0, 0, w, bar, 0xF0080A0E);
        g.fill(0, h - bar, w, h, 0xF0080A0E);
        g.fill(0, bar - 1, w, bar, 0xC0000000 | glow);
        g.fill(0, h - bar, w, h - bar + 1, 0xC0000000 | glow);
    }
}
