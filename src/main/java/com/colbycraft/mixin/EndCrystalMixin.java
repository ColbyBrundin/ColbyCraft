package com.colbycraft.mixin;

import com.colbycraft.world.DragonFight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndCrystal.class)
public abstract class EndCrystalMixin {
	@Inject(method = "onDestroyedBy", at = @At("HEAD"))
	private void colbycraft$angerEnderman(ServerLevel level, DamageSource source, CallbackInfo ci) {
		DragonFight.onCrystalDestroyed(level, source);
	}
}
