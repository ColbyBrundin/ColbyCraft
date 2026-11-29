package com.colbycraft.mobs;

import com.colbycraft.ColbyCraft;
import com.colbycraft.mixin.CreeperAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * How creepers move and when they may explode. This runs once a tick, before
 * the world ticks, as the plugin's scheduler task did.
 *
 * <ul>
 * <li><b>Freeze when watched:</b> a creeper stops dead while any player has a
 *     clear line of sight to it: within 40 blocks, within 90 degrees of where
 *     they're looking, to any of 9 points on its hitbox. Glass, panes, bars,
 *     chains, fences, gates, scaffolding, ice, barriers, light blocks, copper
 *     grates, spawners, trial spawners, vaults, mangrove roots, slime and
 *     honey blocks don't block the sight line, and neither do up to 2 leaf
 *     blocks. A creeper only counts as unwatched after 4 unwatched ticks in a
 *     row.</li>
 * <li><b>Fuse lock:</b> while watched, a creeper can't target anyone or start
 *     its fuse. A fuse lit while it was unwatched keeps climbing and goes off
 *     on schedule. That exception ends the moment the fuse stops climbing.</li>
 * <li><b>Chase:</b> while targeting a player it re-paths straight at them at
 *     2.5x speed. It re-paths every 3 ticks, or sooner once the target has moved
 *     0.75 blocks. Within 2 blocks it hands over to vanilla's melee and swell
 *     goals.</li>
 * <li><b>Re-target:</b> when it stops being watched, it picks the nearest
 *     player it can see within its follow range.</li>
 * <li><b>Memory:</b> after losing sight of its target it keeps walking toward
 *     their last position for 3 seconds, if that spot is within 16 blocks.</li>
 * <li>It flees cats within 12 blocks.</li>
 * <li>Charged creepers are never frozen.</li>
 * </ul>
 */
public final class CreeperBrain {
	private CreeperBrain() {
	}

	static final double VIEW_RANGE = 40.0;
	static final double VIEW_ANGLE_DEGREES = 90.0;
	static final double CHASE_PATH_SPEED = 2.5;
	static final double CHASE_HANDOFF_DISTANCE = 2.0;
	static final double CAT_AVOID_RADIUS = 12.0;
	static final double REPATH_DISTANCE_THRESHOLD = 0.75;
	static final int REPATH_MAX_INTERVAL_TICKS = 3;
	static final int MEMORY_DURATION_TICKS = 60;
	static final double MEMORY_MAX_DISTANCE = 16.0;
	static final int UNWATCHED_DEBOUNCE_TICKS = 4;
	static final int MAX_LEAVES_SEEN_THROUGH = 2;

	public static final Identifier FREEZE_ID = ColbyCraft.id("creeper_freeze");

	/** Per-creeper state, dropped when the creeper is gone. */
	private static final class State {
		boolean permittedIgnition;
		int unwatchedStreak;
		boolean watched;
		Integer lastSwell;
		Vec3 lastPathTarget;
		long lastPathTick = Long.MIN_VALUE;
		Vec3 lastKnownPlayerPos;
		long lastKnownPlayerTick;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	private static long tick;

	public static void register() {
		ServerTickEvents.START_SERVER_TICK.register(CreeperBrain::tick);
	}

	private static State state(Creeper creeper) {
		return STATES.computeIfAbsent(creeper.getUUID(), id -> new State());
	}

	private static void tick(MinecraftServer server) {
		tick++;
		Set<UUID> live = new HashSet<>();
		for (ServerLevel level : server.getAllLevels()) {
			List<Creeper> creepers = new ArrayList<>();
			level.getEntities(EntityTypes.CREEPER, Creeper::isAlive, creepers);
			for (Creeper creeper : creepers) {
				live.add(creeper.getUUID());
				tickCreeper(level, creeper);
			}
		}
		STATES.keySet().retainAll(live);
	}

	private static void tickCreeper(ServerLevel level, Creeper creeper) {
		State s = state(creeper);
		boolean watched = resolveWatched(level, creeper, s);
		updateIgniteBlock(level, creeper, s, watched);
		// After the ignite block, so a fuse it just put out counts as out.
		CreeperRules.applyFuseHealth(creeper);
		boolean frozen = updateFreeze(creeper, s, watched);
		if (!frozen && creeper.getTarget() == null) {
			reacquireTarget(level, creeper);
		}
		Cat cat = frozen ? null : nearestCat(level, creeper);
		if (cat != null) {
			driveToward(creeper, s, fleeDestination(creeper, cat));
		} else if (!frozen) {
			if (creeper.getTarget() instanceof Player player) {
				s.lastKnownPlayerPos = player.position();
				s.lastKnownPlayerTick = tick;
				driveToward(creeper, s, player.position());
			} else {
				Vec3 remembered = recall(creeper, s);
				if (remembered != null) {
					driveToward(creeper, s, remembered);
				}
			}
		}
	}

	private static void driveToward(Creeper creeper, State s, Vec3 destination) {
		if (destination.distanceToSqr(creeper.position()) < CHASE_HANDOFF_DISTANCE * CHASE_HANDOFF_DISTANCE) {
			s.lastPathTarget = null;
			s.lastPathTick = Long.MIN_VALUE;
			return;
		}
		boolean repath = s.lastPathTarget == null
			|| s.lastPathTarget.distanceToSqr(destination) > REPATH_DISTANCE_THRESHOLD * REPATH_DISTANCE_THRESHOLD
			|| tick - s.lastPathTick >= REPATH_MAX_INTERVAL_TICKS;
		if (!repath) {
			return;
		}
		creeper.getNavigation().moveTo(destination.x, destination.y, destination.z, CHASE_PATH_SPEED);
		s.lastPathTarget = destination;
		s.lastPathTick = tick;
	}

	private static void reacquireTarget(ServerLevel level, Creeper creeper) {
		double range = creeper.getAttributeValue(Attributes.FOLLOW_RANGE);
		Player nearest = null;
		double best = range * range;
		for (ServerPlayer player : level.players()) {
			if (!isTargetable(player)) {
				continue;
			}
			double d = player.distanceToSqr(creeper);
			if (d < best && creeper.hasLineOfSight(player)) {
				best = d;
				nearest = player;
			}
		}
		if (nearest != null) {
			creeper.setTarget(nearest);
		}
	}

	/** Creative and Spectator players are no target here, as with vanilla's own targeting. */
	static boolean isTargetable(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && !player.isCreative();
	}

	private static Vec3 recall(Creeper creeper, State s) {
		if (s.lastKnownPlayerPos == null) {
			return null;
		}
		if (tick - s.lastKnownPlayerTick > MEMORY_DURATION_TICKS) {
			s.lastKnownPlayerPos = null;
			return null;
		}
		if (s.lastKnownPlayerPos.distanceToSqr(creeper.position()) > MEMORY_MAX_DISTANCE * MEMORY_MAX_DISTANCE) {
			return null;
		}
		return s.lastKnownPlayerPos;
	}

	private static boolean resolveWatched(ServerLevel level, Creeper creeper, State s) {
		boolean watched;
		if (creeper.isPowered()) {
			s.unwatchedStreak = 0;
			watched = false;
		} else if (isWatchedByAnyPlayer(level, creeper)) {
			s.unwatchedStreak = 0;
			watched = true;
		} else {
			s.unwatchedStreak++;
			watched = s.unwatchedStreak < UNWATCHED_DEBOUNCE_TICKS;
		}
		s.watched = watched;
		return watched;
	}

	/**
	 * The result of this tick's check, so that target and ignite hooks firing
	 * later in the tick agree with it.
	 */
	public static boolean isCurrentlyWatched(Creeper creeper) {
		State s = STATES.get(creeper.getUUID());
		if (s != null) {
			return s.watched;
		}
		return creeper.level() instanceof ServerLevel level && isWatchedByAnyPlayer(level, creeper);
	}

	private static boolean updateFreeze(Creeper creeper, State s, boolean watched) {
		AttributeInstance speed = creeper.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return false;
		}
		boolean has = speed.hasModifier(FREEZE_ID);
		if (watched && !has) {
			speed.addTransientModifier(new AttributeModifier(FREEZE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			creeper.getNavigation().stop();
			Vec3 v = creeper.getDeltaMovement();
			creeper.setDeltaMovement(0.0, v.y, 0.0);
			s.lastPathTarget = null;
			s.lastPathTick = Long.MIN_VALUE;
		} else if (!watched && has) {
			speed.removeModifier(FREEZE_ID);
		}
		return watched;
	}

	private static void updateIgniteBlock(ServerLevel level, Creeper creeper, State s, boolean watched) {
		CreeperAccessor acc = (CreeperAccessor) creeper;
		int swell = acc.colbycraft$getSwell();
		Integer previous = s.lastSwell;
		s.lastSwell = swell;
		if (!watched) {
			s.permittedIgnition = swell > 0 && (previous == null || swell >= previous);
			return;
		}
		if (s.permittedIgnition) {
			if (swell > 0 && (previous == null || swell > previous)) {
				return;
			}
			s.permittedIgnition = false;
		}
		boolean wasFusing = swell > 0;
		if (wasFusing) {
			acc.colbycraft$setSwell(0);
			acc.colbycraft$setOldSwell(0);
			creeper.setSwellDir(-1);
			s.lastSwell = 0;
		}
		if (creeper.getTarget() != null) {
			creeper.setTarget(null);
		}
		if (wasFusing) {
			ClientboundStopSoundPacket stop = new ClientboundStopSoundPacket(
				BuiltInRegistries.SOUND_EVENT.getKey(SoundEvents.CREEPER_PRIMED), SoundSource.HOSTILE);
			for (ServerPlayer p : level.players()) {
				p.connection.send(stop);
			}
		}
	}

	/** Whether a creeper may take {@code target}. Losing a target is always allowed. */
	public static boolean allowTarget(Creeper creeper, LivingEntity target) {
		return target == null || creeper.isPowered() || !isCurrentlyWatched(creeper);
	}

	private static Cat nearestCat(ServerLevel level, Creeper creeper) {
		Cat nearest = null;
		double best = Double.MAX_VALUE;
		for (Cat cat : level.getEntitiesOfClass(Cat.class, creeper.getBoundingBox().inflate(CAT_AVOID_RADIUS),
			c -> c.distanceToSqr(creeper) <= CAT_AVOID_RADIUS * CAT_AVOID_RADIUS)) {
			double d = cat.distanceToSqr(creeper);
			if (d < best) {
				best = d;
				nearest = cat;
			}
		}
		return nearest;
	}

	private static Vec3 fleeDestination(Creeper creeper, Cat cat) {
		Vec3 away = creeper.position().subtract(cat.position());
		away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
		return creeper.position().add(away.scale(CAT_AVOID_RADIUS));
	}

	// --- Sight -------------------------------------------------------------

	public static boolean isWatchedByAnyPlayer(ServerLevel level, Creeper creeper) {
		for (ServerPlayer player : level.players()) {
			if (isWatchedBy(level, creeper, player)) {
				return true;
			}
		}
		return false;
	}

	/** Whether this one player has a clear sight line to any of the creeper's 9 sample points. */
	public static boolean isWatchedBy(ServerLevel level, Creeper creeper, Player player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		for (Vec3 point : samplePoints(creeper.getBoundingBox())) {
			if (canSee(level, eye, look, point)) {
				return true;
			}
		}
		return false;
	}

	private static List<Vec3> samplePoints(AABB box) {
		List<Vec3> points = new ArrayList<>(9);
		points.add(box.getCenter());
		for (double x : new double[]{box.minX, box.maxX}) {
			for (double y : new double[]{box.minY, box.maxY}) {
				for (double z : new double[]{box.minZ, box.maxZ}) {
					points.add(new Vec3(x, y, z));
				}
			}
		}
		return points;
	}

	static boolean canSee(ServerLevel level, Vec3 eye, Vec3 look, Vec3 point) {
		Vec3 to = point.subtract(eye);
		double distance = to.length();
		if (distance > VIEW_RANGE) {
			return false;
		}
		if (distance < 0.001) {
			return true;
		}
		Vec3 dir = to.scale(1.0 / distance);
		double cos = Math.max(-1.0, Math.min(1.0, look.normalize().dot(dir)));
		if (Math.toDegrees(Math.acos(cos)) > VIEW_ANGLE_DEGREES) {
			return false;
		}
		int[] leaves = {0};
		Boolean blocked = BlockGetter.traverseBlocks(eye, point, level, (lvl, pos) -> {
			BlockState state = lvl.getBlockState(pos);
			if (state.is(BlockTags.LEAVES)) {
				leaves[0]++;
				return leaves[0] > MAX_LEAVES_SEEN_THROUGH ? Boolean.TRUE : null;
			}
			if (isSeeThrough(state)) {
				return null;
			}
			VoxelShape shape = state.getCollisionShape(lvl, pos);
			if (shape.isEmpty()) {
				return null;
			}
			BlockHitResult hit = shape.clip(eye, point, pos);
			return hit != null ? Boolean.TRUE : null;
		}, lvl -> Boolean.FALSE);
		return !blocked;
	}

	/** Blocks you can plainly see through, which don't stop a watcher's sight line. */
	static boolean isSeeThrough(BlockState state) {
		Block b = state.getBlock();
		if (state.is(BlockTags.IMPERMEABLE) || state.is(BlockTags.ICE) || state.is(BlockTags.FENCES) || state.is(BlockTags.FENCE_GATES)) {
			return true;
		}
		if (b == Blocks.IRON_BARS || b == Blocks.SCAFFOLDING || b == Blocks.BARRIER || b == Blocks.LIGHT
			|| b == Blocks.SPAWNER || b == Blocks.TRIAL_SPAWNER || b == Blocks.VAULT || b == Blocks.MANGROVE_ROOTS
			|| b == Blocks.SLIME_BLOCK || b == Blocks.HONEY_BLOCK) {
			return true;
		}
		// Glass panes, chains and copper grates have no tag of their own, so they
		// are matched by registry name. That covers every dyed pane and every
		// weathered and waxed copper variant.
		String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
		return path.endsWith("glass_pane") || path.endsWith("_chain") || path.equals("iron_chain") || path.endsWith("copper_grate");
	}

	static BlockPos debugPos(Vec3 v) {
		return BlockPos.containing(v);
	}
}
