package dev.strikefx;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.PlayerInput;

/**
 * Keyboard state of the pilot, read from the vanilla input packets.
 * Kept in its own tiny class: if the name of the getter differs, only this file has to change.
 */
public final class Controls {
    public final boolean forward, back, left, right, jump, sneak, sprint;

    private Controls(boolean f, boolean b, boolean l, boolean r, boolean j, boolean sn, boolean sp) {
        forward = f;
        back = b;
        left = l;
        right = r;
        jump = j;
        sneak = sn;
        sprint = sp;
    }

    public static Controls of(ServerPlayerEntity p) {
        PlayerInput in = p.getPlayerInput();
        return new Controls(in.forward(), in.backward(), in.left(), in.right(), in.jump(), in.sneak(), in.sprint());
    }
}
