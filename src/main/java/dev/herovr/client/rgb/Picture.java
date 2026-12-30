package dev.herovr.client.rgb;

import java.util.Map;

/** A color for every place, and for the keys that have a name. */
record Picture(int[] spots, Map<Integer, Integer> keys) {
    int spot(int row, int column) { return spots[row * Board.COLUMNS + column]; }
    int key(int code) { return keys.getOrDefault(code, 0); }

    /** One color on one key. */
    static Picture only(int code, int color) {
        int[] s = new int[Board.ROWS * Board.COLUMNS];
        Board.Key k = Board.KEYS.get(code);
        s[k.row() * Board.COLUMNS + k.column()] = color;
        return new Picture(s, Map.of(code, color));
    }
}
