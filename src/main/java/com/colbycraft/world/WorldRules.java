package com.colbycraft.world;

/** Small world-level constants shared between mixins and tests. */
public final class WorldRules {
	private WorldRules() {
	}

	/** A bed or respawn anchor used in the wrong dimension: power 1, a ghast fireball's, instead of 5. */
	public static final float BAD_RESPAWN_EXPLOSION_POWER = 1.0F;
}
