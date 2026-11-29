package com.colbycraft.combat;

import com.colbycraft.mobs.SkeletonRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;

/** Every change to incoming damage, in one place, in the order they apply. */
public final class DamageHooks {
	private DamageHooks() {
	}

	public static final float DROWNED_TRIDENT_MULTIPLIER = 0.5F;

	public static float modifyIncoming(LivingEntity victim, ServerLevel level, DamageSource source, float damage) {
		Entity attacker = source.getEntity();
		Entity direct = source.getDirectEntity();

		// Skeletons hit for a flat 3/4/5 by difficulty, with arrows and in melee.
		if (attacker != null && attacker.getType() == EntityTypes.SKELETON) {
			damage = SkeletonRules.flatDamage(level.getDifficulty());
		}
		// A Drowned's thrown trident deals half. Its melee and players' tridents are unchanged.
		if (direct instanceof ThrownTrident && attacker instanceof Drowned) {
			damage *= DROWNED_TRIDENT_MULTIPLIER;
		}
		if (victim.getType() == EntityTypes.SKELETON) {
			SkeletonRules.onSkeletonHurt(victim, source);
		}
		damage = CombatCaps.apply(victim, source, damage);
		return damage;
	}
}
