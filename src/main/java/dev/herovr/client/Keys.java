package dev.herovr.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.herovr.gear.Side;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Keys. In VR they all show up in SteamVR's controller bindings too (Vivecraft does that), though you don't need them there. */
public final class Keys {
    private Keys() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.herovr." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.herovr");
    }

    public static final KeyMapping WHEEL = key("wheel", GLFW.GLFW_KEY_R);
    public static final KeyMapping GEAR = key("gear", GLFW.GLFW_KEY_G);
    public static final KeyMapping LEFT = key("power_left", GLFW.GLFW_KEY_V);
    public static final KeyMapping RIGHT = key("power_right", GLFW.GLFW_KEY_B);
    /** Held with a hand's mouse button or key: its second power. */
    public static final KeyMapping SECOND = key("second_power", GLFW.GLFW_KEY_LEFT_ALT);
    public static final KeyMapping POWERS = key("toggle_powers", GLFW.GLFW_KEY_N);

    public static final KeyMapping TOME = key("tome", GLFW.GLFW_KEY_J);

    public static final KeyMapping SUIT = key("suit", GLFW.GLFW_KEY_U);

    public static final KeyMapping SETTINGS = key("settings", GLFW.GLFW_KEY_O);

    /** Let the full hero meter out. */
    public static final KeyMapping SURGE = key("surge", GLFW.GLFW_KEY_H);

    /** Mjölnir, for whoever is worthy. In VR you hold your hand out. */
    public static final KeyMapping HAMMER = key("hammer", GLFW.GLFW_KEY_Y);

    public static KeyMapping power(Side side) { return side == Side.LEFT ? LEFT : RIGHT; }

    static void register(RegisterKeyMappingsEvent e) {
        for (KeyMapping k : new KeyMapping[]{WHEEL, GEAR, LEFT, RIGHT, SECOND, POWERS, TOME, SUIT, SETTINGS, SURGE, HAMMER}) e.register(k);
    }
}
