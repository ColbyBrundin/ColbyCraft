package com.colbycraft.mixin;

import com.colbycraft.mobs.PetRules;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tamed wolves: 100 max health (vanilla 40) and 1.5x attack damage. */
@Mixin(Wolf.class)
public abstract class WolfMixin {
	@ModifyConstant(method = "applyTamingSideEffects", constant = @Constant(doubleValue = 40.0))
	private double colbycraft$tamedMaxHealth(double value) {
		return PetRules.TAMED_WOLF_MAX_HEALTH;
	}

	@ModifyConstant(method = "applyTamingSideEffects", constant = @Constant(floatValue = 40.0F))
	private float colbycraft$tamedHealth(float value) {
		return (float) PetRules.TAMED_WOLF_MAX_HEALTH;
	}

	@Inject(method = "applyTamingSideEffects", at = @At("TAIL"))
	private void colbycraft$tamedAttack(CallbackInfo ci) {
		Wolf self = (Wolf) (Object) this;
		self.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(self.isTame() ? PetRules.TAMED_WOLF_ATTACK : PetRules.WILD_WOLF_ATTACK);
	}
}
