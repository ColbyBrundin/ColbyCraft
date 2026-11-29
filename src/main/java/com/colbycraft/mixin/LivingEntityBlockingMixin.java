package com.colbycraft.mixin;

import com.colbycraft.combat.ShieldBreak;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityBlockingMixin {
	@WrapOperation(method = "hurtServer", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/LivingEntity;applyItemBlocking(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
	private float colbycraft$shieldBreak(LivingEntity self, ServerLevel level, DamageSource source, float damage, Operation<Float> original) {
		ItemStack inUse = self.getUseItem().copy();
		float blocked = original.call(self, level, source, damage);
		ShieldBreak.afterBlocking(self, level, damage, blocked, self.getUseItem().isEmpty() ? inUse : self.getUseItem());
		return blocked;
	}
}
