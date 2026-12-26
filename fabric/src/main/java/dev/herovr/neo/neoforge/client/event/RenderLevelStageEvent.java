package dev.herovr.neo.neoforge.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.herovr.neo.bus.api.Event;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;

public class RenderLevelStageEvent extends Event {
    public enum Stage { AFTER_ENTITIES, AFTER_PARTICLES }
    private final Stage stage;
    private final PoseStack pose;
    private final Camera camera;
    private final DeltaTracker time;
    public RenderLevelStageEvent(Stage stage, PoseStack pose, Camera camera, DeltaTracker time) { this.stage = stage; this.pose = pose; this.camera = camera; this.time = time; }
    public Stage getStage() { return stage; }
    public PoseStack getPoseStack() { return pose; }
    public Camera getCamera() { return camera; }
    public DeltaTracker getPartialTick() { return time; }
}
