package dev.herovr.client.wii;

import dev.herovr.HeroVR;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Wii Remotes on Linux: the kernel shows each as /dev/hidraw something, and its Bluetooth program knows their PIN by itself. */
final class Linux {
    private Linux() {}

    static List<String> list() throws IOException {
        List<String> out = new ArrayList<>();
        File[] all = new File("/sys/class/hidraw").listFiles();
        if (all != null) for (File f : all) {
            Path about = f.toPath().resolve("device/uevent");
            if (!Files.isReadable(about)) continue;
            String s = Files.readString(about).toUpperCase(Locale.ROOT);
            if (s.contains("0000057E:00000306") || s.contains("0000057E:00000330")) out.add("/dev/" + f.getName());
        }
        return out;
    }

    static final class Hid implements Link {
        private final String path;
        private final RandomAccessFile file;
        private final BlockingQueue<byte[]> came = new ArrayBlockingQueue<>(64);
        private volatile boolean gone;

        Hid(String path) throws IOException {
            this.path = path;
            file = new RandomAccessFile(path, "rw");
            Thread t = new Thread(() -> {
                try {
                    byte[] b = new byte[64];
                    for (int n; (n = file.read(b)) > 0; ) if (!came.offer(java.util.Arrays.copyOf(b, n))) came.clear();
                } catch (IOException ignored) {}
                gone = true;
            }, "HeroVR Wii Remote (reading)");
            t.setDaemon(true);
            t.start();
        }

        @Override public String id() { return path; }

        @Override
        public int read(byte[] into, int ms) throws IOException {
            byte[] b;
            try { b = came.poll(ms, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { throw new IOException(e); }
            if (b == null) { if (gone) throw new IOException("it's gone"); return 0; }
            System.arraycopy(b, 0, into, 0, b.length);
            return b.length;
        }

        @Override public void write(byte[] report) throws IOException { file.write(report); }
        @Override public void close() { try { file.close(); } catch (IOException ignored) {} }
    }

    private static String run(String... command) throws IOException {
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        p.getOutputStream().close();
        String s = new String(p.getInputStream().readAllBytes());
        HeroVR.LOG.info("{}: {}", String.join(" ", command), s.strip());
        return s;
    }

    static int pair(Consumer<String> say) throws IOException {
        int n = 0;
        try { run("bluetoothctl", "--timeout", "5", "scan", "on"); } catch (IOException e) { say.accept("no_bluetooth"); return 0; }
        for (String line : run("bluetoothctl", "devices").split("\n")) {
            String[] w = line.strip().split(" ", 3);
            if (w.length < 3 || !w[2].startsWith("Nintendo RVL-CNT-01") || run("bluetoothctl", "info", w[1]).contains("Connected: yes")) continue;
            say.accept("found");
            run("bluetoothctl", "--timeout", "10", "pair", w[1]);
            run("bluetoothctl", "trust", w[1]);
            if (run("bluetoothctl", "--timeout", "10", "connect", w[1]).contains("successful")) n++;
        }
        return n;
    }
}
