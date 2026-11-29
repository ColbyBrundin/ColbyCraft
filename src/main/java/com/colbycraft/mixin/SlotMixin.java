package com.colbycraft.mixin;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shulker boxes can't be put into an ender chest by any route: clicking,
 * shift-clicking, number keys, the off-hand key or dragging all ask the slot
 * first. Ones already inside can still be taken out.
 */
@Mixin(Slot.class)
public abstract class SlotMixin {
	@Shadow
	@Final
	public Container container;

	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void colbycraft$noShulkersInEnderChest(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (this.container instanceof PlayerEnderChestContainer && stack.is(ItemTags.SHULKER_BOXES)) {
			cir.setReturnValue(false);
		}
	}
}
