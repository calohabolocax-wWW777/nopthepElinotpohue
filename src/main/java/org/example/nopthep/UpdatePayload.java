package org.example.nopthep;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record UpdatePayload(String url, String sha256, String version) implements CustomPayload {
	public static final Id<UpdatePayload> ID = new Id<>(Identifier.of(NoPthepMod.MOD_ID, "update"));
	public static final PacketCodec<ByteBuf, UpdatePayload> CODEC = PacketCodec.tuple(
		PacketCodecs.string(2048), UpdatePayload::url,
		PacketCodecs.string(64), UpdatePayload::sha256,
		PacketCodecs.string(64), UpdatePayload::version,
		UpdatePayload::new
	);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
