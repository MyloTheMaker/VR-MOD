package dev.herovr.ability;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** A toggle that runs out by itself and then has to recharge. */
abstract class Timed extends Ability {
    private final int lasts;

    /** Both in ticks. */
    Timed(ResourceLocation id, int lasts, int recharge) {
        super(id, Kind.TOGGLE, recharge);
        this.lasts = lasts;
    }

    private ResourceLocation left() { return id.withSuffix("/left"); }
    private ResourceLocation recharge() { return id.withSuffix("/recharge"); }

    @Override
    public boolean canToggle(ServerPlayer p, boolean on) {
        int wait = PowerServer.waitLeft(p, recharge());
        if (!on || wait == 0) return true;
        p.displayClientMessage(Component.translatable("message.herovr.recharging", displayName(), (wait + 19) / 20), true);
        return false;
    }

    @Override
    public final void toggled(ServerPlayer p, boolean on) {
        if (on) PowerServer.setWait(p, left(), lasts);
        else {
            PowerServer.setWait(p, left(), 0);
            PowerServer.setWait(p, recharge(), wait(p));
        }
        changed(p, on);
    }

    @Override
    public final void onTick(ServerPlayer p) {
        if (PowerServer.waitLeft(p, left()) == 0) PowerServer.toggle(p, this); else during(p);
    }

    abstract void changed(ServerPlayer p, boolean on);
    abstract void during(ServerPlayer p);
}
