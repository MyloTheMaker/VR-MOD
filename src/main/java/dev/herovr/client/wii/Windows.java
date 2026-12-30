package dev.herovr.client.wii;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Wii Remotes on Windows, with nothing but Windows' own libraries: finding them among the HID devices, talking to them, and
 * pairing. Windows' settings ask for a PIN there; a remote's PIN is six raw bytes nobody could type, so this hands them over.
 */
final class Windows {
    private Windows() {}

    private static final Pointer NONE = new Pointer(-1);
    private static final NativeLibrary KERNEL = NativeLibrary.getInstance("kernel32"), SETUP = NativeLibrary.getInstance("setupapi"), HID = NativeLibrary.getInstance("hid");

    private static int kernel(String f, Object... args) { return KERNEL.getFunction(f).invokeInt(args); }
    private static boolean bad(Pointer p) { return p == null || p.equals(NONE); }

    /** The paths of all Wii Remotes that are connected. */
    static List<String> list() {
        List<String> out = new ArrayList<>();
        Memory guid = new Memory(16);
        HID.getFunction("HidD_GetHidGuid").invokeVoid(new Object[]{guid});
        Pointer set = SETUP.getFunction("SetupDiGetClassDevsW").invokePointer(new Object[]{guid, null, null, 0x12}); // present, interfaces
        if (bad(set)) return out;
        try {
            Function next = SETUP.getFunction("SetupDiEnumDeviceInterfaces"), detail = SETUP.getFunction("SetupDiGetDeviceInterfaceDetailW");
            for (int i = 0; i < 4096; i++) {
                Memory one = new Memory(32);
                one.clear();
                one.setInt(0, 32);
                if (next.invokeInt(new Object[]{set, null, guid, i, one}) == 0) break;
                Memory d = new Memory(2048);
                d.clear();
                d.setInt(0, 8);
                if (detail.invokeInt(new Object[]{set, one, d, 2048, null, null}) == 0) continue;
                String path = d.getWideString(4), p = path.toLowerCase(Locale.ROOT);
                // through Bluetooth "vid&0002057e_pid&0306", through an adapter "vid_057e&pid_0306"; the newer ones are 0330
                if (p.contains("057e") && (p.contains("pid&0306") || p.contains("pid_0306") || p.contains("pid&0330") || p.contains("pid_0330"))) out.add(path);
            }
        } finally { SETUP.getFunction("SetupDiDestroyDeviceInfoList").invokeInt(new Object[]{set}); }
        return out;
    }

    static final class Hid implements Link {
        private static final int SIZE = 22, PENDING = 997;
        private final String path;
        private final Pointer file;
        private final Memory in = new Memory(64), out = new Memory(64), reading = new Memory(32), writing = new Memory(32);
        private final Pointer came, went;
        private boolean waiting, closed;

        Hid(String path) throws IOException {
            this.path = path;
            Memory name = new Memory((path.length() + 1) * 2L);
            name.setWideString(0, path);
            file = KERNEL.getFunction("CreateFileW").invokePointer(new Object[]{name, 0xC0000000, 3, null, 3, 0x40000000, null}); // read and write, shared, overlapped
            if (bad(file)) throw new IOException("Windows error " + Native.getLastError());
            came = KERNEL.getFunction("CreateEventW").invokePointer(new Object[]{null, 1, 0, null});
            went = KERNEL.getFunction("CreateEventW").invokePointer(new Object[]{null, 1, 0, null});
        }

        @Override public String id() { return path; }

        private static void fresh(Memory o, Pointer event) { o.clear(); o.setPointer(24, event); kernel("ResetEvent", event); }

        @Override
        public int read(byte[] into, int ms) throws IOException {
            if (!waiting) {
                fresh(reading, came);
                if (kernel("ReadFile", file, in, SIZE, null, reading) == 0) { int e = Native.getLastError(); if (e != PENDING) throw new IOException("Windows error " + e); }
                waiting = true;
            }
            if (kernel("WaitForSingleObject", came, ms) != 0) return 0; // it goes on waiting for the next time
            waiting = false;
            IntByReference n = new IntByReference();
            if (kernel("GetOverlappedResult", file, reading, n, 0) == 0) throw new IOException("Windows error " + Native.getLastError());
            int got = Math.min(n.getValue(), into.length);
            in.read(0, into, 0, got);
            return got;
        }

        @Override
        public void write(byte[] report) throws IOException {
            out.clear();
            out.write(0, report, 0, report.length);
            fresh(writing, went);
            int e = 0;
            if (kernel("WriteFile", file, out, SIZE, null, writing) == 0 && (e = Native.getLastError()) == PENDING) {
                IntByReference n = new IntByReference();
                if (kernel("WaitForSingleObject", went, 1000) != 0) kernel("CancelIoEx", file, writing);
                e = kernel("GetOverlappedResult", file, writing, n, 1) != 0 ? 0 : Native.getLastError();
            }
            // some drivers only take them the other way
            if (e != 0 && HID.getFunction("HidD_SetOutputReport").invokeInt(new Object[]{file, out, SIZE}) == 0) throw new IOException("Windows error " + e);
        }

        @Override
        public void close() {
            if (closed) return;
            closed = true;
            kernel("CancelIoEx", file, null);
            if (waiting) kernel("GetOverlappedResult", file, reading, new IntByReference(), 1); // Windows still had our memory
            kernel("CloseHandle", file);
            kernel("CloseHandle", came);
            kernel("CloseHandle", went);
        }
    }

    // ---------------------------------------------------------------- pairing

    private static Function bluetooth(String f) {
        Memory name = new Memory(32);
        name.setWideString(0, "bthprops.cpl");
        Pointer lib = KERNEL.getFunction("LoadLibraryW").invokePointer(new Object[]{name}), at = lib == null ? null : KERNEL.getFunction("GetProcAddress").invokePointer(new Object[]{lib, f});
        if (at == null) throw new UnsupportedOperationException("Windows has no " + f);
        return Function.getFunction(at);
    }

    /** {00001124-0000-1000-8000-00805F9B34FB}: "this is a keyboard, a mouse or the like". */
    private static Memory hidService() {
        Memory g = new Memory(16);
        g.write(0, new byte[]{0x24, 0x11, 0, 0, 0, 0, 0, 0x10, (byte) 0x80, 0, 0, (byte) 0x80, 0x5F, (byte) 0x9B, 0x34, (byte) 0xFB}, 0, 16);
        return g;
    }

    /** How many Bluetooth radios there are. */
    static int radios() { return forRadios(r -> {}); }

    private static int forRadios(Consumer<Pointer> each) {
        Memory ask = new Memory(4);
        ask.setInt(0, 4);
        PointerByReference radio = new PointerByReference();
        Pointer find = bluetooth("BluetoothFindFirstRadio").invokePointer(new Object[]{ask, radio});
        if (find == null) return 0;
        int n = 0;
        do {
            n++;
            try { each.accept(radio.getValue()); } finally { kernel("CloseHandle", radio.getValue()); }
        } while (bluetooth("BluetoothFindNextRadio").invokeInt(new Object[]{find, radio}) != 0);
        bluetooth("BluetoothFindRadioClose").invokeInt(new Object[]{find});
        return n;
    }

    /** One look around, about 4 seconds for each radio. Pairs every remote whose red button was pressed and gives how many that were. */
    static int pair(Consumer<String> say) {
        int[] done = {0};
        int radios = forRadios(radio -> {
            Memory about = new Memory(520);
            about.clear();
            about.setInt(0, 520);
            if (bluetooth("BluetoothGetRadioInfo").invokeInt(new Object[]{radio, about}) != 0) return;
            Memory ask = new Memory(40);
            ask.clear();
            ask.setInt(0, 40);
            for (int i = 1; i <= 5; i++) ask.setInt(i * 4L, 1); // all kinds, and really look
            ask.setByte(24, (byte) 3); // times 1.28 seconds
            ask.setPointer(32, radio);
            Memory device = new Memory(560);
            device.clear();
            device.setInt(0, 560);
            Pointer find = bluetooth("BluetoothFindFirstDevice").invokePointer(new Object[]{ask, device});
            if (find == null) return;
            do {
                if (!device.getWideString(64).startsWith("Nintendo RVL-CNT-01") || device.getInt(20) != 0) continue; // something else, or it's connected
                say.accept("found");
                if (device.getInt(24) != 0) bluetooth("BluetoothRemoveDevice").invokeInt(new Object[]{device.share(8)}); // an old pairing that doesn't work any more
                // the PIN after the red button: this computer's own Bluetooth address, backwards. That's how it lies in memory.
                Memory pin = new Memory(12);
                for (int i = 0; i < 6; i++) pin.setShort(i * 2L, (short) (about.getByte(8 + i) & 255));
                int e = bluetooth("BluetoothAuthenticateDevice").invokeInt(new Object[]{null, radio, device, pin, 6});
                dev.herovr.HeroVR.LOG.info("Pairing a Wii Remote: {}", e);
                // asking for its services makes the remote keep the pairing
                if (e == 0) bluetooth("BluetoothEnumerateInstalledServices").invokeInt(new Object[]{radio, device, new IntByReference(0), null});
                // without a pairing (after 1 and 2 together) it still connects, until it's switched off
                int s = bluetooth("BluetoothSetServiceState").invokeInt(new Object[]{radio, device, hidService(), 1});
                dev.herovr.HeroVR.LOG.info("Connecting it: {}", s);
                if (s == 0 || e == 0) done[0]++;
            } while (bluetooth("BluetoothFindNextDevice").invokeInt(new Object[]{find, device}) != 0);
            bluetooth("BluetoothFindDeviceClose").invokeInt(new Object[]{find});
        });
        if (radios == 0) say.accept("no_bluetooth");
        return done[0];
    }

    /** For tools/ci on a real Windows: every function is there and takes what we give it. */
    static void check() throws IOException {
        System.out.println("HID remotes: " + list() + ", radios: " + radios() + ", pairing: " + pair(System.out::println));
        for (String f : new String[]{"BluetoothGetRadioInfo", "BluetoothFindFirstDevice", "BluetoothFindNextDevice", "BluetoothFindDeviceClose", "BluetoothRemoveDevice", "BluetoothAuthenticateDevice", "BluetoothEnumerateInstalledServices", "BluetoothSetServiceState"}) bluetooth(f);
        for (String f : new String[]{"CancelIoEx", "GetOverlappedResult", "ReadFile", "WriteFile", "ResetEvent"}) KERNEL.getFunction(f);
        HID.getFunction("HidD_SetOutputReport");
        // reading and writing, on a pipe in place of a remote: it works the same way
        Memory name = new Memory(128);
        name.setWideString(0, "\\\\.\\pipe\\herovr-wii");
        Pointer pipe = KERNEL.getFunction("CreateNamedPipeW").invokePointer(new Object[]{name, 0x40000003, 0, 1, 512, 512, 0, null});
        if (bad(pipe)) throw new IOException("no pipe");
        Hid h = new Hid("\\\\.\\pipe\\herovr-wii");
        byte[] b = new byte[64];
        long t = System.nanoTime();
        if (h.read(b, 50) != 0 || System.nanoTime() - t < 30_000_000L) throw new IOException("reading should have waited");
        h.write(new byte[]{0x11, 0x10});
        Memory got = new Memory(64), o = new Memory(32);
        IntByReference n = new IntByReference();
        o.clear();
        kernel("ReadFile", pipe, got, 64, null, o);
        kernel("GetOverlappedResult", pipe, o, n, 1);
        if (n.getValue() != 22 || got.getByte(0) != 0x11 || got.getByte(1) != 0x10) throw new IOException("wrote " + n.getValue());
        got.setByte(0, (byte) 0x37);
        o.clear();
        kernel("WriteFile", pipe, got, 22, null, o);
        if (h.read(b, 500) != 22 || b[0] != 0x37) throw new IOException("didn't read what was written");
        h.read(b, 5); // still waiting for one when it's closed
        h.close();
        kernel("CloseHandle", pipe);
        System.out.println("Windows: all good");
    }

    public static void main(String[] args) throws IOException { check(); }
}
