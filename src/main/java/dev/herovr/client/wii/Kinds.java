package dev.herovr.client.wii;

/** Which controllers are read directly, and by what. Everything else that is a gamepad comes from the system (PadInput). */
final class Kinds {
    private Kinds() {}

    /** Something plugged in or paired. */
    record Found(String path, int vendor, int product, boolean usb) {}

    /** Null if it isn't one of ours. Linux wakes a PlayStation 3 controller by itself. */
    static Held of(Found f, Link link) {
        if (f.vendor == 0x057E) return switch (f.product) {
            case 0x0306, 0x0330 -> new Remote(link); // 0330: Wii Remote Plus, and the Wii U Pro Controller
            case 0x2006, 0x2007, 0x2009, 0x2017, 0x2019 -> new SwitchPad(link, f.product);
            case 0x0337 -> new OtherPads.Cube(link);
            default -> null;
        };
        if (f.vendor == 0x054C) return switch (f.product) {
            case 0x05C4, 0x09CC, 0x0BA0 -> new SonyPad(link, false);
            case 0x0CE6, 0x0DF2 -> new SonyPad(link, true);
            case 0x0268 -> new OtherPads.Three(link);
            default -> null;
        };
        return null;
    }

    static boolean ours(int vendor, int product, boolean windows) {
        return vendor == 0x057E ? product == 0x0306 || product == 0x0330 || product == 0x2006 || product == 0x2007 || product == 0x2009 || product == 0x2017 || product == 0x2019 || product == 0x0337
            : vendor == 0x054C && (product == 0x05C4 || product == 0x09CC || product == 0x0BA0 || product == 0x0CE6 || product == 0x0DF2 || product == 0x0268 && windows);
    }
}
