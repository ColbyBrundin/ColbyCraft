package com.colbycraft.mobs;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;

/** Hands the shared Mob hooks (see MobMixin) to each feature. */
public final class MobHooks {
	private MobHooks() {
	}

	public static boolean allowTarget(Mob mob, LivingEntity target) {
		if (mob instanceof Creeper creeper && !CreeperBrain.allowTarget(creeper, target)) {
			return false;
		}
		if (mob.getType() == EntityTypes.SKELETON && !SkeletonRules.allowTarget(mob, target)) {
			return false;
		}
		return true;
	}

	public static void onTargetChanging(Mob mob, LivingEntity from, LivingEntity to) {
		if (mob.getType() == EntityTypes.SKELETON) {
			SkeletonRules.onTargetChanging(mob, from, to);
		}
		if (mob instanceof Enderman enderman) {
			EndermanRules.onTargetChanging(enderman, from, to);
		}
	}

	public static boolean allowNaturalSpawn(Mob mob, LevelAccessor level) {
		if (mob instanceof Creeper creeper && !CreeperRules.allowNaturalSpawn(creeper, level, mob.getRandom())) {
			return false;
		}
		if (mob instanceof Enemy && !PodSpawnCooldown.allow(mob)) {
			return false;
		}
		return true;
	}

	public static void afterFinalizeSpawn(Mob mob, ServerLevelAccessor level, EntitySpawnReason reason) {
		if (mob instanceof AbstractHorse horse) {
			PetRules.onHorseSpawn(horse, reason);
		}
		if (reason != EntitySpawnReason.NATURAL) {
			return;
		}
		if (mob instanceof Enemy) {
			PodSpawnCooldown.record(mob);
		}
		if (mob.getType() == EntityTypes.ZOMBIE && level instanceof ServerLevel serverLevel) {
			// One bonus zombie per natural zombie spawn, roughly doubling pack density.
			// Its spawn reason isn't NATURAL, so it isn't doubled again.
			Zombie extra = EntityTypes.ZOMBIE.create(serverLevel, EntitySpawnReason.EVENT);
			if (extra != null) {
				extra.snapTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0.0F);
				extra.finalizeSpawn(serverLevel, serverLevel.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.EVENT, null);
				serverLevel.addFreshEntityWithPassengers(extra);
			}
		}
	}
}
