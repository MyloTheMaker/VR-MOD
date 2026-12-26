package dev.herovr.neo.fml.loading;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

public final class LoadingModList {
    private static final LoadingModList IT = new LoadingModList();
    public static LoadingModList get() { return IT; }
    public ModFile getModFileById(String mod) { return FabricLoader.getInstance().getModContainer(mod).map(ModFile::new).orElse(null); }

    public record ModFile(ModContainer mod) {
        public ModFile getFile() { return this; }
        /** Might not exist. */
        public Path findResource(String path) { return mod.findPath(path).orElseGet(() -> Path.of("herovr-no-such-file")); }
    }
}
