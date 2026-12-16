package dev.visualfx;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class VfxMenu {
    private static KeyBinding openKey;

    private VfxMenu() {}

    public static boolean matches(int keyCode, int scanCode) {
        return openKey != null && openKey.matchesKey(keyCode, scanCode);
    }

    public static int boundKeyCode() {
        return openKey == null ? GLFW.GLFW_KEY_PAGE_UP : KeyBindingHelper.getBoundKeyOf(openKey).getCode();
    }

    public static void register() {
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.visualfx.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_PAGE_UP, "category.visualfx"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (openKey.wasPressed()) {
                if (mc.currentScreen == null && mc.player != null) {
                    mc.setScreen(new VfxMenuScreen());
                }
            }
        });
    }
}
