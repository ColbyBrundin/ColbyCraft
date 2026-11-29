package com.colbycraft.mixin;

import com.colbycraft.world.AnimalRules;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bred baby villagers grow up 3x slower too, as with Bukkit's breed event, which covers villagers. */
@Mixin(VillagerMakeLove.class)
public abstract class VillagerBreedingMixin {
	@Inject(method = "breed", at = @At("RETURN"))
	private void colbycraft$slowerGrowth(ServerLevel level, Villager source, Villager target, CallbackInfoReturnable<Optional<Villager>> cir) {
		cir.getReturnValue().ifPresent(AnimalRules::slowBredGrowth);
	}
}
