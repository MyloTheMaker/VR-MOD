package dev.herovr.client.rgb;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Which keys there are: the game's number for each, where it lies (6 rows, 22 columns, like Razer counts them) and what OpenRGB calls it. */
final class Board {
    private Board() {}

    static final int ROWS = 6, COLUMNS = 22;
    record Key(int code, int row, int column) {}

    static final Map<Integer, Key> KEYS = new HashMap<>();
    private static final Map<String, Integer> NAMES = new HashMap<>();

    private static void key(int code, int row, int column, String... names) {
        KEYS.put(code, new Key(code, row, column));
        for (String n : names) NAMES.put(n, code);
    }

    private static void row(int row, int column, String keys) {
        for (int i = 0; i < keys.length(); i++) key(keys.charAt(i), row, column + i, String.valueOf(keys.charAt(i)).toLowerCase(Locale.ROOT)); // GLFW counts letters and digits like ASCII
    }

    static {
        key(256, 0, 1, "escape");
        for (int i = 0; i < 12; i++) key(290 + i, 0, 3 + i, "f" + (i + 1));
        key(283, 0, 15, "print screen"); key(281, 0, 16, "scroll lock"); key(284, 0, 17, "pause/break");
        key(96, 1, 1, "`"); row(1, 2, "1234567890-="); key(259, 1, 14, "backspace");
        key(260, 1, 15, "insert"); key(268, 1, 16, "home"); key(266, 1, 17, "page up"); key(282, 1, 18, "num lock");
        key(331, 1, 19, "number pad /"); key(332, 1, 20, "number pad *"); key(333, 1, 21, "number pad -");
        key(258, 2, 1, "tab"); row(2, 2, "QWERTYUIOP[]"); key(92, 2, 14, "\\", "\\ (ansi)");
        key(261, 2, 15, "delete"); key(269, 2, 16, "end"); key(267, 2, 17, "page down");
        for (int i = 0; i < 3; i++) { key(327 + i, 2, 18 + i, "number pad " + (7 + i)); key(324 + i, 3, 18 + i, "number pad " + (4 + i)); key(321 + i, 4, 18 + i, "number pad " + (1 + i)); }
        key(334, 2, 21, "number pad +");
        key(280, 3, 1, "caps lock"); row(3, 2, "ASDFGHJKL;'"); key(257, 3, 14, "enter", "enter (iso)");
        key(340, 4, 1, "left shift"); row(4, 3, "ZXCVBNM,./"); key(344, 4, 14, "right shift"); key(265, 4, 16, "up arrow"); key(335, 4, 21, "number pad enter");
        key(341, 5, 1, "left control"); key(343, 5, 2, "left windows"); key(342, 5, 3, "left alt"); key(32, 5, 7, "space");
        key(346, 5, 11, "right alt"); key(347, 5, 12, "right windows"); key(348, 5, 13, "menu"); key(345, 5, 14, "right control");
        key(263, 5, 15, "left arrow"); key(264, 5, 16, "down arrow"); key(262, 5, 17, "right arrow"); key(320, 5, 19, "number pad 0"); key(330, 5, 20, "number pad .");
    }

    /** From an OpenRGB light's name ("Key: W") to the game's number, or -1. */
    static int named(String light) {
        String n = light.toLowerCase(Locale.ROOT).strip();
        if (n.startsWith("key:")) n = n.substring(4).strip();
        return NAMES.getOrDefault(n, -1);
    }
}
