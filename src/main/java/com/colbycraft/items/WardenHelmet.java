package com.colbycraft.items;

import com.colbycraft.net.WardenGlowPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the Warden Helmet does for whoever wears it:
 * <ul>
 * <li>Every 6 seconds, each hostile mob within 20 blocks glows for 12 seconds,
 *     for the wearer only. The client draws the outline (see
 *     {@code WardenGlowClient}), so nothing is changed for other players.</li>
 * <li>The same pulse gives Resistance I for 12 seconds while the wearer is
 *     below Y=0 in the Overworld.</li>
 * <li>Every step a hostile mob within 20 blocks takes is played to the wearer
 *     a second time. The extra step barely fades with distance, and creepers
 *     are twice as loud.</li>
 * </ul>
 */
public final class WardenHelmet {
	private WardenHelmet() {
	}

	static final double RADIUS = 20.0;
	static final int PULSE_TICKS = 6 * 20;
	static final int GLOW_TICKS = 12 * 20;
	static final int RESISTANCE_TICKS = 12 * 20;

	/** Vanilla takes a step every 1/0.6 blocks walked. */
	private static final double STEP_DISTANCE = 1.0 / 0.6;
	/** Moving more than this between ticks is a teleport, not a step. */
	private static final double MAX_STEP_MOVE = 3.0;
	/** The extra step plays this far from the wearer toward the mob, so it keeps its direction. */
	private static final double SOUND_OFFSET = 2.0;
	private static final float STEP_VOLUME_NEAR = 0.3F, STEP_VOLUME_FAR = 0.2F;
	private static final float CREEPER_STEP_VOLUME_NEAR = 0.6F, CREEPER_STEP_VOLUME_FAR = 0.45F;

	/** Mobs with a step sound of their own. The rest, creepers included, use the sound of the block they walk on. */
	private static final Map<EntityType<?>, SoundEvent> STEP_SOUNDS = Map.ofEntries(
		Map.entry(EntityTypes.ZOMBIE, SoundEvents.ZOMBIE_STEP),
		Map.entry(EntityTypes.HUSK, SoundEvents.HUSK_STEP),
		Map.entry(EntityTypes.ZOMBIE_VILLAGER, SoundEvents.ZOMBIE_VILLAGER_STEP),
		Map.entry(EntityTypes.DROWNED, SoundEvents.DROWNED_STEP),
		Map.entry(EntityTypes.SKELETON, SoundEvents.SKELETON_STEP),
		Map.entry(EntityTypes.STRAY, SoundEvents.STRAY_STEP),
		Map.entry(EntityTypes.WITHER_SKELETON, SoundEvents.WITHER_SKELETON_STEP),
		Map.entry(EntityTypes.BOGGED, SoundEvents.BOGGED_STEP),
		Map.entry(EntityTypes.PARCHED, SoundEvents.PARCHED_STEP),
		Map.entry(EntityTypes.SPIDER, SoundEvents.SPIDER_STEP),
		Map.entry(EntityTypes.CAVE_SPIDER, SoundEvents.SPIDER_STEP),
		Map.entry(EntityTypes.SILVERFISH, SoundEvents.SILVERFISH_STEP),
		Map.entry(EntityTypes.ENDERMITE, SoundEvents.ENDERMITE_STEP),
		Map.entry(EntityTypes.RAVAGER, SoundEvents.RAVAGER_STEP),
		Map.entry(EntityTypes.WARDEN, SoundEvents.WARDEN_STEP),
		Map.entry(EntityTypes.HOGLIN, SoundEvents.HOGLIN_STEP),
		Map.entry(EntityTypes.ZOGLIN, SoundEvents.ZOGLIN_STEP),
		Map.entry(EntityTypes.PIGLIN_BRUTE, SoundEvents.PIGLIN_BRUTE_STEP)
	);

	private static final class StepState {
		Vec3 last;
		ServerLevel level;
		double walked;

		StepState(Vec3 last, ServerLevel level) {
			this.last = last;
			this.level = level;
		}
	}

	private static final Map<UUID, StepState> STEPS = new HashMap<>();
	private static long ticks;

	public static boolean isWearing(ServerPlayer player) {
		return !player.isSpectator() && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.WARDEN_HELMET);
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WardenHelmet::tick);
	}

	private static void tick(MinecraftServer server) {
		ticks++;
		List<ServerPlayer> wearers = new ArrayList<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (isWearing(player)) {
				wearers.add(player);
			}
		}
		if (ticks % PULSE_TICKS == 0) {
			wearers.forEach(WardenHelmet::pulse);
		}
		if (ticks % 2 == 0) {
			footsteps(wearers);
		}
	}

	public static void pulse(ServerPlayer wearer) {
		List<Integer> ids = new ArrayList<>();
		for (LivingEntity mob : hostilesNear(wearer)) {
			ids.add(mob.getId());
		}
		if (!ids.isEmpty() && ServerPlayNetworking.canSend(wearer, WardenGlowPayload.TYPE)) {
			ServerPlayNetworking.send(wearer, new WardenGlowPayload(ids, GLOW_TICKS));
		}
		if (wearer.level().dimension() == Level.OVERWORLD && wearer.getY() < 0) {
			wearer.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, RESISTANCE_TICKS, 0, true, true, true));
		}
	}

	static List<LivingEntity> hostilesNear(ServerPlayer wearer) {
		Vec3 center = wearer.position();
		return wearer.level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(RADIUS),
			e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(center) <= RADIUS * RADIUS);
	}

	private static void footsteps(List<ServerPlayer> wearers) {
		// A mob walks once however many wearers hear it, so steps are counted per mob.
		Map<LivingEntity, List<ServerPlayer>> listeners = new HashMap<>();
		for (ServerPlayer wearer : wearers) {
			for (LivingEntity mob : hostilesNear(wearer)) {
				listeners.computeIfAbsent(mob, m -> new ArrayList<>()).add(wearer);
			}
		}
		Set<UUID> seen = new HashSet<>();
		listeners.forEach((mob, hearers) -> {
			seen.add(mob.getUUID());
			if (tookStep(mob)) {
				playStep(mob, hearers);
			}
		});
		STEPS.keySet().retainAll(seen);
	}

	private static boolean tookStep(LivingEntity mob) {
		Vec3 now = mob.position();
		ServerLevel level = (ServerLevel) mob.level();
		StepState state = STEPS.get(mob.getUUID());
		if (state == null || state.level != level) {
			STEPS.put(mob.getUUID(), new StepState(now, level));
			return false;
		}
		double moved = Math.hypot(now.x - state.last.x, now.z - state.last.z);
		state.last = now;
		if (moved > MAX_STEP_MOVE || !mob.onGround() || mob.isSilent()) {
			return false;
		}
		state.walked += moved;
		if (state.walked < STEP_DISTANCE) {
			return false;
		}
		state.walked %= STEP_DISTANCE;
		return true;
	}

	private static void playStep(LivingEntity mob, List<ServerPlayer> wearers) {
		Vec3 mobAt = mob.position();
		SoundEvent sound = STEP_SOUNDS.get(mob.getType());
		float pitch = 1.0F;
		if (sound == null) {
			BlockPos below = BlockPos.containing(mobAt.x, mobAt.y - 0.2, mobAt.z);
			BlockState under = mob.level().getBlockState(below);
			if (under.isAir()) {
				under = mob.level().getBlockState(mob.blockPosition());
			}
			SoundType type = under.getSoundType();
			sound = type.getStepSound();
			pitch = type.getPitch();
		}
		Holder<SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
		boolean creeper = mob instanceof Creeper;
		float near = creeper ? CREEPER_STEP_VOLUME_NEAR : STEP_VOLUME_NEAR;
		float far = creeper ? CREEPER_STEP_VOLUME_FAR : STEP_VOLUME_FAR;
		for (ServerPlayer wearer : wearers) {
			Vec3 ear = wearer.getEyePosition();
			Vec3 toMob = mobAt.subtract(ear);
			double distance = toMob.length();
			if (distance > RADIUS) {
				continue;
			}
			Vec3 at = distance < 0.01 ? ear : ear.add(toMob.scale(Math.min(distance, SOUND_OFFSET) / distance));
			float volume = (float) (near + (far - near) * (distance / RADIUS));
			wearer.connection.send(new ClientboundSoundPacket(holder, SoundSource.HOSTILE, at.x, at.y, at.z, volume, pitch, wearer.getRandom().nextLong()));
		}
	}
}
