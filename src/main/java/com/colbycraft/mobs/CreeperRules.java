package com.colbycraft.mobs;

import com.colbycraft.mixin.CreeperAccessor;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;

/**
 * Creeper stats and spawning:
 * <ul>
 * <li>Max health 60. It drops to 1 while the fuse is lit and returns to a full
 *     60 once the fuse is fully out.</li>
 * <li>Follow range 32, step height 1.2 (clears a full block), jump strength x1.5.</li>
 * <li>Explosion radius 4, or 8 when charged.</li>
 * <li>Only 35% of natural spawn attempts succeed. A second creeper within 24
 *     blocks is allowed half the time, and never a third.</li>
 * </ul>
 */
public final class CreeperRules {
	private CreeperRules() {
	}

	public static final double MAX_HEALTH = 60.0;
	public static final double FUSE_LIT_MAX_HEALTH = 1.0;
	public static final double FOLLOW_RANGE = 32.0;
	public static final double STEP_HEIGHT = 1.2;
	/** Vanilla's default jump strength (0.42) times 1.5. */
	public static final double JUMP_STRENGTH = 0.42 * 1.5;
	/** Vanilla doubles this for charged creepers, giving 8. */
	public static final int EXPLOSION_RADIUS = 4;

	static final double NATURAL_SPAWN_KEEP_CHANCE = 0.35;
	static final double POD_RADIUS = 24.0;
	static final int POD_MAX_SIZE = 2;
	static final double SECOND_IN_POD_CHANCE = 0.5;

	public static void addAttributes(AttributeSupplier.Builder builder) {
		builder.add(Attributes.MAX_HEALTH, MAX_HEALTH)
			.add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
			.add(Attributes.STEP_HEIGHT, STEP_HEIGHT)
			.add(Attributes.JUMP_STRENGTH, JUMP_STRENGTH);
	}

	public static boolean isFuseLit(Creeper creeper) {
		return ((CreeperAccessor) creeper).colbycraft$getSwell() > 0 || creeper.isIgnited();
	}

	/** Sets max health to 1 while the fuse is lit and 60 otherwise. Each switch also sets health to the new full value. */
	public static void applyFuseHealth(Creeper creeper) {
		AttributeInstance maxHealth = creeper.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth == null || !creeper.isAlive()) {
			return;
		}
		double wanted = isFuseLit(creeper) ? FUSE_LIT_MAX_HEALTH : MAX_HEALTH;
		if (maxHealth.getBaseValue() == wanted) {
			return;
		}
		maxHealth.setBaseValue(wanted);
		creeper.setHealth((float) maxHealth.getValue());
	}

	/** Whether a natural spawn attempt for this creeper may go ahead. */
	public static boolean allowNaturalSpawn(Creeper creeper, LevelAccessor level, RandomSource random) {
		if (random.nextDouble() > NATURAL_SPAWN_KEEP_CHANCE) {
			return false;
		}
		AABB box = creeper.getBoundingBox().inflate(POD_RADIUS);
		int nearby = level.getEntitiesOfClass(Creeper.class, box,
			other -> other != creeper && other.distanceToSqr(creeper) <= POD_RADIUS * POD_RADIUS).size();
		if (nearby >= POD_MAX_SIZE) {
			return false;
		}
		return nearby < 1 || random.nextDouble() <= SECOND_IN_POD_CHANCE;
	}
}
