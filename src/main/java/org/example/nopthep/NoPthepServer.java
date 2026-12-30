package org.example.nopthep;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class NoPthepServer {
	private static final Permission UPDATE_PERMISSION = new Permission.Level(PermissionLevel.GAMEMASTERS);

	private NoPthepServer() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
			CommandManager.literal("nopthep")
				.requires(source -> source.getPermissions().hasPermission(UPDATE_PERMISSION))
				.then(CommandManager.literal("send")
					.then(CommandManager.argument("url", StringArgumentType.string())
						.then(CommandManager.argument("sha256", StringArgumentType.string())
							.then(CommandManager.argument("version", StringArgumentType.string())
								.executes(context -> {
								UpdatePayload payload = new UpdatePayload(
									StringArgumentType.getString(context, "url"),
									StringArgumentType.getString(context, "sha256"),
									StringArgumentType.getString(context, "version")
								);
								String error = payload.validationError();
								if (error != null) {
									context.getSource().sendError(Text.literal(error));
									return 0;
								}

								int sent = 0;
								for (ServerPlayerEntity player : context.getSource().getServer().getPlayerManager().getPlayerList()) {
									if (ServerPlayNetworking.canSend(player, UpdatePayload.ID)) {
										ServerPlayNetworking.send(player, payload);
										sent++;
									}
								}
								int recipientCount = sent;
								context.getSource().sendFeedback(
									() -> Text.literal("Update payload sent to " + recipientCount + " client(s)."), true);
								return sent;
							})))))));
	}
}
