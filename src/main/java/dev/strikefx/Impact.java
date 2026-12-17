package dev.strikefx;

import net.minecraft.util.math.Vec3d;

@FunctionalInterface
public interface Impact {
    void hit(Vec3d where);
}
