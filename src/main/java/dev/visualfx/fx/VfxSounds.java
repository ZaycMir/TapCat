package dev.visualfx.fx;

import dev.visualfx.VisualFxConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

public final class VfxSounds {
    public static final SoundEvent DRONE_LOOP = mod("drone_loop");
    public static final SoundEvent DIVE_WHISTLE = mod("dive_whistle");
    public static final SoundEvent IMPACT = mod("impact");
    public static final SoundEvent SIREN = mod("siren");
    public static final SoundEvent ENGINE = mod("engine");
    public static final SoundEvent JET_LOOP = mod("jet_loop");
    public static final SoundEvent ROCKET_LOOP = mod("rocket_loop");
    public static final SoundEvent RUMBLE = mod("rumble");
    public static final SoundEvent THUMP = mod("thump");

    public static final SoundEvent EXPLODE = vanilla("entity.generic.explode");
    public static final SoundEvent THUNDER = vanilla("entity.lightning_bolt.thunder");
    public static final SoundEvent DOOR_OPEN = vanilla("block.iron_door.open");
    public static final SoundEvent DOOR_CLOSE = vanilla("block.iron_door.close");
    public static final SoundEvent SLAM = vanilla("block.iron_trapdoor.close");
    public static final SoundEvent FIREWORK_LAUNCH = vanilla("entity.firework_rocket.launch");
    public static final SoundEvent FIREWORK_BLAST = vanilla("entity.firework_rocket.large_blast_far");

    private VfxSounds() {}

    private static SoundEvent mod(String name) {
        return SoundEvent.of(Identifier.of("visualfx", name));
    }

    private static SoundEvent vanilla(String name) {
        return SoundEvent.of(Identifier.ofVanilla(name));
    }

    /** one-shot sound at a world position; volume is multiplied by the user setting */
    public static void play(SoundEvent event, double x, double y, double z, float volume, float pitch) {
        float v = volume * VisualFxConfig.effectVolume();
        MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(
                event, SoundCategory.AMBIENT, v, pitch, Random.create(), x, y, z));
    }

    public static void play(SoundEvent event, Vec3d p, float volume, float pitch) {
        play(event, p.x, p.y, p.z, volume, pitch);
    }

    /** non-attenuated sound that always sounds "in the room" (distant rumble etc.) */
    public static void playAtListener(SoundEvent event, float volume, float pitch) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.gameRenderer == null || mc.gameRenderer.getCamera() == null) return;
        Vec3d c = mc.gameRenderer.getCamera().getPos();
        play(event, c.x, c.y, c.z, volume, pitch);
    }
}
