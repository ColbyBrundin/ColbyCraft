package com.colbycraft.mixin;

import com.colbycraft.progression.XpCap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMixin {
	/**
	 * The XP cap. An orb only gives what is left in the player's window, to
	 * Mending and the player together, and the rest is lost. Mending is paid
	 * first, as in vanilla, so no point is counted twice.
	 */
	@WrapOperation(method = "playerTouch", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/entity/ExperienceOrb;repairPlayerItems(Lnet/minecraft/server/level/ServerPlayer;I)I"))
	private int colbycraft$xpCap(ExperienceOrb orb, ServerPlayer player, int amount, Operation<Integer> original) {
		int usable = XpCap.allowance(player, amount);
		XpCap.record(player, amount, usable);
		return usable <= 0 ? 0 : original.call(orb, player, usable);
	}
}
