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
 * hand, not sneaking) or that hand's controller button in VR.
 */
public final class PowerInput {
    private PowerInput() {}

    private static final Ability[] ACTIVE = new Ability[2];
    private static final boolean[] MOUSE = new boolean[2];
    private static final boolean[] VR_DOWN = new boolean[2];
    private static final Ability[] VR_ABILITY = new Ability[2];
    /** Mouse clicks shorter than a tick, so they still count. */
    private static final boolean[] CLICKED = new boolean[2];
    private static final boolean[] WAS = new boolean[2];

    /** From the controllers. ability = null means "whatever that hand has picked". */
    public static void vrPress(Side side, @Nullable Ability ability) {
        VR_DOWN[side.ordinal()] = true;
        VR_ABILITY[side.ordinal()] = ability;
    }

    public static void vrRelease(Side side) { VR_DOWN[side.ordinal()] = false; }

    /** What this side is firing right now, or null. */
    @Nullable
    public static Ability active(Side side) { return ACTIVE[side.ordinal()]; }

    /** Does the mouse button for this side fire a power instead of hitting/using? Sneaking gives you the normal click. */
    public static boolean mouseDrives(Side side) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || !HeroConfig.MOUSE_POWERS.get() || VRClient.standing()) return false;
        if (MOUSE[side.ordinal()]) return true;
        if (side == Side.RIGHT && atUsableBlock(p)) return false;
        Loadout l = Loadout.of(p);
        return l.powers() && l.selected(side) != null && p.getMainHandItem().isEmpty() && !p.isShiftKeyDown() && !p.isSpectator();
    }

    /** Doors, chests, benches and the like still open with a normal click. */
    private static boolean atUsableBlock(LocalPlayer p) {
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
            for (int i = 0; i < 2; i++) { ACTIVE[i] = null; WAS[i] = MOUSE[i] = VR_DOWN[i] = false; }
            return;
        }
        Loadout l = Loadout.of(p);
        for (Side side : Side.values()) {
            int i = side.ordinal();
            boolean free = mc.screen == null && p.isAlive();
            var button = side == Side.RIGHT ? mc.options.keyUse : mc.options.keyAttack;
            MOUSE[i] = free && (button.isDown() || CLICKED[i]) && mouseDrives(side);
            CLICKED[i] = false;
            boolean tapped = false;
            while (Keys.power(side).consumeClick()) tapped = true;
            boolean key = free && (tapped || Keys.power(side).isDown());
            boolean down = free && (key || MOUSE[i] || VR_DOWN[i]);
            Ability want = VR_DOWN[i] && VR_ABILITY[i] != null ? VR_ABILITY[i] : l.selected(side);
            Ability now = ACTIVE[i];
            if (now != null && (!down || !l.provides(now, side))) {
                ClientAbilities.of(now).release(p, side, now);
                if (now.kind == Ability.Kind.HOLD) Anims.hold(p, side, null);
                ACTIVE[i] = now = null;
            }
            if (down && !WAS[i] && want != null && Cooling.press(p, side, want)) {
                ACTIVE[i] = now = want;
                ClientAbilities.of(want).press(p, side, want);
                if (want.kind == Ability.Kind.TAP) Anims.act(p, side, want); else Anims.hold(p, side, want);
            }
            WAS[i] = down;
            if (now != null) {
                ClientAbilities.of(now).tick(p, side, now);
                if (now.tracked()) {
                    Aim a = aim(p, side);
                    PacketDistributor.sendToServer(new Net.Track(side, a.pos(), a.dir()));
                }
            }
        }
    }

    public static Aim aim(LocalPlayer p, Side side) {
        Aim a = VRClient.hand(side);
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
        Aim aim = aim(p, side);
        Vec3 dir = aim.dir();
        if (!press && a == Abilities.SHIELD_THROW) {
            // a real throw goes where your arm was going
            Vec3 v = VRClient.handVelocity(side);
            if (v.length() > 0.06) dir = v.normalize().scale(0.7).add(dir.scale(0.3)).normalize();
        }
        PacketDistributor.sendToServer(new Net.Use(a.id, side, press, aim.pos(), dir));
    }
}
