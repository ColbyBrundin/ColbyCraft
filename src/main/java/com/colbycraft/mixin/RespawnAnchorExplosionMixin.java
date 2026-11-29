package com.colbycraft.mixin;

import net.minecraft.world.level.block.RespawnAnchorBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A respawn anchor used outside the Nether explodes at power 1 (a ghast fireball), with no fire, instead of 5. */
@Mixin(RespawnAnchorBlock.class)
public abstract class RespawnAnchorExplosionMixin {
	@ModifyArg(method = "explode", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;Lnet/minecraft/world/phys/Vec3;FZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
		index = 4, require = 1)
	private float colbycraft$power(float power) {
		return com.colbycraft.world.WorldRules.BAD_RESPAWN_EXPLOSION_POWER;
	}

	@ModifyArg(method = "explode", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;Lnet/minecraft/world/phys/Vec3;FZLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
		index = 5, require = 1)
	private boolean colbycraft$noFire(boolean fire) {
		return false;
	}
}
