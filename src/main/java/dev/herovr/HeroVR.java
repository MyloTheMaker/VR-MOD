package dev.herovr;

import com.mojang.logging.LogUtils;
import dev.herovr.ability.Abilities;
import dev.herovr.gear.ModContent;
import dev.herovr.net.Net;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(HeroVR.ID)
public final class HeroVR {
    public static final String ID = "herovr";
    public static final Logger LOG = LogUtils.getLogger();

    public HeroVR(IEventBus bus, ModContainer container) {
        Abilities.init();
        ModContent.register(bus);
        bus.addListener(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent.class, Net::register);
        NeoForge.EVENT_BUS.register(ServerEvents.class);
        container.registerConfig(ModConfig.Type.CLIENT, HeroConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, HeroConfig.SERVER_SPEC);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.NameFormat.class, dev.herovr.suit.Suits::nameFormat);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
