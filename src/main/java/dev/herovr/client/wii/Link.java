package dev.herovr.client.wii;

import java.io.IOException;

/** One controller as bytes in and out. A report starts with its number, without the Bluetooth byte in front of it. */
public interface Link {
    /** Waits up to ms for a report. Gives its length, or 0 when none came. */
    int read(byte[] into, int ms) throws IOException;
    void write(byte[] report) throws IOException;
    /** Asks for a feature report and throws the answer away: some only wake up that way. */
    default void feature(int id, int size) throws IOException {}
    /** Sends a feature report. */
    default void wake(byte[] report) throws IOException {}
    /** On a cable or an adapter, not over Bluetooth. */
    default boolean usb() { return false; }
    void close();
    /** Tells two remotes apart. */
    String id();
}
