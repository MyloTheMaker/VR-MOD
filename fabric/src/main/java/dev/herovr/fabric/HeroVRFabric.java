package dev.herovr.fabric;

import dev.herovr.HeroVR;
import dev.herovr.neo.bus.api.IEventBus;
import dev.herovr.neo.fml.ModContainer;
import dev.herovr.neo.neoforge.attachment.AttachmentType;
import dev.herovr.neo.neoforge.attachment.EntityData;
import dev.herovr.neo.neoforge.common.NeoForge;
import dev.herovr.neo.neoforge.event.entity.player.PlayerEvent;
import dev.herovr.neo.neoforge.event.server.ServerStoppedEvent;
import dev.herovr.neo.neoforge.event.tick.ServerTickEvent;
import dev.herovr.neo.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * Starts the mod on Fabric. The mod itself (../src) is written for NeoForge; the build points it at dev.herovr.neo,
 * which has the few parts of NeoForge it uses, and this package makes those do something.
 */
public final class HeroVRFabric implements ModInitializer {
    static final IEventBus BUS = new IEventBus();
    static final ModContainer MOD = new ModContainer(HeroVR.ID);

    @Override
    public void onInitialize() {
        EntityData.Saved.init();
        new HeroVR(BUS, MOD);
        BUS.post(new RegisterPayloadHandlersEvent());
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            NeoForge.EVENT_BUS.post(new ServerTickEvent.Post());
            // by now a client has said which packets it knows
            for (ServerPlayer p : List.copyOf(s.getPlayerList().getPlayers()))
                if (p.tickCount == 100 && !ServerPlayNetworking.canSend(p, RegisterPayloadHandlersEvent.version))
                    p.connection.disconnect(Component.literal("You need the same version of HeroVR as this server."));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> NeoForge.EVENT_BUS.post(new ServerStoppedEvent()));
        // a new body on the client: tell it again what this player wears
        ServerPlayerEvents.AFTER_RESPAWN.register((was, p, alive) -> {
            AttachmentType.tellAll(p, p);
            NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(p));
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> AttachmentType.tellAll(p, p));
    }
}
