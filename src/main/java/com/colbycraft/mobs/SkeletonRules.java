package com.colbycraft.mobs;

import com.colbycraft.ColbyCraft;
import com.colbycraft.util.Scheduler;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;

/**
 * Plain skeletons (not strays, bogged, parched or wither skeletons):
 * <ul>
 * <li>Movement x0.2 while targeting: stationary snipers.</li>
 * <li>Follow range 32. A target is dropped once it's more than 32 blocks away
 *     or 10 blocks above or below, checked every 2 ticks.</li>
 * <li>Shots are a fixed time apart: 120 ticks (6 s) on Easy and Normal, 100
 *     (5 s) on Hard.</li>
 * <li>Arrows leave at 4x speed, aimed straight at the target's eyes instead of
 *     vanilla's arc.</li>
 * <li>With no target, a skeleton falls back to whoever last hurt it, then to
 *     the nearest player, if either is in view and in range.</li>
 * <li>Damage is a flat 3 / 4 / 5 (Easy / Normal / Hard), for arrows and melee.</li>
 * </ul>
 */
public final class SkeletonRules {
	private SkeletonRules() {
	}

	static final double TARGETING_SPEED_MULTIPLIER = -0.8;
	public static final float SHOT_VELOCITY = 1.6F * 4.0F;
	public static final double VIEW_RANGE = 32.0;
	static final double MAX_HEIGHT_DIFFERENCE = 10.0;
	public static final int SHOT_INTERVAL_EASY_NORMAL = 120;
	public static final int SHOT_INTERVAL_HARD = 100;
	/** A skeleton draws for 20 ticks before it fires. */
	static final int BOW_DRAW_TICKS = 20;
	static final float DAMAGE_EASY = 3.0F, DAMAGE_NORMAL = 4.0F, DAMAGE_HARD = 5.0F;

	public static final Identifier TARGETING_SLOW_ID = ColbyCraft.id("skeleton_targeting_slow");

	private static final Map<UUID, Long> LAST_SHOT = new HashMap<>();
	private static final Map<UUID, UUID> LAST_ATTACKER = new HashMap<>();

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % 2 == 0) {
				enforceRange(server);
			}
		});
	}

	private static void enforceRange(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			List<Skeleton> skeletons = new ArrayList<>();
			level.getEntities(EntityTypes.SKELETON, Entity::isAlive, skeletons);
			for (Skeleton skeleton : skeletons) {
				LivingEntity target = skeleton.getTarget();
				if (target != null && !inRange(skeleton, target)) {
					skeleton.setTarget(null);
				}
			}
		}
		if (Scheduler.now() % 1200 == 0) {
			LAST_SHOT.entrySet().removeIf(e -> Scheduler.now() - e.getValue() > 6000);
		}
	}

	static boolean inRange(LivingEntity skeleton, LivingEntity target) {
		if (target.level() != skeleton.level()) {
			return false;
		}
		if (Math.abs(target.getY() - skeleton.getY()) > MAX_HEIGHT_DIFFERENCE) {
			return false;
		}
		return target.distanceToSqr(skeleton) <= VIEW_RANGE * VIEW_RANGE;
	}

	static boolean allowTarget(Mob skeleton, LivingEntity target) {
		return target == null || inRange(skeleton, target);
	}

	static void onTargetChanging(Mob skeleton, LivingEntity from, LivingEntity to) {
		AttributeInstance speed = skeleton.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			boolean has = speed.hasModifier(TARGETING_SLOW_ID);
			if (to != null && !has) {
				speed.addTransientModifier(new AttributeModifier(TARGETING_SLOW_ID, TARGETING_SPEED_MULTIPLIER, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			} else if (to == null && has) {
				speed.removeModifier(TARGETING_SLOW_ID);
			}
		}
		if (to == null && from != null) {
			Scheduler.later(1, () -> {
				if (!skeleton.isAlive() || skeleton.getTarget() != null) {
					return;
				}
				LivingEntity fallback = fallbackTarget(skeleton);
				if (fallback != null) {
					skeleton.setTarget(fallback);
				}
			});
		}
	}

	private static LivingEntity fallbackTarget(Mob skeleton) {
		ServerLevel level = (ServerLevel) skeleton.level();
		UUID attackerId = LAST_ATTACKER.get(skeleton.getUUID());
		if (attackerId != null && level.getEntity(attackerId) instanceof LivingEntity living && isValidTarget(skeleton, living)) {
			return living;
		}
		LivingEntity nearest = null;
		double best = Double.MAX_VALUE;
		for (ServerPlayer player : level.players()) {
			if (!isValidTarget(skeleton, player)) {
				continue;
			}
			double d = player.distanceToSqr(skeleton);
			if (d < best) {
				best = d;
				nearest = player;
			}
		}
		return nearest;
	}

	private static boolean isValidTarget(Mob skeleton, LivingEntity candidate) {
		if (!candidate.isAlive() || candidate.isRemoved()) {
			return false;
		}
		if (candidate instanceof Player p && (p.isCreative() || p.isSpectator())) {
			return false;
		}
		return inRange(skeleton, candidate) && skeleton.hasLineOfSight(candidate);
	}

	/** Remembers who last hurt a skeleton (players and tamed pets), for the fallback target. */
	public static void onSkeletonHurt(LivingEntity skeleton, DamageSource source) {
		Entity attacker = source.getEntity();
		if (attacker instanceof Player || (attacker instanceof OwnableEntity own && own.getOwnerReference() != null)) {
			LAST_ATTACKER.put(skeleton.getUUID(), attacker.getUUID());
		}
	}

	/** The flat damage a skeleton deals, arrows and melee alike. */
	public static float flatDamage(Difficulty difficulty) {
		return switch (difficulty) {
			case HARD -> DAMAGE_HARD;
			case EASY -> DAMAGE_EASY;
			default -> DAMAGE_NORMAL;
		};
	}

	public static void onShot(Mob skeleton) {
		LAST_SHOT.put(skeleton.getUUID(), Scheduler.now());
	}

	public static int shotInterval(Difficulty difficulty) {
		return difficulty == Difficulty.HARD ? SHOT_INTERVAL_HARD : SHOT_INTERVAL_EASY_NORMAL;
	}

	/**
	 * Whether the skeleton must hold off starting a new draw. The draw itself
	 * takes {@link #BOW_DRAW_TICKS}, so a draw may start that long before the
	 * interval is up, which puts each arrow exactly one interval after the last.
	 */
	static boolean isThrottled(Mob skeleton) {
		Long shotAt = LAST_SHOT.get(skeleton.getUUID());
		if (shotAt == null) {
			return false;
		}
		int interval = shotInterval(skeleton.level().getDifficulty());
		return Scheduler.now() - shotAt < interval - BOW_DRAW_TICKS;
	}

	/**
	 * Holds the MOVE flag while the skeleton is between shots. That keeps
	 * vanilla's bow goal, which needs MOVE too, from starting a new draw. It
	 * never interrupts a draw already under way, so every draw that starts ends
	 * in an arrow.
	 */
	public static final class ThrottleGoal extends Goal {
		private final Mob skeleton;

		public ThrottleGoal(Mob skeleton) {
			this.skeleton = skeleton;
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return !skeleton.isUsingItem() && isThrottled(skeleton);
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}
	}
}
