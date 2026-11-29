package com.colbycraft.mixin;

import net.minecraft.world.level.block.BedBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A bed used outside the Overworld explodes at power 1 (a ghast fireball), with no fire, instead of 5. */
@Mixin(BedBlock.class)
public abstract class BedExplosionMixin {
	@ModifyArg(method = "destroyOnUse", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;Lnet/minecraft/world/phys/Vec3;FZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
		index = 4, require = 1)
	private float colbycraft$power(float power) {
		return com.colbycraft.world.WorldRules.BAD_RESPAWN_EXPLOSION_POWER;
	}

	@ModifyArg(method = "destroyOnUse", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;Lnet/minecraft/world/phys/Vec3;FZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
		index = 5, require = 1)
	private boolean colbycraft$noFire(boolean fire) {
		return false;
	}
}
