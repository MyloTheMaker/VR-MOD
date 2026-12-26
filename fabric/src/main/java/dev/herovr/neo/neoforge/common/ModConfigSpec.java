package dev.herovr.neo.neoforge.common;

import dev.herovr.HeroVR;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** A settings file: "name = value" lines with a comment above each, the same as NeoForge writes for this mod. */
public final class ModConfigSpec {
    private final Map<String, ConfigValue<?>> all;
    private Path file;

    private ModConfigSpec(Map<String, ConfigValue<?>> all) { this.all = all; }

    public void load(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) for (String line : Files.readAllLines(file)) {
                int eq = line.indexOf('=');
                ConfigValue<?> v = eq < 0 || line.strip().startsWith("#") ? null : all.get(line.substring(0, eq).strip());
                if (v != null) v.read(line.substring(eq + 1).strip());
            }
        } catch (IOException | RuntimeException e) {
            HeroVR.LOG.warn("Couldn't read {}, using the defaults for the rest", file, e);
        }
        save();
    }

    public void save() {
        if (file == null) return;
        StringBuilder s = new StringBuilder();
        for (ConfigValue<?> v : all.values()) {
            for (String c : v.comment) s.append('#').append(c).append('\n');
            s.append(v.name).append(" = ").append(v.get()).append("\n\n");
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, s);
        } catch (IOException e) {
            HeroVR.LOG.warn("Couldn't save {}", file, e);
        }
    }

    public static class ConfigValue<T> implements Supplier<T> {
        final String name;
        final String[] comment;
        private final T def;
        private volatile T value;
        ConfigValue(String name, String[] comment, T def) { this.name = name; this.comment = comment; this.def = value = def; }
        @Override public T get() { return value; }
        public T getDefault() { return def; }
        public void set(T v) { value = v; }
        void read(String s) {}
    }

    public static final class BooleanValue extends ConfigValue<Boolean> {
        BooleanValue(String name, String[] comment, boolean def) { super(name, comment, def); }
        @Override void read(String s) { if (s.equals("true") || s.equals("false")) set(s.equals("true")); }
    }

    public static final class DoubleValue extends ConfigValue<Double> {
        private final double min, max;
        DoubleValue(String name, String[] comment, double def, double min, double max) { super(name, comment, def); this.min = min; this.max = max; }
        @Override void read(String s) {
            try { double d = Double.parseDouble(s); if (!Double.isNaN(d)) set(Math.clamp(d, min, max)); } catch (NumberFormatException e) { /* the default, then */ }
        }
    }

    public static final class Builder {
        private final Map<String, ConfigValue<?>> all = new LinkedHashMap<>();
        private String[] comment = {};
        public Builder comment(String... c) { comment = c; return this; }
        private <V extends ConfigValue<?>> V add(V v) { all.put(v.name, v); comment = new String[0]; return v; }
        public BooleanValue define(String name, boolean def) { return add(new BooleanValue(name, comment, def)); }
        public DoubleValue defineInRange(String name, double def, double min, double max) { return add(new DoubleValue(name, comment, def, min, max)); }
        public ModConfigSpec build() { return new ModConfigSpec(all); }
    }
}
