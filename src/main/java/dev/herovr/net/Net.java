package dev.herovr.net;

import dev.herovr.HeroVR;
import dev.herovr.ability.Ability;
import dev.herovr.ability.Abilities;
import dev.herovr.ability.PowerServer;
import dev.herovr.ability.StrengthAbilities;
import dev.herovr.gear.GearMenu;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.Side;
import dev.herovr.magic.Spells;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.function.Consumer;

/** Every packet. Client ones hand over to {@link #toClient}, which the client half sets, so servers never load client code. */
public final class Net {
    private Net() {}

    static final StreamCodec<ByteBuf, Vec3> VEC = StreamCodec.composite(
        ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    static final StreamCodec<ByteBuf, Side> SIDE = ByteBufCodecs.VAR_INT.map(Side::of, Side::ordinal);

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(HeroVR.id(name));
    }

    /** A power button went down or up. */
    public record Use(ResourceLocation ability, Side side, boolean press, Vec3 pos, Vec3 dir) implements CustomPacketPayload {
        public static final Type<Use> TYPE = Net.type("use");
        public static final StreamCodec<RegistryFriendlyByteBuf, Use> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Use::ability, SIDE, Use::side, ByteBufCodecs.BOOL, Use::press, VEC, Use::pos, VEC, Use::dir, Use::new);
        @Override public Type<Use> type() { return TYPE; }
    }

    /** Picked on the wheel. */
    public record Select(ResourceLocation ability, Side side, boolean second) implements CustomPacketPayload {
        public static final Type<Select> TYPE = Net.type("select");
        public static final StreamCodec<RegistryFriendlyByteBuf, Select> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Select::ability, SIDE, Select::side, ByteBufCodecs.BOOL, Select::second, Select::new);
        @Override public Type<Select> type() { return TYPE; }
    }

    /** 0 = open the gear screen, 1 = powers on, 2 = powers off, 3 = reading the tome, 4 = done reading, 5 = holding on to a wall, 6 = hero surge, 7 = call the hammer, 8 and 9 = my settings say the hammer's armor comes by itself, or not. */
    public record Action(int what) implements CustomPacketPayload {
        public static final Type<Action> TYPE = Net.type("action");
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::what, Action::new);
        @Override public Type<Action> type() { return TYPE; }
    }

    /** A web line. points: the anchor first, then every corner it has caught on. Empty = let go. Goes both ways. */
    public record Line(int entityId, Side side, List<Vec3> points) implements CustomPacketPayload {
        public static final Type<Line> TYPE = Net.type("line");
        public static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Line::entityId, SIDE, Line::side, VEC.apply(ByteBufCodecs.list(24)), Line::points, Line::new);
        @Override public Type<Line> type() { return TYPE; }
    }

    /** A flash of light or web between two points. */
    public record Beam(Vec3 from, Vec3 to, int color, float width, int life) implements CustomPacketPayload {
        public static final Type<Beam> TYPE = Net.type("beam");
        public static final StreamCodec<RegistryFriendlyByteBuf, Beam> CODEC = StreamCodec.composite(
            VEC, Beam::from, VEC, Beam::to, ByteBufCodecs.INT, Beam::color, ByteBufCodecs.FLOAT, Beam::width, ByteBufCodecs.VAR_INT, Beam::life, Beam::new);
        @Override public Type<Beam> type() { return TYPE; }
    }

    /** Something over there is about to hurt you. */
    public record Danger(Vec3 at) implements CustomPacketPayload {
        public static final Type<Danger> TYPE = Net.type("danger");
        public static final StreamCodec<RegistryFriendlyByteBuf, Danger> CODEC = StreamCodec.composite(VEC, Danger::at, Danger::new);
        @Override public Type<Danger> type() { return TYPE; }
    }

    /** Where a held power's hand is, every tick (only for powers that ask for it). */
    public record Track(Side side, Vec3 pos, Vec3 dir) implements CustomPacketPayload {
        public static final Type<Track> TYPE = Net.type("track");
        public static final StreamCodec<RegistryFriendlyByteBuf, Track> CODEC = StreamCodec.composite(SIDE, Track::side, VEC, Track::pos, VEC, Track::dir, Track::new);
        @Override public Type<Track> type() { return TYPE; }
    }

    /** A spell's pattern was drawn. */
    public record Cast(ResourceLocation spell, Side side, Vec3 pos, Vec3 dir) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = Net.type("cast");
        public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Cast::spell, SIDE, Cast::side, VEC, Cast::pos, VEC, Cast::dir, Cast::new);
        @Override public Type<Cast> type() { return TYPE; }
    }

    /** Make, change (index) or throw away (empty shape) a sigil. */
    public record EditSigil(int index, dev.herovr.magic.Sigil sigil) implements CustomPacketPayload {
        public static final Type<EditSigil> TYPE = Net.type("edit_sigil");
        public static final StreamCodec<RegistryFriendlyByteBuf, EditSigil> CODEC = StreamCodec.composite(ByteBufCodecs.INT, EditSigil::index, dev.herovr.magic.Sigil.STREAM_CODEC, EditSigil::sigil, EditSigil::new);
        @Override public Type<EditSigil> type() { return TYPE; }
    }

    /** Someone cast something: its pattern, to hang in the air. */
    public record Rune(Vec3 at, Vec3 facing, int color, float size, byte[] shape) implements CustomPacketPayload {
        public static final Type<Rune> TYPE = Net.type("rune");
        public static final StreamCodec<RegistryFriendlyByteBuf, Rune> CODEC = StreamCodec.composite(
            VEC, Rune::at, VEC, Rune::facing, ByteBufCodecs.INT, Rune::color, ByteBufCodecs.FLOAT, Rune::size, ByteBufCodecs.byteArray(dev.herovr.magic.Pattern.PACKED), Rune::shape, Rune::new);
        @Override public Type<Rune> type() { return TYPE; }
    }

    /** Real movements in VR: punch 0, ground slam 1, clap 2, core pushed in 3, axe or hammer swung 4, axe called 5, hand held out 6, hammer thrown 7. strength: 0 to 1. */
    public record Gesture(int kind, Side side, Vec3 pos, Vec3 dir, float strength) implements CustomPacketPayload {
        public static final Type<Gesture> TYPE = Net.type("gesture");
        public static final StreamCodec<RegistryFriendlyByteBuf, Gesture> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Gesture::kind, SIDE, Gesture::side, VEC, Gesture::pos, VEC, Gesture::dir, ByteBufCodecs.FLOAT, Gesture::strength, Gesture::new);
        @Override public Type<Gesture> type() { return TYPE; }
    }

    /** Which power a player's arm is holding, for the poses others see. */
    public record Holding(int entityId, Side side, java.util.Optional<ResourceLocation> ability) implements CustomPacketPayload {
        public static final Type<Holding> TYPE = Net.type("holding");
        public static final StreamCodec<RegistryFriendlyByteBuf, Holding> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Holding::entityId, SIDE, Holding::side, ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Holding::ability, Holding::new);
        @Override public Type<Holding> type() { return TYPE; }
    }

    /** A player used a tap or toggle ability, for the animation. */
    public record Acted(int entityId, Side side, ResourceLocation ability) implements CustomPacketPayload {
        public static final Type<Acted> TYPE = Net.type("acted");
        public static final StreamCodec<RegistryFriendlyByteBuf, Acted> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Acted::entityId, SIDE, Acted::side, ResourceLocation.STREAM_CODEC, Acted::ability, Acted::new);
        @Override public Type<Acted> type() { return TYPE; }
    }

    /** The Suits page: the suit's name, skin and whether its gear shows. */
    public record EditSuit(String name, String skin, boolean showGear) implements CustomPacketPayload {
        public static final Type<EditSuit> TYPE = Net.type("edit_suit");
        public static final StreamCodec<RegistryFriendlyByteBuf, EditSuit> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), EditSuit::name, ByteBufCodecs.stringUtf8(64), EditSuit::skin, ByteBufCodecs.BOOL, EditSuit::showGear, EditSuit::new);
        @Override public Type<EditSuit> type() { return TYPE; }
    }

    /** A skin picture for the suit on the Suits page. */
    public record UploadSkin(byte[] png, boolean slim) implements CustomPacketPayload {
        public static final Type<UploadSkin> TYPE = Net.type("upload_skin");
        public static final StreamCodec<RegistryFriendlyByteBuf, UploadSkin> CODEC = StreamCodec.composite(
            ByteBufCodecs.byteArray(dev.herovr.suit.SuitSkins.MAX_BYTES), UploadSkin::png, ByteBufCodecs.BOOL, UploadSkin::slim, UploadSkin::new);
        @Override public Type<UploadSkin> type() { return TYPE; }
    }

    /** "Show me that skin", and the picture. */
    public record AskSkin(String hash) implements CustomPacketPayload {
        public static final Type<AskSkin> TYPE = Net.type("ask_skin");
        public static final StreamCodec<RegistryFriendlyByteBuf, AskSkin> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(40), AskSkin::hash, AskSkin::new);
        @Override public Type<AskSkin> type() { return TYPE; }
    }

    public record SkinData(String hash, byte[] png) implements CustomPacketPayload {
        public static final Type<SkinData> TYPE = Net.type("skin_data");
        public static final StreamCodec<RegistryFriendlyByteBuf, SkinData> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(40), SkinData::hash, ByteBufCodecs.byteArray(dev.herovr.suit.SuitSkins.MAX_BYTES), SkinData::png, SkinData::new);
        @Override public Type<SkinData> type() { return TYPE; }
    }

    /** A rift turned you round. In VR only your own side can do that. */
    public record Turn(float degrees) implements CustomPacketPayload {
        public static final Type<Turn> TYPE = Net.type("turn");
        public static final StreamCodec<RegistryFriendlyByteBuf, Turn> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Turn::degrees, Turn::new);
        @Override public Type<Turn> type() { return TYPE; }
    }

    /** One of somebody's helper arms (0 to 3) reaches for this spot. */
    public record Strike(int player, int arm, Vec3 at) implements CustomPacketPayload {
        public static final Type<Strike> TYPE = Net.type("strike");
        public static final StreamCodec<RegistryFriendlyByteBuf, Strike> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Strike::player, ByteBufCodecs.VAR_INT, Strike::arm, ByteBufCodecs.VECTOR3F.map(Vec3::new, Vec3::toVector3f), Strike::at, Strike::new);
        @Override public Type<Strike> type() { return TYPE; }
    }

    /** Rumble a hand (0 left, 1 right, 2 both). */
    public record Buzz(int hands, float seconds, float strength) implements CustomPacketPayload {
        public static final Type<Buzz> TYPE = Net.type("buzz");
        public static final StreamCodec<RegistryFriendlyByteBuf, Buzz> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Buzz::hands, ByteBufCodecs.FLOAT, Buzz::seconds, ByteBufCodecs.FLOAT, Buzz::strength, Buzz::new);
        @Override public Type<Buzz> type() { return TYPE; }
    }

    /** Something short to draw (client/Shows). What the rest means depends on the kind. */
    public record Show(int kind, int id, Vec3 a, Vec3 b, int color, float size) implements CustomPacketPayload {
        /** WORD: a = where, size = damage. RING: a = middle, b = facing, size. STRETCH: a = to, size = side. FIST: a = from, b = how far, size = side. CLONES: a.x = ticks, size = how many.
            WHIP: a = to, size = side. DRONE: a = where it strikes, size = ticks. FLIP: size = ticks. DECOY: a = where, size = ticks.
            BIFROST: a = where, size = ticks. RAVEN: a = where to, b.x = 1 for both of them, b.y = whom they go for or -1, size = ticks. */
        public static final int WORD = 0, RING = 1, STRETCH = 2, FIST = 3, CLONES = 4,
            WHIP = 5, DRONE = 6, FLIP = 7, DECOY = 8, TENDRIL = 9, SPIKE = 10, BIFROST = 11, RAVEN = 12, HANDS = 13;
        public static final Type<Show> TYPE = Net.type("show");
        private static final StreamCodec<io.netty.buffer.ByteBuf, Vec3> V = ByteBufCodecs.VECTOR3F.map(Vec3::new, Vec3::toVector3f);
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Show::kind, ByteBufCodecs.VAR_INT, Show::id, V, Show::a, V, Show::b, ByteBufCodecs.INT, Show::color, ByteBufCodecs.FLOAT, Show::size, Show::new);
        @Override public Type<Show> type() { return TYPE; }
    }

    /** Ores around you. */
    public record Scan(List<net.minecraft.core.BlockPos> ores) implements CustomPacketPayload {
        public static final Type<Scan> TYPE = Net.type("scan");
        public static final StreamCodec<RegistryFriendlyByteBuf, Scan> CODEC = StreamCodec.composite(net.minecraft.core.BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), Scan::ores, Scan::new);
        @Override public Type<Scan> type() { return TYPE; }
    }

    /** Your hero meter, and how much longer a surge lasts. */
    public record Meter(float value, int surge) implements CustomPacketPayload {
        public static final Type<Meter> TYPE = Net.type("meter");
        public static final StreamCodec<RegistryFriendlyByteBuf, Meter> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Meter::value, ByteBufCodecs.VAR_INT, Meter::surge, Meter::new);
        @Override public Type<Meter> type() { return TYPE; }
    }

    /** Set by the client half. */
    public static Consumer<CustomPacketPayload> toClient = p -> {};

    public static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("18");
        r.playToServer(Use.TYPE, Use.CODEC, Net::onUse);
        r.playToServer(Select.TYPE, Select.CODEC, Net::onSelect);
        r.playToServer(Action.TYPE, Action.CODEC, Net::onAction);
        r.playBidirectional(Line.TYPE, Line.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp) onLine(p, sp); else toClient.accept(p);
        });
        r.playToClient(Beam.TYPE, Beam.CODEC, (p, c) -> toClient.accept(p));
        r.playToServer(Track.TYPE, Track.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) PowerServer.track(sp, p.side, p.pos, p.dir); });
        r.playToServer(Cast.TYPE, Cast.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) Spells.cast(sp, p.spell, p.side, p.pos, p.dir); });
        r.playToServer(Gesture.TYPE, Gesture.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) StrengthAbilities.gesture(sp, p.kind, p.side, p.pos, p.dir, p.strength); });
        r.playToClient(Holding.TYPE, Holding.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Acted.TYPE, Acted.CODEC, (p, c) -> toClient.accept(p));
        r.playToServer(EditSuit.TYPE, EditSuit.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) dev.herovr.suit.Suits.edit(sp, p.name, p.skin, p.showGear); });
        r.playToServer(UploadSkin.TYPE, UploadSkin.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) dev.herovr.suit.Suits.upload(sp, p.png, p.slim); });
        r.playToServer(AskSkin.TYPE, AskSkin.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) dev.herovr.suit.Suits.wantsSkin(sp, p.hash); });
        r.playToClient(SkinData.TYPE, SkinData.CODEC, (p, c) -> toClient.accept(p));
        r.playToServer(EditSigil.TYPE, EditSigil.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer sp) dev.herovr.magic.Sigils.edit(sp, p.index, p.sigil); });
        r.playToClient(Rune.TYPE, Rune.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Show.TYPE, Show.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Scan.TYPE, Scan.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Meter.TYPE, Meter.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Turn.TYPE, Turn.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Strike.TYPE, Strike.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Buzz.TYPE, Buzz.CODEC, (p, c) -> toClient.accept(p));
        r.playToClient(Danger.TYPE, Danger.CODEC, (p, c) -> toClient.accept(p));
    }

    private static void onUse(Use p, IPayloadContext c) {
        if (c.player() instanceof ServerPlayer sp) PowerServer.use(sp, p.ability, p.side, p.press, p.pos, p.dir);
    }

    private static void onSelect(Select p, IPayloadContext c) {
        if (!(c.player() instanceof ServerPlayer sp)) return;
        Ability a = Abilities.get(p.ability);
        Loadout l = Loadout.of(sp);
        if (a != null && a.handed && l.provides(a, p.side)) Loadout.set(sp, l.withSelected(p.side, a, p.second));
    }

    private static void onAction(Action p, IPayloadContext c) {
        if (!(c.player() instanceof ServerPlayer sp)) return;
        switch (p.what) {
            case 0 -> {
                if (sp.isAlive() && !sp.isSpectator())
                    sp.openMenu(new SimpleMenuProvider((id, inv, pl) -> new GearMenu(id, inv), Component.translatable("container.herovr.gear")));
            }
            case 3 -> holding(sp, Side.RIGHT, Abilities.READ_TOME);
            case 4 -> holding(sp, Side.RIGHT, null);
            case 5 -> { if (Loadout.of(sp).wears(dev.herovr.gear.ModContent.WEB_SHOOTER.get())) PowerServer.cushion(sp, 40); }
            case 6 -> dev.herovr.ability.HeroMeter.surge(sp);
            case 7 -> dev.herovr.ability.Hammer.summon(sp, Side.of(sp.getMainArm()), true);
            case 8, 9 -> sp.setData(dev.herovr.gear.ModContent.AUTO_ARMOR, p.what == 8);
            case 1, 2 -> Loadout.set(sp, Loadout.of(sp).withPowers(p.what == 1));
            default -> {}
        }
    }

    private static void onLine(Line p, ServerPlayer sp) {
        for (Vec3 v : p.points) if (!PowerServer.finite(v) || v.distanceToSqr(sp.position()) > 260 * 260) return;
        if (!PowerServer.line(sp, p.side, !p.points.isEmpty())) return;
        PacketDistributor.sendToPlayersTrackingEntity(sp, new Line(sp.getId(), p.side, p.points));
    }

    public static void beam(ServerPlayer from, Vec3 a, Vec3 b, int color, float width, int life) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(from, new Beam(a, b, color, width, life));
    }

    public static void holding(ServerPlayer p, Side side, Ability a) {
        PacketDistributor.sendToPlayersTrackingEntity(p, new Holding(p.getId(), side, java.util.Optional.ofNullable(a).map(x -> x.id)));
    }

    /** you too: toggles are switched from the wheel, so your own client waits for the server's yes. */
    public static void acted(ServerPlayer p, Side side, Ability a, boolean you) {
        Acted msg = new Acted(p.getId(), side, a.id);
        if (you) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, msg); else PacketDistributor.sendToPlayersTrackingEntity(p, msg);
    }

    public static void buzz(ServerPlayer to, int hands, float seconds, float strength) {
        PacketDistributor.sendToPlayer(to, new Buzz(hands, seconds, strength));
    }

    public static void rune(ServerPlayer p, Rune r) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, r); }

    /** For everyone who can see this entity. */
    public static void show(net.minecraft.world.entity.Entity near, Show s) {
        // what reaches wider looks it, too
        if (s.kind == Show.RING && dev.herovr.gear.Upgrades.wide() != 1) s = new Show(s.kind, s.id, s.a, s.b, s.color, (float) (s.size * dev.herovr.gear.Upgrades.wide()));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(near, s);
    }
    public static void meter(ServerPlayer to, float value, int surge) { PacketDistributor.sendToPlayer(to, new Meter(value, surge)); }

    public static void danger(ServerPlayer to, Vec3 at) { PacketDistributor.sendToPlayer(to, new Danger(at)); }
}
