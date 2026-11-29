package com.colbycraft.world;

import com.colbycraft.util.Scheduler;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.level.Level;

/** Breeding growth and the Nether roof. */
public final class AnimalRules {
	private AnimalRules() {
	}

	public static final int BRED_GROWTH_MULTIPLIER = 3;
	/** The Nether's bedrock roof never generates above Y=127. */
	public static final double NETHER_ROOF_Y = 128.0;
	public static final float NETHER_ROOF_DAMAGE = 4.0F;

	public static void slowBredGrowth(AgeableMob baby) {
		if (baby != null && baby.isBaby()) {
			baby.setAge(baby.getAge() * BRED_GROWTH_MULTIPLIER);
		}
	}

	/**
	 * Any player at Y 128 or higher in the Nether, above the bedrock ceiling,
	 * takes vanilla's out-of-world damage: 4 every 10 ticks, through Creative,
	 * Spectator and totems, as below the world.
	 */
	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % 10 != 0) {
				return;
			}
			ServerLevel nether = server.getLevel(Level.NETHER);
			if (nether == null) {
				return;
			}
			for (ServerPlayer player : nether.players()) {
				if (player.getY() >= NETHER_ROOF_Y && player.isAlive()) {
					player.hurtServer(nether, nether.damageSources().fellOutOfWorld(), NETHER_ROOF_DAMAGE);
				}
			}
		});
	}
}
