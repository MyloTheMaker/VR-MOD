package dev.herovr.client;

import dev.herovr.HeroVR;
import dev.herovr.gear.Side;
import org.lwjgl.openvr.InputOriginInfo;
import org.lwjgl.openvr.VRInput;
import org.lwjgl.openvr.VRSystem;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Which finger pressed. Vivecraft's "interact" is the trigger and the grip in one, but SteamVR remembers which part of
 * which controller every press came from, and this asks it. Only touched while Vivecraft runs a real headset.
 */
final class PhysicalButtons {
    private PhysicalButtons() {}

    enum Kind { TRIGGER, GRIP, OTHER }

    record Button(Side side, Kind kind) {}

    private static final Map<Long, Button> KNOWN = new HashMap<>();

    /** origin: SteamVR's handle for the part that was pressed. Null if it can't say. */
    static Button of(long origin) {
        Button b = KNOWN.get(origin);
        if (b != null) return b;
        try (MemoryStack stack = MemoryStack.stackPush(); InputOriginInfo info = InputOriginInfo.calloc()) {
            if (VRInput.VRInput_GetOriginTrackedDeviceInfo(origin, info, InputOriginInfo.SIZEOF) != 0) return null;
            int device = info.trackedDeviceIndex();
            Side side = device == VRSystem.VRSystem_GetTrackedDeviceIndexForControllerRole(1) ? Side.LEFT
                : device == VRSystem.VRSystem_GetTrackedDeviceIndexForControllerRole(2) ? Side.RIGHT : null;
            if (side == null) return null;
            String part = info.rchRenderModelComponentNameString(), name = "";
            Kind kind = kind(part);
            if (kind == Kind.OTHER) { // some controllers don't name their parts, so go by what SteamVR calls it
                ByteBuffer buf = stack.calloc(256);
                if (VRInput.VRInput_GetOriginLocalizedName(origin, buf, 4) == 0) name = org.lwjgl.system.MemoryUtil.memUTF8(org.lwjgl.system.MemoryUtil.memAddress(buf));
                kind = kind(name);
            }
            HeroVR.LOG.info("Controller button: {} hand, part '{}' {} -> {}", side, part, name, kind);
            KNOWN.put(origin, b = new Button(side, kind));
            return b;
        }
    }

    private static Kind kind(String s) {
        s = s.toLowerCase(Locale.ROOT);
        return s.contains("grip") || s.contains("squeeze") || s.contains("grab") ? Kind.GRIP : s.contains("trigger") ? Kind.TRIGGER : Kind.OTHER;
    }
}
