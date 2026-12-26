package dev.herovr.neo.fml;

import net.fabricmc.loader.api.FabricLoader;

public final class ModList {
    private static final ModList IT = new ModList();
    public static ModList get() { return IT; }
    public boolean isLoaded(String mod) { return FabricLoader.getInstance().isModLoaded(mod); }
}
