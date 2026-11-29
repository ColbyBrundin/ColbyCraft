package com.colbycraft.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Placeholder for the mace and spear damage caps, filled in with the combat features. */
public final class CombatCaps {
	private CombatCaps() {
	}

	static float apply(LivingEntity victim, DamageSource source, float damage) {
		return damage;
	}
}
