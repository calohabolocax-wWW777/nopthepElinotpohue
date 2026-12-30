package org.example.nopthep;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.net.URI;

public record UpdatePayload(String url, String sha256, String version) implements CustomPayload {
	public static final Id<UpdatePayload> ID = new Id<>(Identifier.of(NoPthepMod.MOD_ID, "update"));
	public static final PacketCodec<ByteBuf, UpdatePayload> CODEC = PacketCodec.tuple(
		PacketCodecs.string(2048), UpdatePayload::url,
		PacketCodecs.string(64), UpdatePayload::sha256,
		PacketCodecs.string(64), UpdatePayload::version,
		UpdatePayload::new
	);

	public String validationError() {
		if (url == null || sha256 == null || version == null) {
			return "Некорректный update payload.";
		}

		try {
			URI uri = URI.create(url);
			if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
				return "Разрешены только HTTPS URL без встроенных Credentials.";
			}
		} catch (IllegalArgumentException e) {
			return "Некорректный URL обновления.";
		}

		if (!sha256.matches("[0-9a-fA-F]{64}")) {
			return "Ожидается SHA-256 из 64 hex-символов.";
		}

		if (!version.matches("[A-Za-z0-9._-]{1,64}")) {
			return "Некорректное имя версии.";
		}

		return null;
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
