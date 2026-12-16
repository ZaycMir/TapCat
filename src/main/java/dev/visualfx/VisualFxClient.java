package dev.visualfx;

import dev.visualfx.fx.KillEffectManager;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VisualFxClient implements ClientModInitializer {
    public static final String MOD_ID = "visualfx";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        VisualFxConfig.load();
        KillEffectManager.register();
        VfxCommands.register();
        VfxMenu.register();
        LOGGER.info("VisualFX loaded");
    }
}
