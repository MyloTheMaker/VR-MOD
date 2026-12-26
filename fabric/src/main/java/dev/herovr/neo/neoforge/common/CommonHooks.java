package dev.herovr.neo.neoforge.common;

import dev.herovr.neo.bus.api.Event;
import dev.herovr.neo.neoforge.common.damagesource.DamageContainer;
import dev.herovr.neo.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class CommonHooks {
    private CommonHooks() {}

    /** Asks protection mods whether this player may break that. */
    public static Event fireBlockBreak(Level level, GameType mode, ServerPlayer p, BlockPos at, BlockState state) {
        Event e = new Event();
        var be = level.getBlockEntity(at);
        if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, p, at, state, be)) {
            PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(level, p, at, state, be);
            e.setCanceled(true);
        }
        return e;
    }

    /** True: it doesn't hurt after all. */
    public static boolean onEntityIncomingDamage(LivingEntity e, DamageContainer c) {
        return NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(e, c)).isCanceled();
    }
}
