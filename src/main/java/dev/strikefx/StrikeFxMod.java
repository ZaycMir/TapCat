package dev.strikefx;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class StrikeFxMod implements ModInitializer {
    public static final String MOD_ID = "strikefx";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static int ticks;

    @Override
    public void onInitialize() {
        StrikeConfig.load();
        SpawnItems.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                StrikeCommands.register(dispatcher));

        UseEntityCallback.EVENT.register(Vehicles::onUse);

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Vehicles.tick();
            Shots.tick();
            Destruction.tick();
            AirDefense.tick();
            Tasks.tick();
            if (++ticks % 200 == 0) cleanupOrphans(server);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(AirDefense::load);

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Vehicles.clear();
            Shots.clear();
            Tasks.clear();
            Destruction.clear();
            AirDefense.shutdown();
        });

        LOGGER.info("StrikeFX loaded: creative tab, /strike, /pvo, /vehicle");
    }

    /** display entities left over from a crash / unloaded chunk are removed */
    private static void cleanupOrphans(MinecraftServer server) {
        for (ServerWorld w : server.getWorlds()) {
            List<Entity> junk = new ArrayList<>();
            for (Entity e : w.iterateEntities()) {
                if (e.getCommandTags().contains(Visual.TAG) && !Visual.LIVE.contains(e)) junk.add(e);
            }
            for (Entity e : junk) e.discard();
        }
    }
}
