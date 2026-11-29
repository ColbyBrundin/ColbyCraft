package com.colbycraft.progression;

import com.colbycraft.ColbyCraft;
import com.colbycraft.util.Scheduler;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EnderDragonFight;

/**
 * Each player can gain at most 1000 XP points per 10-minute window. The windows
 * are fixed by the clock and shared by everyone (:00, :10, :20 ...). Only XP
 * picked up from orbs counts: what Mending uses and what reaches the player
 * alike, so a capped player's Mending stops too. The count is kept in memory,
 * so relogging doesn't reset it but a restart does.
 *
 * <p>Hitting the cap is announced in chat once per window (and logged), then on
 * the action bar for every swallowed orb, at most once a second. Players who hit
 * the cap are told when it resets. The cap is lifted for everyone in an End
 * whose first dragon is killed, from the killing blow until 60 seconds after its
 * body disappears.
 */
public final class XpCap {
	private XpCap() {
	}

	public static final int CAP = 1000;
	public static final int WINDOW_MINUTES = 10;
	static final long WINDOW_MILLIS = WINDOW_MINUTES * 60 * 1000L;
	static final long NOTICE_INTERVAL_MILLIS = 1000L;
	static final int DRAGON_GRACE_TICKS = 60 * 20;
	static final int DRAGON_LIFT_MAX_TICKS = 5 * 60 * 20;

	private static final class WindowState {
		long windowIndex;
		int gained;
		boolean warned;
		long lastNoticeMillis;
	}

	private static final class DragonLift {
		final UUID dragonId;
		long endsAt;
		boolean bodyGone;

		DragonLift(UUID dragonId, long endsAt) {
			this.dragonId = dragonId;
			this.endsAt = endsAt;
		}
	}

	private static final Map<UUID, WindowState> STATES = new HashMap<>();
	private static final Map<ResourceKey<Level>, DragonLift> LIFTS = new HashMap<>();
	private static long lastWindow = currentWindow();
	/** For tests: a fixed clock in place of the real one. */
	public static Long testClockMillis;

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % 20 == 0) {
				checkReset(server);
				checkDragonLifts(server);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			WindowState s = state(player);
			if (s.gained >= CAP && !isLifted(player)) {
				player.sendSystemMessage(capMessage(s));
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof EnderDragon dragon && dragon.level() instanceof ServerLevel level) {
				EnderDragonFight fight = level.getDragonFight();
				if (fight != null && !fight.hasPreviouslyKilledDragon()) {
					LIFTS.put(level.dimension(), new DragonLift(dragon.getUUID(), Scheduler.now() + DRAGON_LIFT_MAX_TICKS));
					announce(level, Component.literal("The XP cap is lifted here while you collect the dragon's XP.").withStyle(ChatFormatting.GREEN));
					ColbyCraft.LOGGER.info("First Ender Dragon killed in {}: XP cap lifted there until {}s after its body is gone.",
						level.dimension().identifier(), DRAGON_GRACE_TICKS / 20);
				}
			}
		});
	}

	private static long nowMillis() {
		return testClockMillis != null ? testClockMillis : System.currentTimeMillis();
	}

	static long currentWindow() {
		return nowMillis() / WINDOW_MILLIS;
	}

	private static WindowState state(ServerPlayer player) {
		long window = currentWindow();
		WindowState s = STATES.computeIfAbsent(player.getUUID(), id -> new WindowState());
		if (s.windowIndex != window) {
			s.windowIndex = window;
			s.gained = 0;
			s.warned = false;
		}
		return s;
	}

	public static boolean isLifted(ServerPlayer player) {
		DragonLift lift = LIFTS.get(player.level().dimension());
		return lift != null && Scheduler.now() < lift.endsAt;
	}

	/** How much of an orb worth {@code amount} the player may still take this window. */
	public static int allowance(ServerPlayer player, int amount) {
		if (isLifted(player)) {
			return amount;
		}
		return Math.max(0, Math.min(amount, CAP - state(player).gained));
	}

	/** Records {@code used} XP from an orb worth {@code amount}, and tells the player if the cap swallowed any. */
	public static void record(ServerPlayer player, int amount, int used) {
		if (isLifted(player)) {
			return;
		}
		WindowState s = state(player);
		s.gained += used;
		if (used < amount || s.gained >= CAP) {
			tellCapped(player, s);
		}
	}

	public static int gained(ServerPlayer player) {
		return state(player).gained;
	}

	/** For tests. */
	public static void reset(ServerPlayer player) {
		STATES.remove(player.getUUID());
	}

	private static void tellCapped(ServerPlayer player, WindowState s) {
		if (!s.warned) {
			s.warned = true;
			player.sendSystemMessage(capMessage(s));
			ColbyCraft.LOGGER.info("{} hit the {} XP cap; window resets in {}.", player.getName().getString(), CAP, remaining(s.windowIndex));
			return;
		}
		long now = nowMillis();
		if (now - s.lastNoticeMillis < NOTICE_INTERVAL_MILLIS) {
			return;
		}
		s.lastNoticeMillis = now;
		player.sendSystemMessage(Component.literal("XP cap reached - resets in " + remaining(s.windowIndex)).withStyle(ChatFormatting.RED), true);
	}

	private static Component capMessage(WindowState s) {
		return Component.literal("You've hit the " + CAP + " XP cap for this " + WINDOW_MINUTES
			+ "-minute period. XP you pick up before it resets is lost. Resets in " + remaining(s.windowIndex) + ".").withStyle(ChatFormatting.RED);
	}

	private static String remaining(long windowIndex) {
		long ms = Math.max(0, (windowIndex + 1) * WINDOW_MILLIS - nowMillis());
		long seconds = ms / 1000;
		return String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	private static void checkReset(MinecraftServer server) {
		long window = currentWindow();
		if (window == lastWindow) {
			return;
		}
		long ended = lastWindow;
		lastWindow = window;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			WindowState s = STATES.get(player.getUUID());
			if (s != null && s.windowIndex == ended && s.gained >= CAP) {
				player.sendSystemMessage(Component.literal("Your XP cap has reset - you can gain XP again (up to " + CAP
					+ " in the next " + WINDOW_MINUTES + " minutes).").withStyle(ChatFormatting.GREEN));
			}
		}
	}

	private static void checkDragonLifts(MinecraftServer server) {
		LIFTS.entrySet().removeIf(entry -> {
			ServerLevel level = server.getLevel(entry.getKey());
			DragonLift lift = entry.getValue();
			if (level == null) {
				return true;
			}
			if (!lift.bodyGone && level.getEntity(lift.dragonId) == null) {
				lift.bodyGone = true;
				lift.endsAt = Scheduler.now() + DRAGON_GRACE_TICKS;
				announce(level, Component.literal("The XP cap returns in " + DRAGON_GRACE_TICKS / 20 + " seconds.").withStyle(ChatFormatting.YELLOW));
			}
			if (Scheduler.now() >= lift.endsAt) {
				announce(level, Component.literal("The XP cap is back in effect.").withStyle(ChatFormatting.YELLOW));
				ColbyCraft.LOGGER.info("XP cap back in effect in {}.", level.dimension().identifier());
				return true;
			}
			return false;
		});
	}

	private static void announce(ServerLevel level, Component message) {
		for (ServerPlayer player : level.players()) {
			player.sendSystemMessage(message);
		}
	}
}
