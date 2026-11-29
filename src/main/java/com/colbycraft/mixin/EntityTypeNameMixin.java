package com.colbycraft.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A charged creeper's type name is "Charged Creeper". Death messages are built
 * from it, including after-the-fact ones like "doomed to fall by" once the
 * creeper is gone. A creeper with a custom name keeps it, and hovering the name
 * still shows the creeper.
 */
@Mixin(Entity.class)
public abstract class EntityTypeNameMixin {
	@Inject(method = "getTypeName", at = @At("HEAD"), cancellable = true)
	private void colbycraft$chargedCreeperName(CallbackInfoReturnable<Component> cir) {
		if ((Object) this instanceof Creeper creeper && creeper.isPowered()) {
			cir.setReturnValue(Component.translatable("entity.colbycraft.charged_creeper"));
		}
	}
}
