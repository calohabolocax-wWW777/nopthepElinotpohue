package org.example.nopthep;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NoPthepMod implements ModInitializer {
	public static final String MOD_ID = "nopthep_elinotpohue";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.playS2C().register(UpdatePayload.ID, UpdatePayload.CODEC);
		NoPthepServer.register();
		LOGGER.info("NoPthep Elinotpohue Companion initialized");
	}
}
