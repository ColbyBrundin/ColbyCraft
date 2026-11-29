package com.colbycraft.net;

import com.colbycraft.ColbyCraft;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server to client: the entities in {@code entityIds} should glow for this
 * player only, for the next {@code ticks} ticks. Each new pulse extends a glow
 * that is already running.
 */
public record WardenGlowPayload(List<Integer> entityIds, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WardenGlowPayload> TYPE = new CustomPacketPayload.Type<>(ColbyCraft.id("warden_glow"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WardenGlowPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), WardenGlowPayload::entityIds,
		ByteBufCodecs.VAR_INT, WardenGlowPayload::ticks,
		WardenGlowPayload::new
	);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
