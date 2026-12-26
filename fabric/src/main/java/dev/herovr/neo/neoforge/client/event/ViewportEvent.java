package dev.herovr.neo.neoforge.client.event;

import dev.herovr.neo.bus.api.Event;
import net.minecraft.client.Camera;

public class ViewportEvent extends Event {
    private final Camera camera;
    private final double partial;
    private ViewportEvent(Camera c, double partial) { camera = c; this.partial = partial; }
    public Camera getCamera() { return camera; }
    public double getPartialTick() { return partial; }
    public static final class ComputeCameraAngles extends ViewportEvent {
        private float yaw, pitch, roll;
        public ComputeCameraAngles(Camera c, double partial, float yaw, float pitch, float roll) { super(c, partial); this.yaw = yaw; this.pitch = pitch; this.roll = roll; }
        public float getYaw() { return yaw; }
        public float getPitch() { return pitch; }
        public float getRoll() { return roll; }
        public void setYaw(float v) { yaw = v; }
        public void setPitch(float v) { pitch = v; }
        public void setRoll(float v) { roll = v; }
    }
}
