package dev.herovr.client.rgb;

import java.io.IOException;

/** Something that can light keyboards. */
interface Device {
    String name();
    void show(Picture p) throws IOException;
    /** Gives the keyboard back as it was. */
    void close();
}
