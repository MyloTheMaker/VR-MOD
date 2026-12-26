package dev.herovr.client.wheel;

import dev.herovr.HeroVR;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.Ability;
import dev.herovr.client.magic.TomeScreen;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** One slice of the wheel: an ability, or (ability == null) the "powers on/off" slice. */
public record WheelEntry(@Nullable Ability ability) {
    private static final ResourceLocation POWERS = HeroVR.id("textures/ability/powers.png");

    /** Not a power: opens the gear screen, which has the settings too. */
    private static final Ability GEAR = new Ability(HeroVR.id("gear"), Ability.Kind.TOGGLE, 0);

    /** Only there while the hero meter is full. */
    private static final Ability SURGE = new Ability(HeroVR.id("surge"), Ability.Kind.TOGGLE, 0);

    /** Everything the given sides can use, each once, and the powers switch and the gear screen last. */
    public static List<WheelEntry> list(LocalPlayer p, Side... sides) {
        List<WheelEntry> out = new ArrayList<>();
        Loadout l = Loadout.of(p);
        for (Side s : sides) for (Ability a : l.available(s)) {
            WheelEntry e = new WheelEntry(a);
            if (!out.contains(e)) out.add(e);
        }
        if (dev.herovr.ability.HeroMeter.mine >= dev.herovr.ability.HeroMeter.FULL) out.add(new WheelEntry(SURGE));
        out.add(new WheelEntry(null));
        out.add(new WheelEntry(GEAR));
        return out;
    }

    public ResourceLocation icon() { return ability == null ? POWERS : ability.icon(); }

    public Component name(Loadout l) {
        if (ability == null) return Component.translatable(l.powers() ? "wheel.herovr.powers_on" : "wheel.herovr.powers_off");
        return ability.displayName();
    }

    /** In VR it also says how to do it. */
    private static Component motion(Ability a) {
        var m = dev.herovr.client.VRClient.standing() && dev.herovr.HeroConfig.VR_MOTIONS.get() ? dev.herovr.vr.Motion.of(a) : null;
        return m == null ? a.description() : Component.translatable("motion.herovr.wheel", a.description(), m.label());
    }

    public Component description() {
        return ability == null ? Component.translatable("wheel.herovr.powers.desc") : motion(ability);
    }

    /** Lit up: a toggle that's on, or a power that side has picked. */
    public boolean lit(Loadout l, Side side) {
        if (ability == null) return l.powers();
        return ability.handed ? l.selected(side) == ability || l.selected(side, true) == ability : l.isOn(ability);
    }

    /** "L", or "L2" if it's on that hand's second button. Null if it's on neither. */
    @Nullable
    public String mark(Loadout l, Side side) {
        if (ability == null || !ability.handed) return null;
        String s = side == Side.LEFT ? "L" : "R";
        return l.selected(side) == ability ? s : l.selected(side, true) == ability ? s + "2" : null;
    }

    /** second: for the hand's second button. */
    public void choose(LocalPlayer p, boolean second, Side... sides) {
        Loadout l = Loadout.of(p);
        if (ability == null) {
            PacketDistributor.sendToServer(new Net.Action(l.powers() ? 2 : 1));
        } else if (ability == SURGE) {
            dev.herovr.client.HeroVRClient.surge(p);
        } else if (ability == GEAR) {
            Minecraft.getInstance().tell(() -> PacketDistributor.sendToServer(new Net.Action(0)));
        } else if (ability == Abilities.READ_TOME) {
            // after the wheel itself has closed
            Minecraft mc = Minecraft.getInstance();
            mc.tell(() -> mc.setScreen(new TomeScreen()));
        } else if (!ability.handed) {
            Side s = l.provides(ability, Side.RIGHT) ? Side.RIGHT : Side.LEFT;
            PacketDistributor.sendToServer(new Net.Use(ability.id, s, true, p.getEyePosition(), Vec3.directionFromRotation(p.getXRot(), p.getYRot())));
        } else {
            for (Side s : sides) if (l.provides(ability, s)) PacketDistributor.sendToServer(new Net.Select(ability.id, s, second));
        }
    }
}
