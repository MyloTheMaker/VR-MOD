package dev.herovr.client.suit;

import com.mojang.blaze3d.platform.NativeImage;
import dev.herovr.HeroVR;
import dev.herovr.net.Net;
import dev.herovr.suit.SuitSkins;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Your own skin pictures: PNG files in config/herovr/skins. */
final class SkinFiles {
    private SkinFiles() {}

    static Path folder() {
        Path p = FMLPaths.CONFIGDIR.get().resolve("herovr/skins");
        try { Files.createDirectories(p); } catch (Exception e) { HeroVR.LOG.warn("Couldn't make the skins folder", e); }
        return p;
    }

    static List<Path> list() {
        try (var s = Files.list(folder())) {
            return s.filter(f -> f.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")).sorted().limit(200).toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    static String name(Path f) { return f.getFileName().toString().replaceFirst("(?i)\\.png$", ""); }

    /** Copies dropped files in. Returns how many were pictures. */
    static int add(List<Path> files) {
        int n = 0;
        for (Path f : files) {
            if (!f.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) continue;
            try { Files.copy(f, folder().resolve(f.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING); n++; } catch (Exception ignored) {}
        }
        return n;
    }

    /** Sends a file to the server for the suit on the page. Returns a language key for what's wrong with it, or null. */
    static String send(Path f) {
        try {
            byte[] raw = Files.readAllBytes(f);
            if (raw.length > 2_000_000) return "suit.herovr.too_big";
            try (NativeImage im = NativeImage.read(new ByteArrayInputStream(raw))) {
                if (im.getWidth() != 64 || im.getHeight() != 64) return "suit.herovr.wrong_size";
                // some editors stuff extra data into the file: then only the picture itself goes
                byte[] png = SuitSkins.looksRight(raw) ? raw : im.asByteArray();
                if (!SuitSkins.looksRight(png)) return "suit.herovr.too_big";
                PacketDistributor.sendToServer(new Net.UploadSkin(png, SuitLooks.slim(im)));
                return null;
            }
        } catch (Exception e) {
            return "suit.herovr.unreadable";
        }
    }
}
