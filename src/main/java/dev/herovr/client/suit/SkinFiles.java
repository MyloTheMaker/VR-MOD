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

    /** How a file is written as a suit skin (without wide or slim), to tell which one a suit is wearing. */
    private static final java.util.Map<Path, String> HASHES = new java.util.HashMap<>();
    static void forget() { HASHES.clear(); }

    static boolean is(Path f, String skin) {
        return skin.startsWith("file:") && skin.startsWith("file:" + HASHES.computeIfAbsent(f, k -> {
            try { return hash(Files.size(f) > 2_000_000 ? new byte[0] : Files.readAllBytes(f)); } catch (Exception e) { return "-"; }
        }));
    }

    private static String hash(byte[] b) throws java.security.NoSuchAlgorithmException {
        return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-1").digest(b));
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
                HASHES.put(f, hash(png));
                PacketDistributor.sendToServer(new Net.UploadSkin(png, SuitLooks.slim(im)));
                return null;
            }
        } catch (Exception e) {
            return "suit.herovr.unreadable";
        }
    }
}
