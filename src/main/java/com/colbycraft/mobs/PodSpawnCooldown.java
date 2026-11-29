package com.colbycraft.mobs;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * Once any hostile mob spawns naturally, no other hostile mob may spawn
 * naturally within 6 blocks of that X/Z column, at any height, for 5 minutes.
 * Spawners, breeding and spawn eggs aren't affected. "Hostile" means
 * {@code Enemy}, which includes slimes, magma cubes, ghasts, shulkers, phantoms
 * and hoglins.
 */
public final class PodSpawnCooldown {
	private PodSpawnCooldown() {
	}

	static final long WINDOW_MILLIS = 5 * 60 * 1000L;
	static final double RADIUS = 6.0;

	private record SpawnRecord(ResourceKey<Level> dimension, double x, double z, long expiresAt) {
		boolean covers(Mob mob) {
			if (mob.level().dimension() != dimension) {
				return false;
			}
			double dx = x - mob.getX(), dz = z - mob.getZ();
			return dx * dx + dz * dz <= RADIUS * RADIUS;
		}
	}

	private static final Deque<SpawnRecord> RECENT = new ArrayDeque<>();

	static boolean allow(Mob mob) {
		prune(System.currentTimeMillis());
		for (SpawnRecord record : RECENT) {
			if (record.covers(mob)) {
				return false;
			}
		}
		return true;
	}

	static void record(Mob mob) {
		long now = System.currentTimeMillis();
		prune(now);
		RECENT.addLast(new SpawnRecord(mob.level().dimension(), mob.getX(), mob.getZ(), now + WINDOW_MILLIS));
	}

	private static void prune(long now) {
		while (!RECENT.isEmpty() && RECENT.peekFirst().expiresAt() <= now) {
			RECENT.pollFirst();
		}
	}

	/** For tests. */
	public static void clear() {
		RECENT.clear();
	}
}
