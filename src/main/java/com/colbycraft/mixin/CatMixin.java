package com.colbycraft.mixin;

import com.colbycraft.mobs.PetRules;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.feline.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cats have twice vanilla's max health: 20. */
@Mixin(Cat.class)
public abstract class CatMixin {
	@Inject(method = "createAttributes", at = @At("RETURN"))
	private static void colbycraft$health(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
		cir.getReturnValue().add(Attributes.MAX_HEALTH, PetRules.CAT_MAX_HEALTH);
	}
}
