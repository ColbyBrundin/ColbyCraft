package com.colbycraft.world;

import com.colbycraft.util.Scheduler;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * /lightdebug [radius] [block|total]: marks every spot within the radius
 * (default 12, at most 32, 4 blocks up and down) where a mob could stand and
 * the light is 0 with a small red X, seen only by whoever turned it on. "block"
 * uses block light, which is what hostile spawning checks; "total" includes sky
 * light. Running it bare toggles it. Anyone can use it, since it changes nothing.
 */
public final class LightDebug {
	private LightDebug() {
	}

	static final int DEFAULT_RADIUS = 12;
	static final int MAX_RADIUS = 32;
	static final int VERTICAL_RANGE = 4;
	static final int REFRESH_TICKS = 10;
	static final int MAX_MARKERS = 400;

	private record Settings(int radius, boolean totalLight) {
	}

	private static final Map<UUID, Settings> ENABLED = new HashMap<>();
	private static final DustParticleOptions RED_DUST = new DustParticleOptions(0xFF0000, 0.7F);

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
			Commands.literal("lightdebug")
				.executes(LightDebug::toggle)
				.then(Commands.literal("block").executes(c -> enable(c, DEFAULT_RADIUS, false)))
				.then(Commands.literal("total").executes(c -> enable(c, DEFAULT_RADIUS, true)))
				.then(Commands.argument("radius", IntegerArgumentType.integer(1, MAX_RADIUS))
					.executes(c -> enable(c, IntegerArgumentType.getInteger(c, "radius"), false))
					.then(Commands.literal("block").executes(c -> enable(c, IntegerArgumentType.getInteger(c, "radius"), false)))
					.then(Commands.literal("total").executes(c -> enable(c, IntegerArgumentType.getInteger(c, "radius"), true))))));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % REFRESH_TICKS == 0 && !ENABLED.isEmpty()) {
				render(server);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ENABLED.remove(handler.player.getUUID()));
	}

	private static int toggle(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Only a player can toggle the light overlay."));
			return 0;
		}
		if (ENABLED.remove(player.getUUID()) != null) {
			player.sendSystemMessage(Component.literal("Light overlay off.").withStyle(ChatFormatting.YELLOW));
			return 1;
		}
		return enable(context, DEFAULT_RADIUS, false);
	}

	private static int enable(CommandContext<CommandSourceStack> context, int radius, boolean total) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			context.getSource().sendFailure(Component.literal("Only a player can toggle the light overlay."));
			return 0;
		}
		ENABLED.put(player.getUUID(), new Settings(radius, total));
		player.sendSystemMessage(Component.literal("Light overlay on - marking spots with " + (total ? "total light" : "block light")
			+ " 0 within " + radius + " blocks.").withStyle(ChatFormatting.YELLOW));
		return 1;
	}

	private static void render(MinecraftServer server) {
		ENABLED.forEach((id, settings) -> {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				markDarkSpots(player, settings);
			}
		});
	}

	private static void markDarkSpots(ServerPlayer player, Settings settings) {
		ServerLevel level = (ServerLevel) player.level();
		BlockPos origin = player.blockPosition();
		int drawn = 0;
		for (int dx = -settings.radius(); dx <= settings.radius(); dx++) {
			for (int dz = -settings.radius(); dz <= settings.radius(); dz++) {
				for (int dy = -VERTICAL_RANGE; dy <= VERTICAL_RANGE; dy++) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (!level.isLoaded(pos) || !isStandable(level, pos)) {
						continue;
					}
					int light = settings.totalLight() ? level.getMaxLocalRawBrightness(pos) : level.getBrightness(LightLayer.BLOCK, pos);
					if (light != 0) {
						continue;
					}
					drawX(level, player, pos);
					if (++drawn >= MAX_MARKERS) {
						return;
					}
				}
			}
		}
	}

	private static boolean isStandable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.getCollisionShape(level, pos).isEmpty() || !state.getFluidState().isEmpty()) {
			return false;
		}
		return level.getBlockState(pos.below()).isSolid();
	}

	private static void drawX(ServerLevel level, ServerPlayer player, BlockPos pos) {
		double y = pos.getY() + 0.03;
		double[][] offsets = {{0.2, 0.2}, {0.8, 0.8}, {0.2, 0.8}, {0.8, 0.2}, {0.5, 0.5}};
		for (double[] o : offsets) {
			level.sendParticles(player, RED_DUST, false, false, pos.getX() + o[0], y, pos.getZ() + o[1], 1, 0, 0, 0, 0);
		}
	}
}
