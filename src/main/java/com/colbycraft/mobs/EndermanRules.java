package com.colbycraft.mobs;

import com.colbycraft.ModSounds;
import com.colbycraft.util.Scheduler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Endermen:
 * <ul>
 * <li>Can't pick up blocks (see EndermanTakeBlockGoalMixin).</li>
 * <li>Dodge: a 50% chance to dodge a player's melee hit entirely. It teleports
 *     3-7 blocks away, 65% of the time into a 30-degree cone behind the
 *     attacker, which plays a custom sound. A dodge sets it on the attacker.</li>
 * <li>Pillar punish: a hit from a player standing at least a block above it
 *     has a 50% chance of a counter instead. It teleports behind the player,
 *     hits them with heavy knockback, and returns 0.4 s later.</li>
 * <li>Aggro teleport: the moment it turns hostile toward a player, it
 *     teleports 2-5 blocks from them, facing them, and plays a custom sound.
 *     This happens at most once per 5 seconds per Enderman.</li>
 * </ul>
 */
public final class EndermanRules {
	private EndermanRules() {
	}

	static final double DODGE_CHANCE = 0.50;
	static final double MIN_DODGE_DISTANCE = 3.0, MAX_DODGE_DISTANCE = 7.0;
	static final double BEHIND_BIAS_CHANCE = 0.65;
	static final double BEHIND_CONE_HALF_ANGLE = 30.0;
	static final int VERTICAL_SEARCH_RADIUS = 4;
	static final int CLEARANCE = 3;
	static final int MAX_ATTEMPTS = 16;
	static final double COUNTER_CHANCE = 0.50;
	static final double COUNTER_DISTANCE = 1.2;
	static final double COUNTER_KNOCKBACK = 1.8;
	static final int COUNTER_RETURN_TICKS = 8;
	static final double AGGRO_MIN_DISTANCE = 2.0, AGGRO_MAX_DISTANCE = 5.0;
	static final int AGGRO_COOLDOWN_TICKS = 100;

	private static final Set<UUID> PENDING_RETURN = new HashSet<>();
	private static final Map<UUID, Long> LAST_AGGRO = new HashMap<>();
	private static final Map<UUID, Long> LAST_OWN_TELEPORT = new HashMap<>();

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof Enderman enderman && source.getDirectEntity() instanceof ServerPlayer player
				&& source.getEntity() == player && !entity.level().isClientSide()) {
				return !onHitByPlayer(enderman, player);
			}
			return true;
		});
	}

	// --- Aggro teleport ---------------------------------------------------

	static void onTargetChanging(Enderman enderman, LivingEntity from, LivingEntity to) {
		if (!(to instanceof ServerPlayer player) || from == player) {
			return;
		}
		UUID id = enderman.getUUID();
		long now = Scheduler.now();
		Long last = LAST_AGGRO.get(id);
		if (last != null && now - last < AGGRO_COOLDOWN_TICKS) {
			return;
		}
		LAST_AGGRO.values().removeIf(t -> now - t >= AGGRO_COOLDOWN_TICKS);
		LAST_AGGRO.put(id, now);
		if (teleportedByOtherMove(id, now)) {
			playAggroSound(enderman);
			return;
		}
		Scheduler.later(1, () -> aggroTeleport(enderman, player, now));
	}

	private static void aggroTeleport(Enderman enderman, ServerPlayer player, long triggeredAt) {
		if (!enderman.isAlive()) {
			return;
		}
		ServerLevel level = (ServerLevel) enderman.level();
		boolean superseded = teleportedByOtherMove(enderman.getUUID(), triggeredAt);
		boolean reachable = !player.hasDisconnected() && player.isAlive() && player.level() == level;
		if (!superseded && reachable) {
			Vec3 dest = findAggroDestination(level, enderman, player);
			if (dest != null) {
				Vec3 origin = enderman.position();
				float yaw = yawToward(dest, player.position());
				if (enderman.teleportTo(level, dest.x, dest.y, dest.z, Set.of(), yaw, 0.0F, true)) {
					particles(level, origin);
					particles(level, dest);
				}
			}
		}
		playAggroSound(enderman);
	}

	private static boolean teleportedByOtherMove(UUID id, long since) {
		if (PENDING_RETURN.contains(id)) {
			return true;
		}
		Long moved = LAST_OWN_TELEPORT.get(id);
		return moved != null && moved >= since;
	}

	private static void noteOwnTeleport(Enderman enderman) {
		long now = Scheduler.now();
		LAST_OWN_TELEPORT.values().removeIf(t -> now - t > AGGRO_COOLDOWN_TICKS);
		LAST_OWN_TELEPORT.put(enderman.getUUID(), now);
	}

	private static void playAggroSound(Enderman enderman) {
		enderman.level().playSound(null, enderman.getX(), enderman.getY(), enderman.getZ(), ModSounds.ENDERMAN_AGGRO, SoundSource.HOSTILE, 1.0F, 1.0F);
	}

	private static Vec3 findAggroDestination(ServerLevel level, Enderman enderman, ServerPlayer player) {
		RandomSource random = enderman.getRandom();
		Vec3 p = player.position();
		for (int i = 0; i < MAX_ATTEMPTS; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			double distance = AGGRO_MIN_DISTANCE + random.nextDouble() * (AGGRO_MAX_DISTANCE - AGGRO_MIN_DISTANCE);
			Vec3 dest = findVerticalSlot(level, p.x + Math.cos(angle) * distance, p.z + Math.sin(angle) * distance, p.y);
			if (dest != null && dest.distanceToSqr(p) <= AGGRO_MAX_DISTANCE * AGGRO_MAX_DISTANCE) {
				return dest;
			}
		}
		return null;
	}

	// --- Dodge and pillar punish -------------------------------------------

	/** Returns true if the hit was dodged (cancelled). */
	static boolean onHitByPlayer(Enderman enderman, ServerPlayer player) {
		if (PENDING_RETURN.contains(enderman.getUUID())) {
			return false;
		}
		ServerLevel level = (ServerLevel) enderman.level();
		RandomSource random = enderman.getRandom();
		if (player.blockPosition().getY() > enderman.blockPosition().getY()
			&& random.nextDouble() < COUNTER_CHANCE && elevatedCounter(level, enderman, player)) {
			// Plugin parity: the counter doesn't cancel the hit itself.
			return false;
		}
		if (random.nextDouble() >= DODGE_CHANCE) {
			return false;
		}
		Vec3 p = player.position();
		for (int i = 0; i < MAX_ATTEMPTS; i++) {
			double distance = MIN_DODGE_DISTANCE + random.nextDouble() * (MAX_DODGE_DISTANCE - MIN_DODGE_DISTANCE);
			boolean behindBiased = random.nextDouble() < BEHIND_BIAS_CHANCE;
			double angle = behindBiased ? (random.nextDouble() * 2 - 1) * BEHIND_CONE_HALF_ANGLE : random.nextDouble() * 360.0 - 180.0;
			Vec3 offset = behind(player).yRot((float) Math.toRadians(angle)).scale(distance);
			Vec3 dest = findVerticalSlot(level, p.x + offset.x, p.z + offset.z, p.y);
			if (dest == null) {
				continue;
			}
			Vec3 origin = enderman.position();
			if (!enderman.teleportTo(level, dest.x, dest.y, dest.z, Set.of(), enderman.getYRot(), enderman.getXRot(), true)) {
				return false;
			}
			noteOwnTeleport(enderman);
			teleportEffects(level, origin, behindBiased);
			teleportEffects(level, dest, behindBiased);
			if (enderman.getTarget() != player && !player.isCreative() && !player.isSpectator()) {
				enderman.setTarget(player);
			}
			return true;
		}
		return false;
	}

	private static boolean elevatedCounter(ServerLevel level, Enderman enderman, ServerPlayer player) {
		Vec3 origin = enderman.position();
		float originYaw = enderman.getYRot();
		Vec3 behind = behind(player);
		Vec3 dest = player.position().add(behind.scale(COUNTER_DISTANCE));
		if (!isCounterDestinationClear(level, dest)) {
			return false;
		}
		float yaw = yawToward(dest, dest.subtract(behind));
		if (!enderman.teleportTo(level, dest.x, dest.y, dest.z, Set.of(), yaw, 0.0F, true)) {
			return false;
		}
		noteOwnTeleport(enderman);
		teleportEffects(level, origin, true);
		teleportEffects(level, dest, true);
		enderman.doHurtTarget(level, player);
		player.knockback(COUNTER_KNOCKBACK, behind.x, behind.z, level.damageSources().mobAttack(enderman), 0.0F);
		player.needsSync = true;
		UUID id = enderman.getUUID();
		PENDING_RETURN.add(id);
		Scheduler.later(COUNTER_RETURN_TICKS, () -> {
			PENDING_RETURN.remove(id);
			if (!enderman.isAlive() || enderman.level() != level) {
				return;
			}
			Vec3 current = enderman.position();
			if (enderman.teleportTo(level, origin.x, origin.y, origin.z, Set.of(), originYaw, 0.0F, true)) {
				teleportEffects(level, current, true);
				teleportEffects(level, origin, true);
			}
		});
		return true;
	}

	private static boolean isCounterDestinationClear(ServerLevel level, Vec3 dest) {
		BlockPos base = BlockPos.containing(dest);
		if (base.getY() < level.getMinY() || base.getY() + CLEARANCE >= level.getMaxY() || !level.getWorldBorder().isWithinBounds(base)) {
			return false;
		}
		for (int i = 0; i < CLEARANCE; i++) {
			if (!isOpen(level, base.above(i))) {
				return false;
			}
		}
		return true;
	}

	/** The direction behind a player, from their facing. */
	static Vec3 behind(Player player) {
		double yaw = Math.toRadians(player.getYRot());
		return new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
	}

	private static Vec3 findVerticalSlot(ServerLevel level, double x, double z, double anchorY) {
		int bx = Mth.floor(x), bz = Mth.floor(z), by = Mth.floor(anchorY);
		for (int r = 0; r <= VERTICAL_SEARCH_RADIUS; r++) {
			for (int dy : r == 0 ? new int[]{0} : new int[]{r, -r}) {
				Vec3 c = tryColumn(level, bx, by + dy, bz);
				if (c != null) {
					return c;
				}
			}
		}
		return null;
	}

	private static Vec3 tryColumn(ServerLevel level, int x, int floorY, int z) {
		if (floorY < level.getMinY() || floorY + CLEARANCE >= level.getMaxY()) {
			return null;
		}
		BlockPos floor = new BlockPos(x, floorY, z);
		BlockState floorState = level.getBlockState(floor);
		if (!floorState.isSolid() || !floorState.getFluidState().isEmpty()) {
			return null;
		}
		for (int i = 1; i <= CLEARANCE; i++) {
			if (!isOpen(level, floor.above(i))) {
				return null;
			}
		}
		if (!level.getWorldBorder().isWithinBounds(floor)) {
			return null;
		}
		return new Vec3(x + 0.5, floorY + 1, z + 0.5);
	}

	/** Passable, with no liquid or fire. */
	private static boolean isOpen(ServerLevel level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		return s.getFluidState().isEmpty() && !s.is(BlockTags.FIRE) && s.getCollisionShape(level, pos).isEmpty();
	}

	private static float yawToward(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0F;
	}

	private static void teleportEffects(ServerLevel level, Vec3 at, boolean behindBiased) {
		particles(level, at);
		Holder<SoundEvent> sound = behindBiased ? ModSounds.ENDERMAN_DODGE_TELEPORT : BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.ENDERMAN_TELEPORT);
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, 1.0F, 1.0F);
	}

	private static void particles(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, 24, 0.3, 0.5, 0.3, 0.0);
	}
}
