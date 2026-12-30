package dev.herovr.client;

import dev.herovr.HeroConfig;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.anim.Anims;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import dev.herovr.vr.Aim;
import dev.herovr.vr.VR;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

/**
 * Turns buttons into powers, one per side of the body. A side's button is its key, the mouse (flat screen, empty main
 * hand, not sneaking) or that hand's trigger in VR. Each has a second power as well: the same with Alt held, or the grip.
 * A hand does one thing at a time. Pressing the other button takes over, and a held power goes on when that's let go.
 */
public final class PowerInput {
    private PowerInput() {}

    private static final Ability[] ACTIVE = new Ability[2];
    private static final boolean[] MOUSE = new boolean[2];
    /** By side, then first and second button. */
    private static final boolean[][] VR_DOWN = new boolean[2][2], WAS = new boolean[2][2];
    /** Which of the two ACTIVE is on, and which one is waiting to go on (-1 = none). */
    private static final int[] SLOT = new int[2], WAITING = {-1, -1};
    /** The mouse button and key keep the slot they were pressed for, whatever Alt does afterwards. */
    private static final int[] MOUSE_SLOT = new int[2], KEY_SLOT = new int[2];
    private static final boolean[] KEY = new boolean[2];
    /** Mouse clicks shorter than a tick, so they still count. */
    private static final boolean[] CLICKED = new boolean[2];

    /** From the controllers. */
    public static void vrPress(Side side, boolean second) { VR_DOWN[side.ordinal()][second ? 1 : 0] = true; }
    public static void vrRelease(Side side, boolean second) { VR_DOWN[side.ordinal()][second ? 1 : 0] = false; }

    /** What this side is firing right now, or null. */
    @Nullable
    public static Ability active(Side side) { return ACTIVE[side.ordinal()]; }

    /** Is a power on this side waiting for its move? */
    public static boolean waiting(Side side) { return Motions.waiting(side); }

    /** Does the mouse button for this side fire a power instead of hitting/using? Sneaking gives you the normal click. */
    public static boolean mouseDrives(Side side) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !HeroConfig.MOUSE_POWERS.get() || VRClient.standing()) return false;
        if (MOUSE[side.ordinal()]) return true;
        if (side == Side.RIGHT && atUsableBlock(p)) return false;
        Loadout l = Loadout.of(p);
        return l.powers() && l.selected(side, Keys.SECOND.isDown()) != null && p.getMainHandItem().isEmpty() && !p.isShiftKeyDown() && !p.isSpectator();
    }

    /** Doors, chests, benches and the like still open with a normal click. */
    public static boolean atUsableBlock(LocalPlayer p) {
        if (Minecraft.getInstance().hitResult instanceof net.minecraft.world.phys.EntityHitResult e && e.getEntity() instanceof dev.herovr.entity.MjolnirEntity) return true; // to try and lift it
        if (!(Minecraft.getInstance().hitResult instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) return false;
        var s = p.level().getBlockState(h.getBlockPos());
        var b = s.getBlock();
        return s.getMenuProvider(p.level(), h.getBlockPos()) != null || b instanceof DoorBlock || b instanceof TrapDoorBlock
            || b instanceof FenceGateBlock || b instanceof ButtonBlock || b instanceof LeverBlock || b instanceof BedBlock;
    }

    static void clicked(Side side) { CLICKED[side.ordinal()] = true; }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            Motions.clear();
            for (int i = 0; i < 2; i++) { ACTIVE[i] = null; WAITING[i] = -1; MOUSE[i] = KEY[i] = false; WAS[i] = new boolean[2]; VR_DOWN[i] = new boolean[2]; }
            return;
        }
        Loadout l = Loadout.of(p);
        for (Side side : Side.values()) {
            int i = side.ordinal();
            boolean free = mc.screen == null && p.isAlive(), was = MOUSE[i];
            int slot = Keys.SECOND.isDown() ? 1 : 0;
            var button = side == Side.RIGHT ? mc.options.keyUse : mc.options.keyAttack;
            MOUSE[i] = free && (button.isDown() || CLICKED[i]) && mouseDrives(side);
            if (MOUSE[i] && !was) MOUSE_SLOT[i] = slot;
            CLICKED[i] = false;
            boolean tapped = false;
            while (Keys.power(side).consumeClick()) tapped = true;
            was = KEY[i];
            KEY[i] = free && (tapped || Keys.power(side).isDown());
            if (KEY[i] && !was) KEY_SLOT[i] = slot;
            boolean[] down = new boolean[2], vr = VR_DOWN[i];
            for (int k = 0; k < 2; k++) down[k] = free && (KEY[i] && KEY_SLOT[i] == k || MOUSE[i] && MOUSE_SLOT[i] == k || VR_DOWN[i][k]);
            Ability now = ACTIVE[i];
            if (now != null && (!down[SLOT[i]] || !l.provides(now, side))) { stop(p, side); now = null; }
            for (int k = 0; k < 2; k++) {
                if (!down[k] || WAS[i][k] || now == Abilities.CAST) continue; // a pattern isn't interrupted
                Ability want = l.selected(side, k == 1);
                if (want == null || want == now) continue;
                if (vr[k] && Motions.wants(want)) { Motions.arm(p, side, want, k); continue; } // the button alone isn't enough
                if (!Cooling.press(p, side, want)) continue;
                if (now != null) { WAITING[i] = now.kind == Ability.Kind.HOLD ? SLOT[i] : -1; stop(p, side); }
                now = start(p, side, want, k);
            }
            if (WAITING[i] >= 0 && !down[WAITING[i]]) WAITING[i] = -1;
            if (now == null && WAITING[i] >= 0) {
                Ability want = l.selected(side, WAITING[i] == 1);
                if (want != null && Cooling.press(p, side, want)) now = start(p, side, want, WAITING[i]);
                WAITING[i] = -1;
            }
            WAS[i] = down;
            Motions.tick(p, side, down);
            now = ACTIVE[i];
            if (now != null) {
                ClientAbilities.of(now).tick(p, side, now);
                if (now.tracked()) {
                    Aim a = aim(p, side);
                    PacketDistributor.sendToServer(new Net.Track(side, a.pos(), a.dir()));
                }
            }
        }
    }

    private static Aim moved;

    /** The move for a power was made: off it goes, from there. */
    static void moved(LocalPlayer p, Side side, Ability a, int slot, Aim from) {
        VRClient.trace("moved " + a.id);
        if (a == Abilities.HAMMER_THROW) { // your arm throws it, and only your hand calls it back
            if (Loadout.of(p).isOn(a) || !Cooling.press(p, side, a)) return;
            Gestures.threw(side);
            PacketDistributor.sendToServer(new Net.Gesture(7, side, from.pos(), from.dir(), (float) Math.clamp((Hands.velocity(side).length() / VRClient.worldScale() - 0.08) / 0.2, 0.1, 1)));
            return;
        }
        if (!Cooling.press(p, side, a)) return;
        if (ACTIVE[side.ordinal()] != null) stop(p, side);
        moved = from;
        try { start(p, side, a, slot); } finally { moved = null; }
        // a tap is over at once, so the same button can do it again
        ACTIVE[side.ordinal()] = null;
    }

    private static Ability start(LocalPlayer p, Side side, Ability a, int slot) {
        ACTIVE[side.ordinal()] = a;
        SLOT[side.ordinal()] = slot;
        ClientAbilities.of(a).press(p, side, a);
        if (a.kind == Ability.Kind.TAP) Anims.act(p, side, a); else if (a.kind == Ability.Kind.HOLD) Anims.hold(p, side, a); // the server tells us about toggles
        return a;
    }

    private static void stop(LocalPlayer p, Side side) {
        Ability a = ACTIVE[side.ordinal()];
        ACTIVE[side.ordinal()] = null;
        ClientAbilities.of(a).release(p, side, a);
        if (a.kind == Ability.Kind.HOLD) Anims.hold(p, side, null);
    }

    public static Aim aim(LocalPlayer p, Side side) {
        Aim a = VRClient.hand(side);
        if (a != null) return a;
        a = dev.herovr.client.wii.Wii.has(side) ? dev.herovr.client.wii.Wii.aim(p, side) : null;
        if (a != null) return a;
        a = VR.aim(p, side);
        if (dev.herovr.client.swing.Tumble.active()) return new Aim(a.pos(), dev.herovr.client.swing.Tumble.look(p)); // upside down, maybe
        // from beside your eyes to what the crosshair is on
        Vec3 eye = p.getEyePosition();
        var hit = p.pick(64, 1f, false);
        Vec3 to = hit.getLocation();
        return to.distanceTo(eye) < 2 ? new Aim(eye, a.dir()) : new Aim(a.pos(), to.subtract(a.pos()).normalize());
    }

    static void send(LocalPlayer p, Side side, Ability a, boolean press) {
        Aim aim = moved != null ? moved : aim(p, side);
        Vec3 dir = aim.dir();
        if (!press && (a == Abilities.SHIELD_THROW || a == Abilities.AXE_THROW)) {
            // a real throw goes where your arm was going
            Vec3 v = Hands.velocity(side);
            if (v.length() > 0.06) dir = v.normalize().scale(0.7).add(dir.scale(0.3)).normalize();
        }
        PacketDistributor.sendToServer(new Net.Use(a.id, side, press, aim.pos(), dir));
    }
}
