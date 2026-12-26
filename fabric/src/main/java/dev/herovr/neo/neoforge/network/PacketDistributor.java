package dev.herovr.neo.neoforge.network;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class PacketDistributor {
    private PacketDistributor() {}

    /** Set by the client half. */
    public static Consumer<CustomPacketPayload> toServer = p -> { throw new IllegalStateException("Only on a client"); };

    public static void sendToServer(CustomPacketPayload p) { toServer.accept(p); }
    public static void sendToPlayer(ServerPlayer to, CustomPacketPayload p) { ServerPlayNetworking.send(to, p); }
    public static void sendToPlayersTrackingEntity(Entity e, CustomPacketPayload p) { for (ServerPlayer to : PlayerLookup.tracking(e)) if (to != e) sendToPlayer(to, p); }
    public static void sendToPlayersTrackingEntityAndSelf(Entity e, CustomPacketPayload p) {
        sendToPlayersTrackingEntity(e, p);
        if (e instanceof ServerPlayer me) sendToPlayer(me, p);
    }
}
