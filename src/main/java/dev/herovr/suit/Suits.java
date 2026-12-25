package dev.herovr.suit;

import dev.herovr.HeroConfig;
import dev.herovr.HeroVR;
import dev.herovr.ability.PowerServer;
import dev.herovr.gear.GearSlot;
import dev.herovr.gear.Loadout;
import dev.herovr.gear.ModContent;
import dev.herovr.net.Net;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Hero names, and what the suit page asks the server for. */
public final class Suits {
    private Suits() {}

    /** What a suited-up player is called, or "" for their own name. */
    public static String heroName(Player p) {
        Loadout l = Loadout.of(p);
        return l.suited() ? SuitItem.data(l.own(GearSlot.SUIT)).name() : "";
    }

    /** Chat, name tags and death messages. The player list keeps the real name, and so does hovering over it in chat. */
    public static void nameFormat(PlayerEvent.NameFormat e) {
        String name = heroName(e.getEntity());
        if (!name.isBlank()) e.setDisplayname(Component.literal(name));
    }

    /** Plain text, not too long, and not somebody else's name. Null = not allowed. */
    public static String cleanName(ServerPlayer p, String wanted) {
        String s = StringUtil.filterText(wanted).replace("\u00a7", "").strip();
        if (s.length() > SuitSkins.MAX_NAME) s = s.substring(0, SuitSkins.MAX_NAME).strip();
        if (s.equalsIgnoreCase(p.getGameProfile().getName())) return s;
        if (p.server != null) {
            for (ServerPlayer o : p.server.getPlayerList().getPlayers()) if (o != p && s.equalsIgnoreCase(o.getGameProfile().getName())) return null;
            // operators can't be impersonated even while they're away
            for (String op : p.server.getPlayerList().getOpNames()) if (s.equalsIgnoreCase(op)) return null;
        }
        return s;
    }

    private static ItemStack editing(ServerPlayer p) { return p.containerMenu instanceof SuitMenu m ? m.suit() : ItemStack.EMPTY; }

    private static void set(ItemStack suit, SuitData d) { suit.set(ModContent.SUIT_DATA.get(), d); }

    public static void edit(ServerPlayer p, String name, String skin, boolean showGear) {
        ItemStack suit = editing(p);
        if (!(suit.getItem() instanceof SuitItem)) return;
        SuitData d = SuitItem.data(suit);
        if (!name.equals(d.name())) {
            String clean = cleanName(p, name);
            if (clean == null) p.displayClientMessage(Component.translatable("message.herovr.name_taken"), true);
            else d = d.withName(clean);
        }
        if (!skin.equals(d.skin()) && SuitSkins.valid(p.server, skin)) d = d.withSkin(skin);
        set(suit, d.withShowGear(showGear));
    }

    public static void upload(ServerPlayer p, byte[] png, boolean slim) {
        ItemStack suit = editing(p);
        if (!(suit.getItem() instanceof SuitItem) || !PowerServer.ready(p, HeroVR.id("skin_upload"), 20)) return;
        String skin = HeroConfig.ALLOW_SKIN_UPLOADS.get() ? SuitSkins.store(p.server, png, slim) : null;
        if (skin == null) p.sendSystemMessage(Component.translatable("message.herovr.skin_refused"));
        else set(suit, SuitItem.data(suit).withSkin(skin));
    }

    public static void wantsSkin(ServerPlayer p, String hash) {
        if (hash.length() != 40 || !PowerServer.ready(p, HeroVR.id("skin_ask"), 1)) return;
        byte[] b = SuitSkins.load(p.server, hash);
        if (b != null) PacketDistributor.sendToPlayer(p, new Net.SkinData(hash, b));
    }
}
