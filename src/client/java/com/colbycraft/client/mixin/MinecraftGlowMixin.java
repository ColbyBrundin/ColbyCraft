package com.colbycraft.client.mixin;

import com.colbycraft.client.WardenGlowClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Draws the Warden Helmet's glow outline on the mobs the server named. */
@Mixin(Minecraft.class)
public class MinecraftGlowMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void colbycraft$wardenGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (WardenGlowClient.isGlowing(entity)) {
			cir.setReturnValue(true);
		}
	}
}
