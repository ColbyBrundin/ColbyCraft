package com.colbycraft.mixin;

import com.colbycraft.mobs.SkeletonRules;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonMixin {
	/** Plain skeletons fire at 4x speed, aimed straight at the target's eyes with no arc and no spread. */
	@WrapOperation(method = "performRangedAttack", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/projectile/Projectile;spawnProjectileUsingShoot(Lnet/minecraft/world/entity/projectile/Projectile;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;DDDFF)Lnet/minecraft/world/entity/projectile/Projectile;"))
	private Projectile colbycraft$skeletonShot(Projectile arrow, ServerLevel level, ItemStack stack, double x, double y, double z, float pow, float uncertainty,
		Operation<Projectile> original, @Local(argsOnly = true) LivingEntity target) {
		Mob self = (Mob) (Object) this;
		if (self.getType() != EntityTypes.SKELETON) {
			return original.call(arrow, level, stack, x, y, z, pow, uncertainty);
		}
		SkeletonRules.onShot(self);
		double dx = target.getX() - arrow.getX();
		double dy = target.getEyeY() - arrow.getY();
		double dz = target.getZ() - arrow.getZ();
		return original.call(arrow, level, stack, dx, dy, dz, SkeletonRules.SHOT_VELOCITY, 0.0F);
	}
}
