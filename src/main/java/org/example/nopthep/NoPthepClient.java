package org.example.nopthep;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public class NoPthepClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		NoPthepMod.LOGGER.info("NoPthep Elinotpohue Companion client initialized");
		PayloadTypeRegistry.playS2C().register(UpdatePayload.ID, UpdatePayload.CODEC);
		ClientPlayNetworking.registerGlobalReceiver(UpdatePayload.ID,
			(payload, context) -> UpdateManager.request(context.client(), payload));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
			ClientCommandManager.literal("nopthep")
				.then(ClientCommandManager.literal("update")
					.then(ClientCommandManager.argument("url", StringArgumentType.string())
						.then(ClientCommandManager.argument("sha256", StringArgumentType.string())
							.then(ClientCommandManager.argument("version", StringArgumentType.string())
								.executes(context -> {
								UpdatePayload payload = new UpdatePayload(
									StringArgumentType.getString(context, "url"),
									StringArgumentType.getString(context, "sha256"),
									StringArgumentType.getString(context, "version")
								);
								UpdateManager.request(context.getSource().getClient(), payload);
								return 1;
							})))))));
	}
}
