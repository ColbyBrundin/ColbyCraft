package com.colbycraft.mixin;

import com.colbycraft.mobs.PetRules;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractHorse.class)
public abstract class AbstractHorseMixin {
	/** Foals inherit max health on the 40-60 range instead of vanilla's 15-30. */
	@Inject(method = "setOffspringAttributes", at = @At("TAIL"))
	private void colbycraft$foalHealth(AgeableMob partner, AbstractHorse baby, CallbackInfo ci) {
		PetRules.onFoal((AbstractHorse) (Object) this, partner, baby);
	}
}
