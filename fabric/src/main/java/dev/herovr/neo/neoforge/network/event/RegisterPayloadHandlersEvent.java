package dev.herovr.neo.neoforge.network.event;

import dev.herovr.neo.bus.api.Event;
import dev.herovr.neo.neoforge.attachment.AttachmentType;
import dev.herovr.neo.neoforge.network.handling.IPayloadContext;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public class RegisterPayloadHandlersEvent extends Event {
    /** Packets the client half still has to listen for. */
    public static final List<Client<?>> CLIENT = new ArrayList<>();
    /** Sent by nobody; a client that knows it has the same version of our packets (see dev.herovr.fabric.HeroVRFabric). */
    public static CustomPacketPayload.Type<Version> version;

    public interface Handler<T> { void handle(T packet, IPayloadContext context); }
    public record Client<T extends CustomPacketPayload>(CustomPacketPayload.Type<T> type, Handler<T> handler) {}
    public record Version() implements CustomPacketPayload { @Override public Type<Version> type() { return version; } }

    public Registrar registrar(String v) {
        version = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("herovr", "version_" + v));
        var r = new Registrar();
        r.playToClient(version, StreamCodec.unit(new Version()), (p, c) -> {});
        r.playToClient(AttachmentType.Sync.TYPE, AttachmentType.Sync.CODEC, (p, c) -> p.apply(c.player().level()));
        return r;
    }

    public static final class Registrar {
        public <T extends CustomPacketPayload> void playToServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Handler<T> h) {
            PayloadTypeRegistry.playC2S().register(type, codec);
            ServerPlayNetworking.registerGlobalReceiver(type, (p, c) -> h.handle(p, new IPayloadContext(c.player())));
        }

        public <T extends CustomPacketPayload> void playToClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Handler<T> h) {
            PayloadTypeRegistry.playS2C().register(type, codec);
            CLIENT.add(new Client<>(type, h));
        }

        public <T extends CustomPacketPayload> void playBidirectional(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Handler<T> h) {
            playToServer(type, codec, h);
            playToClient(type, codec, h);
        }
    }
}
