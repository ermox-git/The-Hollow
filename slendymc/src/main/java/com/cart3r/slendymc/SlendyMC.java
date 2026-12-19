package com.cart3r.slendymc;

import com.cart3r.slendymc.command.SlendyCommand;
import com.cart3r.slendymc.event.GloomEvent;
import com.cart3r.slendymc.net.FogPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SlendyMC implements ModInitializer {
    public static final String MOD_ID = "slendymc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModEntities.register();
        ModItems.register();
        PayloadTypeRegistry.playS2C().register(FogPayload.ID, FogPayload.CODEC);
        SlendyCommand.register();
        GloomEvent.register();
        LOGGER.info("SlendyMC loaded.");
    }
}
