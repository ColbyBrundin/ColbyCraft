package com.colbycraft.client;

import com.colbycraft.net.WardenGlowPayload;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.Entity;

/** Remembers which entities the Warden Helmet has lit up for this player, and until when. */
public final class WardenGlowClient {
	private WardenGlowClient() {
	}

	private static final Int2LongMap GLOW_UNTIL = new Int2LongOpenHashMap();
	private static long clientTicks;

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(WardenGlowPayload.TYPE, (payload, context) -> {
			long until = clientTicks + payload.ticks();
			for (int id : payload.entityIds()) {
				GLOW_UNTIL.put(id, Math.max(GLOW_UNTIL.getOrDefault(id, 0L), until));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			clientTicks++;
			if (clientTicks % 20 == 0) {
				GLOW_UNTIL.values().removeIf(until -> until <= clientTicks);
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GLOW_UNTIL.clear());
	}

	public static boolean isGlowing(Entity entity) {
		long until = GLOW_UNTIL.getOrDefault(entity.getId(), 0L);
		return until > clientTicks && entity.isAlive();
	}
}
