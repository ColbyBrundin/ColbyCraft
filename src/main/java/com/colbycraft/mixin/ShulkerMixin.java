package com.colbycraft.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A shulker hit by a shulker bullet still teleports, but never leaves a copy of itself behind. */
@Mixin(Shulker.class)
public abstract class ShulkerMixin {
	@Redirect(method = "hitByShulkerBullet", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean colbycraft$noDuplicate(Level level, Entity baby) {
		return false;
	}
}
