package dev.herovr.gear;

import net.minecraft.world.entity.HumanoidArm;

/** A physical side of the body. Everything uses this, not main/off hand, so left-handed players just work. */
public enum Side {
    LEFT, RIGHT;

    public Side opposite() { return this == LEFT ? RIGHT : LEFT; }
    public HumanoidArm arm() { return this == LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT; }
    public static Side of(HumanoidArm arm) { return arm == HumanoidArm.LEFT ? LEFT : RIGHT; }
    public static Side of(int i) { return i == 0 ? LEFT : RIGHT; }
}
