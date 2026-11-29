package com.colbycraft.world;

import net.minecraft.server.level.ServerLevel;

/**
 * Day and night by the world clock, not sky brightness. Brightness drops in
 * rain, so a daytime thunderstorm reads as night and rain clearing at dusk
 * reads as a false sunrise.
 */
public final class WorldTime {
	private WorldTime() {
	}

	public static final long NIGHT_START = 12523L;
	public static final long NIGHT_END = 23478L;

	public static boolean hasDayNightCycle(ServerLevel level) {
		return level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime() && level.dimensionType().defaultClock().isPresent();
	}

	public static long timeOfDay(ServerLevel level) {
		return Math.floorMod(level.getDefaultClockTime(), 24000L);
	}

	public static boolean isNight(ServerLevel level) {
		long time = timeOfDay(level);
		return time >= NIGHT_START && time < NIGHT_END;
	}
}
