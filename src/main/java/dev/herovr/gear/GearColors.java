package dev.herovr.gear;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

import java.util.List;

/** The three parts of a gadget you can recolor, as 0xRRGGBB: main, trim and glow. */
public record GearColors(int main, int trim, int glow) {
    public static final int PARTS = 3;

    public static final Codec<GearColors> CODEC = Codec.INT.listOf(PARTS, PARTS).xmap(l -> new GearColors(l.get(0), l.get(1), l.get(2)), c -> List.of(c.main, c.trim, c.glow));
    public static final StreamCodec<ByteBuf, GearColors> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT, GearColors::main, ByteBufCodecs.INT, GearColors::trim, ByteBufCodecs.INT, GearColors::glow, GearColors::new);

    public int get(int part) { return part == 0 ? main : part == 1 ? trim : glow; }

    public GearColors with(int part, int color) {
        return new GearColors(part == 0 ? color : main, part == 1 ? color : trim, part == 2 ? color : glow);
    }

    // ---- the bench's palette: 12 hues in pale, bright and dark, then a row of greys

    public static final int COLUMNS = 12, ROWS = 4;

    public static int palette(int i) {
        int col = Mth.clamp(i % COLUMNS, 0, COLUMNS - 1), row = i / COLUMNS;
        if (row >= 3) {
            int g = 20 + col * 235 / (COLUMNS - 1);
            return g << 16 | g << 8 | g;
        }
        float s = row == 0 ? 0.45f : row == 1 ? 0.85f : 0.8f, v = row == 2 ? 0.5f : 1f;
        return Mth.hsvToRgb(col / (float) COLUMNS, s, v) & 0xFFFFFF;
    }
}
