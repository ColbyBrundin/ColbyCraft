package com.colbycraft.world;

import com.colbycraft.util.Scheduler;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Holding a torch in either hand makes the player give off the light it gives
 * placed: 14 for a torch or copper torch, 10 for a soul torch. Redstone torches
 * don't count. If both hands hold one, the brighter wins. The light sits at
 * the player's head, or at their feet when the head is blocked, and follows
 * every tick. It's a light block shown to players within 48 blocks and never
 * placed in the world, so it doesn't stop mob spawns and leaves nothing behind.
 * Only air is lit, and not in Spectator or while dead.
 */
public final class HeldTorchLight {
	private HeldTorchLight() {
	}

	public static final Map<Item, Integer> HELD_LIGHT = Map.of(Items.TORCH, 14, Items.COPPER_TORCH, 14, Items.SOUL_TORCH, 10);
	static final double VIEW_RANGE = 48.0;
	static final int RESEND_INTERVAL_TICKS = 20;

	private static final class Viewer {
		ResourceKey<Level> dimension;
		Map<BlockPos, Integer> shown = new HashMap<>();
	}

	private static final Map<UUID, Viewer> VIEWERS = new HashMap<>();

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HeldTorchLight::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> VIEWERS.remove(handler.player.getUUID()));
	}

	public static int heldLightLevel(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()) {
			return 0;
		}
		return Math.max(HELD_LIGHT.getOrDefault(player.getMainHandItem().getItem(), 0), HELD_LIGHT.getOrDefault(player.getOffhandItem().getItem(), 0));
	}

	public static BlockPos lightPos(ServerPlayer player) {
		BlockPos eye = BlockPos.containing(player.getEyePosition());
		if (player.level().getBlockState(eye).isAir()) {
			return eye;
		}
		BlockPos feet = player.blockPosition();
		return player.level().getBlockState(feet).isAir() ? feet : null;
	}

	private static void tick(MinecraftServer server) {
		boolean resend = Scheduler.now() % RESEND_INTERVAL_TICKS == 0;
		Map<ResourceKey<Level>, Map<BlockPos, Integer>> lights = new HashMap<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			int level = heldLightLevel(player);
			if (level <= 0) {
				continue;
			}
			BlockPos pos = lightPos(player);
			if (pos != null) {
				lights.computeIfAbsent(player.level().dimension(), k -> new HashMap<>()).merge(pos, level, Math::max);
			}
		}
		for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
			update(viewer, lights.getOrDefault(viewer.level().dimension(), Map.of()), resend);
		}
	}

	private static void update(ServerPlayer viewer, Map<BlockPos, Integer> lights, boolean resend) {
		ServerLevel level = (ServerLevel) viewer.level();
		Viewer state = VIEWERS.computeIfAbsent(viewer.getUUID(), id -> new Viewer());
		if (state.dimension != level.dimension()) {
			state.dimension = level.dimension();
			state.shown.clear();
		}
		Map<BlockPos, Integer> wanted = new HashMap<>();
		lights.forEach((pos, value) -> {
			if (net.minecraft.world.phys.Vec3.atCenterOf(pos).distanceToSqr(viewer.position()) <= VIEW_RANGE * VIEW_RANGE) {
				wanted.put(pos, value);
			}
		});
		if (wanted.isEmpty() && state.shown.isEmpty()) {
			return;
		}
		for (BlockPos pos : state.shown.keySet()) {
			if (!wanted.containsKey(pos) && level.isLoaded(pos)) {
				viewer.connection.send(new ClientboundBlockUpdatePacket(pos, level.getBlockState(pos)));
			}
		}
		wanted.forEach((pos, value) -> {
			Integer before = state.shown.get(pos);
			if (resend || before == null || !before.equals(value)) {
				BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, value);
				viewer.connection.send(new ClientboundBlockUpdatePacket(pos, light));
			}
		});
		state.shown = wanted;
	}
}
