package dev.herovr.vr;

import net.minecraft.world.phys.Vec3;

/** Where a hand is and which way it points. */
public record Aim(Vec3 pos, Vec3 dir) {}
