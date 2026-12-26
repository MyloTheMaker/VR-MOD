package dev.herovr.neo.neoforge.attachment;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** Data on an entity. Fabric keeps and saves it; telling clients about it is done here. */
public final class AttachmentType<T> {
    /** The ones clients hear about. */
    private static final Map<ResourceLocation, AttachmentType<?>> SYNCED = new LinkedHashMap<>();

    private final Supplier<T> fresh;
    private final Codec<T> codec;
    private final boolean keep;
    private final BiPredicate<Entity, ServerPlayer> who;
    private final StreamCodec<? super RegistryFriendlyByteBuf, T> stream;
    private net.fabricmc.fabric.api.attachment.v1.AttachmentType<T> real;

    private AttachmentType(Builder<T> b) { fresh = b.fresh; codec = b.codec; keep = b.keep; who = b.who; stream = b.stream; }

    public static <T> Builder<T> builder(Supplier<T> fresh) { return new Builder<>(fresh); }

    public static final class Builder<T> {
        private final Supplier<T> fresh;
        private Codec<T> codec;
        private boolean keep;
        private BiPredicate<Entity, ServerPlayer> who = (e, p) -> true;
        private StreamCodec<? super RegistryFriendlyByteBuf, T> stream;
        private Builder(Supplier<T> fresh) { this.fresh = fresh; }
        public Builder<T> serialize(Codec<T> c) { codec = c; return this; }
        public Builder<T> copyOnDeath() { keep = true; return this; }
        public Builder<T> sync(StreamCodec<? super RegistryFriendlyByteBuf, T> s) { stream = s; return this; }
        public Builder<T> sync(BiPredicate<Entity, ServerPlayer> to, StreamCodec<? super RegistryFriendlyByteBuf, T> s) { who = to; return sync(s); }
        public AttachmentType<T> build() { return new AttachmentType<>(this); }
    }

    public void register(ResourceLocation id) {
        var b = AttachmentRegistry.<T>builder();
        if (codec != null) b.persistent(codec);
        if (keep) b.copyOnDeath();
        real = b.buildAndRegister(id);
        if (stream != null) SYNCED.put(id, this);
    }

    public T get(Entity e) {
        T t = ((AttachmentTarget) e).getAttached(real);
        return t != null ? t : fresh.get();
    }

    public boolean has(Entity e) { return ((AttachmentTarget) e).hasAttached(real); }

    /** null = take it off. */
    public void set(Entity e, T value) {
        if (value == null) ((AttachmentTarget) e).removeAttached(real); else ((AttachmentTarget) e).setAttached(real, value);
        if (stream == null || e.level().isClientSide) return;
        for (ServerPlayer p : PlayerLookup.tracking(e)) if (p != e) tell(e, p);
        if (e instanceof ServerPlayer p && p.connection != null) tell(e, p);
    }

    private void tell(Entity e, ServerPlayer to) {
        if (!who.test(e, to)) return;
        T value = ((AttachmentTarget) e).getAttached(real);
        byte[] data = null;
        if (value != null) {
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), e.registryAccess());
            stream.encode(buf, value);
            data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            buf.release();
        }
        ServerPlayNetworking.send(to, new Sync(e.getId(), real.identifier(), Optional.ofNullable(data)));
    }

    /** Everything there is to know about it, for someone who just started seeing it (or for its own player). */
    public static void tellAll(Entity e, ServerPlayer to) {
        for (AttachmentType<?> a : SYNCED.values()) if (a.has(e)) a.tell(e, to);
    }

    public record Sync(int entity, ResourceLocation what, Optional<byte[]> data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("herovr", "attachment"));
        private static final StreamCodec<ByteBuf, Optional<byte[]>> BYTES = ByteBufCodecs.optional(ByteBufCodecs.byteArray(1 << 19));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Sync::entity, ResourceLocation.STREAM_CODEC, Sync::what, BYTES, Sync::data, Sync::new);
        @Override public Type<Sync> type() { return TYPE; }

        /** On the client. */
        public void apply(Level level) {
            Entity e = level.getEntity(entity);
            AttachmentType<?> a = SYNCED.get(what);
            if (e != null && a != null) read(a, e);
        }

        private <A> void read(AttachmentType<A> a, Entity e) {
            a.set(e, data.map(b -> a.stream.decode(new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(b), e.registryAccess()))).orElse(null));
        }
    }
}
