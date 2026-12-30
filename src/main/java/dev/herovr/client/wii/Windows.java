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
 * Controllers on Windows, with nothing but Windows' own libraries: finding them among the HID devices, talking to them, and
 * pairing Wii Remotes. Windows' settings ask for a PIN there; a remote's PIN is six raw bytes nobody could type, so this hands them over.
 */
final class Windows {
    private Windows() {}

    private static final Pointer NONE = new Pointer(-1);
    private static final NativeLibrary KERNEL = NativeLibrary.getInstance("kernel32"), SETUP = NativeLibrary.getInstance("setupapi"), HID = NativeLibrary.getInstance("hid");

    private static int kernel(String f, Object... args) { return KERNEL.getFunction(f).invokeInt(args); }
    private static boolean bad(Pointer p) { return p == null || p.equals(NONE); }

    private static final java.util.regex.Pattern ID = java.util.regex.Pattern.compile("vid([_&])(?:[0-9a-f]{4}(?=[0-9a-f]{4}))?([0-9a-f]{4}).*?pid[_&]([0-9a-f]{4})");

    /** A cable's path says "vid_057e&pid_0306", Bluetooth's "vid&0002057e_pid&0306". Null if it has neither. */
    static Kinds.Found parse(String path) {
        var m = ID.matcher(path.toLowerCase(Locale.ROOT));
        return m.find() ? new Kinds.Found(path, Integer.parseInt(m.group(2), 16), Integer.parseInt(m.group(3), 16), m.group(1).equals("_")) : null;
    }

    /** All controllers we know how to read that Windows shows, switched on or not. */
    static List<Kinds.Found> list() {
        List<Kinds.Found> out = new ArrayList<>();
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
                Kinds.Found f = parse(d.getWideString(4));
                if (f != null && Kinds.ours(f.vendor(), f.product(), true)) out.add(f);
            }
        } finally { SETUP.getFunction("SetupDiDestroyDeviceInfoList").invokeInt(new Object[]{set}); }
        return out;
    }

    static final class Hid implements Link {
        private static final int PENDING = 997;
        private int inSize = 22, outSize = 22;
        private final boolean usb;
        private final String path;
        private final Pointer file;
        private final Memory in = new Memory(1024), out = new Memory(1024), reading = new Memory(32), writing = new Memory(32);
        private final Pointer came, went;
        private boolean waiting, closed;

        Hid(String path, boolean usb) throws IOException {
            this.path = path;
            this.usb = usb;
            Memory name = new Memory((path.length() + 1) * 2L);
            name.setWideString(0, path);
            file = KERNEL.getFunction("CreateFileW").invokePointer(new Object[]{name, 0xC0000000, 3, null, 3, 0x40000000, null}); // read and write, shared, overlapped
            if (bad(file)) throw new IOException("Windows error " + Native.getLastError());
            sizes();
            came = KERNEL.getFunction("CreateEventW").invokePointer(new Object[]{null, 1, 0, null});
            went = KERNEL.getFunction("CreateEventW").invokePointer(new Object[]{null, 1, 0, null});
        }

        /** Windows wants every report at its full length. */
        private void sizes() {
            PointerByReference d = new PointerByReference();
            if ((HID.getFunction("HidD_GetPreparsedData").invokeInt(new Object[]{file, d}) & 255) == 0) return;
            Memory caps = new Memory(256);
            caps.clear();
            if (HID.getFunction("HidP_GetCaps").invokeInt(new Object[]{d.getValue(), caps}) == 0x00110000) {
                inSize = Math.clamp(caps.getShort(4) & 0xFFFF, 1, 1024);
                outSize = Math.clamp(caps.getShort(6) & 0xFFFF, 1, 1024);
            }
            HID.getFunction("HidD_FreePreparsedData").invokeInt(new Object[]{d.getValue()});
        }

        @Override public String id() { return path; }
        @Override public boolean usb() { return usb; }

        @Override
        public void feature(int id, int size) {
            Memory m = new Memory(1024);
            m.clear();
            m.setByte(0, (byte) id);
            HID.getFunction("HidD_GetFeature").invokeInt(new Object[]{file, m, size});
        }

        @Override
        public void wake(byte[] report) throws IOException {
            Memory m = new Memory(report.length);
            m.write(0, report, 0, report.length);
            if ((HID.getFunction("HidD_SetFeature").invokeInt(new Object[]{file, m, report.length}) & 255) == 0) throw new IOException("Windows error " + Native.getLastError());
        }

        private static void fresh(Memory o, Pointer event) { o.clear(); o.setPointer(24, event); kernel("ResetEvent", event); }

        @Override
        public int read(byte[] into, int ms) throws IOException {
            if (!waiting) {
                fresh(reading, came);
                if (kernel("ReadFile", file, in, inSize, null, reading) == 0) { int e = Native.getLastError(); if (e != PENDING) throw new IOException("Windows error " + e); }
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
            out.write(0, report, 0, Math.min(report.length, outSize));
            fresh(writing, went);
            int e = 0;
            if (kernel("WriteFile", file, out, outSize, null, writing) == 0 && (e = Native.getLastError()) == PENDING) {
                IntByReference n = new IntByReference();
                if (kernel("WaitForSingleObject", went, 1000) != 0) kernel("CancelIoEx", file, writing);
                e = kernel("GetOverlappedResult", file, writing, n, 1) != 0 ? 0 : Native.getLastError();
            }
            // some drivers only take them the other way
            if (e != 0 && (HID.getFunction("HidD_SetOutputReport").invokeInt(new Object[]{file, out, outSize}) & 255) == 0) throw new IOException("Windows error " + e);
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

    /** A remote that's just been switched on often has no name yet, only its kind. */
    private static boolean remote(Pointer device) {
        String name = device.getWideString(64);
        int kind = device.getInt(16);
        return name.startsWith("Nintendo RVL-") || name.isEmpty() && (kind == 0x002504 || kind == 0x000508);
    }

    /** How often each was tried in this search. */
    static final java.util.Map<Long, Integer> TRIED = new java.util.HashMap<>();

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
            do { if (remote(device)) one(radio, about, device, say, done); } while (bluetooth("BluetoothFindNextDevice").invokeInt(new Object[]{find, device}) != 0);
            bluetooth("BluetoothFindDeviceClose").invokeInt(new Object[]{find});
        });
        if (radios == 0) say.accept("no_bluetooth");
        return done[0];
    }

    private static void one(Pointer radio, Memory about, Memory device, Consumer<String> say, int[] done) {
        long who = device.getLong(8);
        boolean connected = device.getInt(20) != 0, paired = device.getInt(28) != 0;
        if (connected && paired && ready(radio, device)) return; // it's there and works
        if (!connected && paired) { // Windows knows it from before. It may just be off; if nothing else turns up, the old pairing is in the way
            if (TRIED.merge(who, 1, Integer::sum) >= 3) { bluetooth("BluetoothRemoveDevice").invokeInt(new Object[]{device.share(8)}); say.accept("cleared"); }
            return;
        }
        say.accept("found");
        int e = 0;
        if (!paired) {
            // the PIN after the red button: this computer's own Bluetooth address, backwards. That's how it lies in memory.
            Memory pin = new Memory(14);
            pin.clear();
            for (int i = 0; i < 6; i++) pin.setShort(i * 2L, (short) (about.getByte(8 + i) & 255));
            e = bluetooth("BluetoothAuthenticateDevice").invokeInt(new Object[]{null, radio, device, pin, 6});
            // asking for its services makes the remote keep the pairing
            if (e == 0) bluetooth("BluetoothEnumerateInstalledServices").invokeInt(new Object[]{radio, device, new IntByReference(0), null});
        }
        bluetooth("BluetoothGetDeviceInfo").invokeInt(new Object[]{radio, device}); // the next call wants to know what Windows thinks of it now
        // "error 87" can mean that it's in use as a controller already, or that this has to be switched off first
        int s = 0;
        for (int go = 0; go < 3; go++) {
            s = bluetooth("BluetoothSetServiceState").invokeInt(new Object[]{radio, device, hidService(), 1});
            if (s == 0 || device.getInt(28) != 0 && ready(radio, device)) { s = 0; break; }
            try { Thread.sleep(250); } catch (InterruptedException x) { return; }
            if (go > 0) bluetooth("BluetoothSetServiceState").invokeInt(new Object[]{radio, device, hidService(), 0});
            bluetooth("BluetoothGetDeviceInfo").invokeInt(new Object[]{radio, device});
        }
        dev.herovr.HeroVR.LOG.info("Wii Remote: pairing said {}, connecting said {}, connected {} remembered {} paired {}", e, s, device.getInt(20), device.getInt(24), device.getInt(28));
        if (s == 0) { done[0]++; return; }
        // what's left of a try that went wrong stands in the way of the next one
        if (TRIED.merge(who, 1, Integer::sum) % 2 == 0) bluetooth("BluetoothRemoveDevice").invokeInt(new Object[]{device.share(8)});
        say.accept("retry");
    }

    /** Does Windows use it as a controller already? */
    private static boolean ready(Pointer radio, Pointer device) {
        IntByReference n = new IntByReference(32);
        Memory all = new Memory(32 * 16);
        all.clear();
        if (bluetooth("BluetoothEnumerateInstalledServices").invokeInt(new Object[]{radio, device, n, all}) != 0) return false;
        byte[] want = hidService().getByteArray(0, 16);
        for (int i = 0; i < Math.min(32, n.getValue()); i++) if (java.util.Arrays.equals(want, all.getByteArray(i * 16L, 16))) return true;
        return false;
    }

    /** For tools/ci on a real Windows: every function is there and takes what we give it. */
    static void check() throws IOException {
        System.out.println("Controllers: " + list() + ", radios: " + radios() + ", pairing: " + pair(System.out::println));
        for (String f : new String[]{"BluetoothGetRadioInfo", "BluetoothFindFirstDevice", "BluetoothFindNextDevice", "BluetoothFindDeviceClose", "BluetoothRemoveDevice", "BluetoothAuthenticateDevice", "BluetoothEnumerateInstalledServices", "BluetoothSetServiceState", "BluetoothGetDeviceInfo"}) bluetooth(f);
        for (String f : new String[]{"CancelIoEx", "GetOverlappedResult", "ReadFile", "WriteFile", "ResetEvent"}) KERNEL.getFunction(f);
        for (String f : new String[]{"HidD_SetOutputReport", "HidD_GetFeature", "HidD_SetFeature", "HidD_GetPreparsedData", "HidD_FreePreparsedData", "HidP_GetCaps"}) HID.getFunction(f);
        Kinds.Found f1 = parse("\\\\?\\hid#{00001124-0000-1000-8000-00805f9b34fb}_vid&0002057e_pid&0330#8&1"), f2 = parse("\\\\?\\hid#vid_054c&pid_0ce6&mi_03#8&1");
        if (f1 == null || f1.vendor() != 0x057E || f1.product() != 0x0330 || f1.usb() || f2 == null || f2.vendor() != 0x054C || f2.product() != 0x0CE6 || !f2.usb()) throw new IOException("paths: " + f1 + " " + f2);
        // reading and writing, on a pipe in place of a remote: it works the same way
        Memory name = new Memory(128);
        name.setWideString(0, "\\\\.\\pipe\\herovr-wii");
        Pointer pipe = KERNEL.getFunction("CreateNamedPipeW").invokePointer(new Object[]{name, 0x40000003, 0, 1, 512, 512, 0, null});
        if (bad(pipe)) throw new IOException("no pipe");
        Hid h = new Hid("\\\\.\\pipe\\herovr-wii", false);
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
