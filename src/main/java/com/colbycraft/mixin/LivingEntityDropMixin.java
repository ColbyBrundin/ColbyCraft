package com.colbycraft.mixin;

import com.colbycraft.progression.DeathRules;
import com.colbycraft.progression.MobXp;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityDropMixin {
	/** Items a player drops on death get the extended lifetime: 10 minutes instead of 5. */
	@Inject(method = "createItemStackToDrop", at = @At("RETURN"))
	private void colbycraft$deathDropLifetime(ItemStack itemStack, boolean randomly, boolean thrownFromHand, CallbackInfoReturnable<ItemEntity> cir) {
		if (DeathRules.droppingDeathLoot && cir.getReturnValue() != null && (Object) this instanceof Player) {
			cir.getReturnValue().setExtendedLifetime();
		}
	}

	/** Mob XP x1.5, times Wisdom. */
	@WrapOperation(method = "dropExperience", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
	private void colbycraft$mobXp(ServerLevel level, Vec3 pos, int amount, Operation<Void> original, @Local(argsOnly = true) Entity killer) {
		if ((Object) this instanceof Player) {
			original.call(level, pos, amount);
		} else {
			original.call(level, pos, MobXp.boostedAmount(level, killer, amount));
		}
	}
}
