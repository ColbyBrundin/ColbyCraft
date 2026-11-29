package com.colbycraft.mixin;

import com.colbycraft.anvil.AnvilRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
	@Inject(method = "createResult", at = @At("RETURN"))
	private void colbycraft$reshapeResult(CallbackInfo ci) {
		AnvilRules.afterCreateResult((AnvilMenu) (Object) this);
	}

	/** Vanilla won't hand over a result that costs 0 levels. A free rename should be takeable. */
	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void colbycraft$freeRename(Player player, boolean hasItem, CallbackInfoReturnable<Boolean> cir) {
		AnvilMenu self = (AnvilMenu) (Object) this;
		if (((AnvilMenuAccessor) self).colbycraft$cost().get() == 0 && AnvilRules.isFreeRename(self)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "onTake", at = @At("HEAD"))
	private void colbycraft$onTake(Player player, ItemStack carried, CallbackInfo ci) {
		AnvilMenu self = (AnvilMenu) (Object) this;
		var inputs = ((ItemCombinerMenuAccessor) self).colbycraft$inputSlots();
		AnvilRules.onTake(self, player, inputs.getItem(0).copy(), inputs.getItem(1).copy(),
			((AnvilMenuAccessor) self).colbycraft$getRepairItemCountCost());
	}
}
