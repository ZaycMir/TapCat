package dev.visualfx.fx;

import dev.visualfx.VisualFxConfig;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.function.Supplier;

/** Looping sound that follows a moving source. Volume / pitch can be changed every frame. */
public final class FollowSound extends MovingSoundInstance {
    private final Supplier<Vec3d> pos;
    private float baseVolume;
    private float targetPitch;
    private boolean stopped;

    public FollowSound(SoundEvent event, Supplier<Vec3d> pos, float volume, float pitch) {
        super(event, SoundCategory.AMBIENT, Random.create());
        this.pos = pos;
        this.baseVolume = volume;
        this.targetPitch = pitch;
        this.repeat = true;
        this.repeatDelay = 0;
        Vec3d p = pos.get();
        this.x = p.x;
        this.y = p.y;
        this.z = p.z;
        this.volume = volume * VisualFxConfig.effectVolume();
        this.pitch = pitch;
    }

    public void setLevel(float volume, float pitch) {
        this.baseVolume = volume;
        this.targetPitch = Math.max(0.5f, Math.min(2.0f, pitch));
    }

    public void stop() {
        this.stopped = true;
    }

    @Override
    public void tick() {
        if (stopped) {
            setDone();
            return;
        }
        Vec3d p = pos.get();
        this.x = p.x;
        this.y = p.y;
        this.z = p.z;
        this.volume = baseVolume * VisualFxConfig.effectVolume();
        this.pitch = targetPitch;
    }
}
