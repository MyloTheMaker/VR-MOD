package dev.herovr.client.suit;

import com.mojang.blaze3d.platform.NativeImage;
import dev.herovr.HeroVR;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.net.Net;
import dev.herovr.suit.SuitItem;
import dev.herovr.suit.SuitSkins;
import dev.herovr.suit.Suits;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** How suited-up players look on your screen: their suit's skin instead of their own, fetched once and remembered. */
public final class SuitLooks {
    private SuitLooks() {}

    private record Picture(ResourceLocation at) {}

    private static final Map<String, Picture> FILES = new HashMap<>();
    private static final Map<String, Long> ASKED = new HashMap<>();
    private static final Map<String, CompletableFuture<PlayerSkin>> PLAYERS = new HashMap<>();
    /** By the player itself, not its number: after respawning you're a new one with the same number. */
    private static final Map<Player, String> NAMES = new java.util.IdentityHashMap<>();

    /** While the Suits page draws you: the suit being worked on. */
    @Nullable static ItemStack preview;

    /** A player's loadout for drawing: the real one, or just the suit on the Suits page. */
    public static Loadout loadout(Player p) {
        return preview != null && p == Minecraft.getInstance().player ? Loadout.EMPTY.withGear(GearSlot.SUIT, preview).withOn(dev.herovr.ability.Abilities.SUIT_UP, true) : Loadout.of(p);
    }

    /** From the skin mixin: the suit's skin, or null to keep their own. */
    @Nullable
    public static PlayerSkin skin(AbstractClientPlayer p) {
        Loadout l = loadout(p);
        if (l.isOn(dev.herovr.ability.Abilities.SHADE_FORM)) return of(HeroVR.id("textures/suit/shade.png"), false);
        if (l.armored()) return null; // that goes over you, see client/mech
        return l.suited() ? resolve(SuitItem.data(l.own(GearSlot.SUIT)).skin()) : null;
    }

    private static PlayerSkin of(ResourceLocation texture, boolean slim) {
        return new PlayerSkin(texture, null, null, null, slim ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, true);
    }

    /** Null while it isn't here yet (or if it's your own). */
    @Nullable
    public static PlayerSkin resolve(String skin) {
        if (skin.startsWith("herovr:")) {
            String name = skin.substring(7);
            return SuitSkins.BUILT_IN.contains(name) || name.equals(SuitSkins.THUNDER) ? of(HeroVR.id("textures/suit/" + name + ".png"), false) : null;
        }
        if (skin.startsWith("player:")) {
            var f = PLAYERS.computeIfAbsent(skin.substring(7).toLowerCase(java.util.Locale.ROOT), name -> SkullBlockEntity.fetchGameProfile(name)
                .thenComposeAsync(o -> o.isPresent() ? Minecraft.getInstance().getSkinManager().getOrLoad(o.get()) : CompletableFuture.completedFuture(null), Minecraft.getInstance()));
            PlayerSkin s = f.isDone() && !f.isCompletedExceptionally() ? f.getNow(null) : null;
            return s == null ? null : of(s.texture(), s.model() == PlayerSkin.Model.SLIM);
        }
        if (skin.startsWith("file:") && skin.length() == 50) {
            String hash = skin.substring(5, 45);
            Picture pic = FILES.get(hash);
            if (pic != null) return of(pic.at, skin.endsWith(":slim"));
            long now = Util.getMillis();
            if (now - ASKED.getOrDefault(hash, -10000L) > 4000 && Minecraft.getInstance().getConnection() != null) {
                ASKED.put(hash, now);
                PacketDistributor.sendToServer(new Net.AskSkin(hash));
            }
        }
        return null;
    }

    /** A picture came from the server. */
    public static void receive(String hash, byte[] png) {
        if (FILES.containsKey(hash) || !SuitSkins.looksRight(png)) return;
        try {
            NativeImage im = NativeImage.read(new ByteArrayInputStream(png));
            if (im.getWidth() != 64 || im.getHeight() != 64) { im.close(); return; }
            solid(im);
            ResourceLocation at = HeroVR.id("suit_skin/" + hash);
            Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(im));
            FILES.put(hash, new Picture(at));
        } catch (Exception e) {
            HeroVR.LOG.warn("Couldn't read a suit skin: {}", e.toString());
        }
    }

    /** As the game does with real skins: no see-through bodies, only the outer layer may have holes. */
    private static void solid(NativeImage im) {
        for (int[] r : new int[][]{{0, 0, 32, 16}, {0, 16, 64, 32}, {16, 48, 48, 64}})
            for (int x = r[0]; x < r[2]; x++) for (int y = r[1]; y < r[3]; y++) im.setPixelRGBA(x, y, im.getPixelRGBA(x, y) | 0xFF000000);
    }

    /** Skins for thin arms leave the arms' last column empty. */
    static boolean slim(NativeImage im) { return (im.getPixelRGBA(54, 20) >>> 24) == 0; }

    /** Name tags are remembered by the game, so tell it when someone's hero name changed. */
    public static void tick(Minecraft mc) {
        for (Player p : mc.level.players()) {
            String now = Suits.heroName(p);
            if (!now.equals(NAMES.put(p, now))) p.refreshDisplayName();
        }
        NAMES.keySet().removeIf(p -> p.isRemoved() || p.level() != mc.level);
    }

    public static void clear() { NAMES.clear(); ASKED.clear(); }
}
