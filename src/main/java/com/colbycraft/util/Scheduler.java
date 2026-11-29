package com.colbycraft.util;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

/** Runs tasks a number of server ticks from now, on the server thread. */
public final class Scheduler {
	private Scheduler() {
	}

	private record Task(long dueTick, Runnable action) {
	}

	private static final List<Task> TASKS = new ArrayList<>();
	private static long tick;
	private static MinecraftServer server;

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(s -> {
			server = s;
			TASKS.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
			server = null;
			TASKS.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			tick++;
			if (TASKS.isEmpty()) {
				return;
			}
			List<Task> due = new ArrayList<>();
			TASKS.removeIf(t -> {
				if (t.dueTick() <= tick) {
					due.add(t);
					return true;
				}
				return false;
			});
			due.forEach(t -> t.action().run());
		});
	}

	/** Runs {@code action} after {@code delayTicks} ticks (at least 1). */
	public static void later(int delayTicks, Runnable action) {
		TASKS.add(new Task(tick + Math.max(1, delayTicks), action));
	}

	/** Server ticks since start. Unlike the world clock, it can't be changed by commands. */
	public static long now() {
		return tick;
	}

	public static MinecraftServer server() {
		return server;
	}
}
