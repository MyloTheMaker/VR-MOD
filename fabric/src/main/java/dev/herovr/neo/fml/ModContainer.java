package dev.herovr.neo.fml;

import dev.herovr.neo.fml.config.ModConfig;
import dev.herovr.neo.neoforge.common.ModConfigSpec;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;

public final class ModContainer {
    private final String id;
    public ModContainer(String id) { this.id = id; }
    public String getModId() { return id; }
    /** config/herovr-client.toml and config/herovr-server.toml */
    public void registerConfig(ModConfig.Type type, ModConfigSpec spec) {
        spec.load(FabricLoader.getInstance().getConfigDir().resolve(id + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml"));
    }
    /** The settings button is Mod Menu's here (dev.herovr.fabric.ModMenu). */
    public <T> void registerExtensionPoint(Class<T> type, T what) {}
}
