package com.colbycraft.world;

import com.colbycraft.ColbyCraft;
import com.colbycraft.progression.Advancements;
import com.colbycraft.util.Scheduler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Sleep streaks. Sleeping through the night on consecutive nights builds a
 * streak. From the 2nd night in a row, each further night adds a 25% chance of
 * a 20-minute thunderstorm right after waking (2nd 25%, 3rd 50%, 4th 75%, 5th
 * certain). A storm, or a night nobody sleeps through, resets the streak to 0.
 * Nobody can sleep during a thunderstorm. Streaks, nightfall, sunrise and storms
 * are announced in chat.
 *
 * <p>Vanilla's daytime refusal ("You can sleep only at night or during
 * thunderstorms") reads "You can sleep only at night", through a lang override.
 */
public final class SleepStreak {
	private SleepStreak() {
	}

	public static final int STORM_TICKS = 20 * 60 * 20;
	public static final double CHANCE_PER_STEP = 0.25;

	private static final Map<ResourceKey<Level>, Integer> STREAKS = new HashMap<>();
	private static final Set<ResourceKey<Level>> SLEPT_THIS_NIGHT = new HashSet<>();
	private static final Set<ResourceKey<Level>> OUR_STORMS = new HashSet<>();
	private static final Map<ResourceKey<Level>, Boolean> WAS_DAY = new HashMap<>();

	public static void register() {
		EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) -> {
			Level level = player.level();
			if (level.isThundering() && level.isRaining()) {
				return new Player.BedSleepingProblem(Component.literal("You can't sleep through a thunderstorm.").withStyle(ChatFormatting.RED));
			}
			return null;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % 20 == 0) {
				checkDayNightEdges(server);
			}
			checkStormEnd(server);
		});
	}

	public static int streak(ServerLevel level) {
		return STREAKS.getOrDefault(level.dimension(), 0);
	}

	public static double stormChanceAfterSleeping(int currentStreak) {
		return Math.min(1.0, currentStreak * CHANCE_PER_STEP);
	}

	private static String percent(double chance) {
		return Math.round(chance * 100.0) + "%";
	}

	private static void broadcast(ServerLevel level, String message) {
		Component text = Component.literal(message).withStyle(ChatFormatting.BLUE);
		for (ServerPlayer player : level.players()) {
			player.sendSystemMessage(text);
		}
	}

	private static void checkDayNightEdges(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			if (!WorldTime.hasDayNightCycle(level)) {
				continue;
			}
			boolean day = !WorldTime.isNight(level);
			Boolean previous = WAS_DAY.put(level.dimension(), day);
			if (previous == null || previous == day) {
				continue;
			}
			if (day) {
				onSunrise(level);
			} else {
				onNightfall(level);
			}
		}
	}

	private static void onNightfall(ServerLevel level) {
		SLEPT_THIS_NIGHT.remove(level.dimension());
		int streak = streak(level);
		String tonight = percent(stormChanceAfterSleeping(streak));
		ColbyCraft.LOGGER.info("Night fell in {} - sleep streak: {} (sleeping tonight: {} thunderstorm chance).", level.dimension().identifier(), streak, tonight);
		broadcast(level, "Night falls. Current sleep streak: " + streak + ". Sleeping tonight: " + tonight + " chance of a thunderstorm.");
	}

	private static void onSunrise(ServerLevel level) {
		if (SLEPT_THIS_NIGHT.remove(level.dimension())) {
			return;
		}
		Integer previous = STREAKS.put(level.dimension(), 0);
		if (previous == null || previous == 0) {
			return;
		}
		ColbyCraft.LOGGER.info("Day broke in {} without the night being slept through - sleep streak reset to 0 (was {}).", level.dimension().identifier(), previous);
		broadcast(level, "The night passed without sleep. Sleep streak reset to 0.");
	}

	private static void checkStormEnd(MinecraftServer server) {
		OUR_STORMS.removeIf(key -> {
			ServerLevel level = server.getLevel(key);
			if (level == null || level.isThundering()) {
				return false;
			}
			ColbyCraft.LOGGER.info("Sleep thunderstorm ended in {} - sleep streak reset to 0.", key.identifier());
			broadcast(level, "The thunderstorm has passed. Sleep streak reset to 0.");
			return true;
		});
	}

	/** Called when enough players are asleep and the night is skipped, before they wake. */
	public static void onNightSkipped(ServerLevel level) {
		if (!WorldTime.hasDayNightCycle(level)) {
			return;
		}
		ResourceKey<Level> key = level.dimension();
		int streak = streak(level) + 1;
		STREAKS.put(key, streak);
		SLEPT_THIS_NIGHT.add(key);
		double chance = stormChanceAfterSleeping(streak - 1);
		boolean storm = chance > 0.0 && level.getRandom().nextDouble() < chance;
		if (chance >= 1.0) {
			for (ServerPlayer player : level.players()) {
				if (player.isSleeping()) {
					Advancements.award(player, "gambling_addiction");
				}
			}
		}
		ColbyCraft.LOGGER.info("Night slept through in {} - sleep streak increased to {} (storm chance was {}, {}).",
			key.identifier(), streak, percent(chance), storm ? "rolled" : "missed");
		String message = "You slept through the night. Sleep streak increased to " + streak + ".";
		if (!storm) {
			message += " Sleeping again tomorrow night: " + percent(stormChanceAfterSleeping(streak)) + " chance of a thunderstorm.";
		}
		broadcast(level, message);
		if (!storm) {
			return;
		}
		STREAKS.put(key, 0);
		// Next tick, after vanilla's own post-sleep weather reset.
		Scheduler.later(1, () -> {
			level.getServer().setWeatherParameters(0, STORM_TICKS, true, true);
			OUR_STORMS.add(key);
			ColbyCraft.LOGGER.info("Sleep-triggered thunderstorm started in {} for {} minutes; sleep streak reset to 0.", key.identifier(), STORM_TICKS / 1200);
			broadcast(level, "Sleeping again has brought on a thunderstorm - it will last " + STORM_TICKS / 1200 + " minutes.");
		});
	}

	/** For tests. */
	public static void setStreak(ServerLevel level, int streak) {
		STREAKS.put(level.dimension(), streak);
	}
}
