package com.colbycraft.mixin;

import com.colbycraft.world.ConcretePowder;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Unique
	private int colbycraft$ticksInWater;

	@Inject(method = "tick", at = @At("TAIL"))
	private void colbycraft$concretePowder(CallbackInfo ci) {
		ItemEntity self = (ItemEntity) (Object) this;
		if (self.level().isClientSide() || self.isRemoved()) {
			return;
		}
		this.colbycraft$ticksInWater = ConcretePowder.tick(self, this.colbycraft$ticksInWater);
	}
}
