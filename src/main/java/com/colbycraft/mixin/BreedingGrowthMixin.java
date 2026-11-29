package com.colbycraft.mixin;

import com.colbycraft.world.AnimalRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bred babies take 3x as long to grow up (about 60 minutes instead of 20). Wild-spawned babies are unchanged. */
@Mixin(Animal.class)
public abstract class BreedingGrowthMixin {
	@Inject(method = "finalizeSpawnChildFromBreeding", at = @At("HEAD"))
	private void colbycraft$slowerGrowth(ServerLevel level, Animal partner, @Nullable AgeableMob offspring, CallbackInfo ci) {
		AnimalRules.slowBredGrowth(offspring);
	}
}
