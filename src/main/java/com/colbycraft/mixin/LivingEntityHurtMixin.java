package com.colbycraft.mixin;

import com.colbycraft.combat.DamageHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {
	/**
	 * Changes incoming damage before shields, armor or anything else see it.
	 * This is the hit's base damage, after difficulty scaling for players, which
	 * is what Bukkit's EntityDamageEvent called BASE.
	 */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float colbycraft$modifyIncoming(float damage, ServerLevel level, DamageSource source) {
		return DamageHooks.modifyIncoming((LivingEntity) (Object) this, level, source, damage);
	}
}
