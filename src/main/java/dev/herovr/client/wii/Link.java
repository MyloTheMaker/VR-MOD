package dev.herovr.client.wii;

import java.io.IOException;

/** One Wii Remote as bytes in and out. A report starts with its number, without the Bluetooth byte in front of it. */
public interface Link {
    /** Waits up to ms for a report. Gives its length, or 0 when none came. */
    int read(byte[] into, int ms) throws IOException;
    void write(byte[] report) throws IOException;
    void close();
    /** Tells two remotes apart. */
    String id();
}
