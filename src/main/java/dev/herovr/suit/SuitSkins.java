package dev.herovr.suit;

import dev.herovr.HeroVR;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import javax.annotation.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Suit skins on the server. A skin is written as:
 * <ul>
 * <li>"" - your own</li>
 * <li>herovr:dusk - one that comes with the mod</li>
 * <li>player:Name - that Minecraft account's skin (every client looks it up itself)</li>
 * <li>file:(sha1):wide or :slim - a picture a player uploaded, kept in (world)/herovr_skins and handed to whoever sees it</li>
 * </ul>
 */
public final class SuitSkins {
    private SuitSkins() {}

    /** The ones that come with the mod: textures/suit/(name).png. To add one, draw it and put it here and in the language file. */
    public static final List<String> BUILT_IN = List.of("dusk", "voltage", "riptide", "ember", "bulwark", "stardust", "vanguard", "courier", "scatter", "swarm", "symbiote", "titan", "phantom", "magma", "storm", "crystal", "weaver", "ronin", "arsenal", "skyhawk", "leviathan", "excavator", "railgun", "clockwork", "bones", "rampage", "blight", "brute", "hive", "remedy");

    /** Comes with its armor and can't be picked: it has holes where you show through. */
    public static final String THUNDER = "thunder";

    public static final int MAX_BYTES = 24000, MAX_NAME = 24;
    private static final int MAX_FILES = 4000;
    private static final Pattern KNOWN = Pattern.compile("herovr:[a-z_]{1,32}|player:[A-Za-z0-9_]{1,16}|file:[0-9a-f]{40}:(wide|slim)");

    private static Path folder(MinecraftServer s) { return s.getWorldPath(LevelResource.ROOT).resolve("herovr_skins"); }

    public static boolean valid(MinecraftServer s, String skin) {
        if (skin.isEmpty()) return true;
        if (!KNOWN.matcher(skin).matches()) return false;
        if (skin.startsWith("herovr:")) return BUILT_IN.contains(skin.substring(7));
        return !skin.startsWith("file:") || Files.exists(folder(s).resolve(skin.substring(5, 45) + ".png"));
    }

    /** Is this really a 64x64 PNG? Only its header is read here; clients read the rest, carefully. */
    public static boolean looksRight(byte[] b) {
        if (b.length < 57 || b.length > MAX_BYTES) return false;
        int[] start = {0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R', 0, 0, 0, 64, 0, 0, 0, 64};
        for (int i = 0; i < start.length; i++) if ((b[i] & 255) != start[i]) return false;
        return true;
    }

    /** Keeps an uploaded skin and returns how to write it, or null if it's no good. */
    @Nullable
    public static String store(MinecraftServer s, byte[] png, boolean slim) {
        if (!looksRight(png)) return null;
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(png));
            Path dir = folder(s), file = dir.resolve(hash + ".png");
            Files.createDirectories(dir);
            if (!Files.exists(file)) {
                try (var all = Files.list(dir)) { if (all.count() >= MAX_FILES) return null; }
                Files.write(file, png);
            }
            return "file:" + hash + (slim ? ":slim" : ":wide");
        } catch (Exception e) {
            HeroVR.LOG.error("Couldn't save a suit skin", e);
            return null;
        }
    }

    @Nullable
    public static byte[] load(MinecraftServer s, String hash) {
        if (!hash.matches("[0-9a-f]{40}")) return null;
        try {
            Path f = folder(s).resolve(hash + ".png");
            return Files.exists(f) ? Files.readAllBytes(f) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
