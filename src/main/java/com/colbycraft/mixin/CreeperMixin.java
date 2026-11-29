package com.colbycraft.mixin;

import com.colbycraft.mobs.CreeperBrain;
import com.colbycraft.mobs.CreeperRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Creeper.class)
public abstract class CreeperMixin {
	@Inject(method = "createAttributes", at = @At("RETURN"))
	private static void colbycraft$attributes(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
		CreeperRules.addAttributes(cir.getReturnValue());
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void colbycraft$explosionRadius(EntityType<? extends Creeper> type, Level level, CallbackInfo ci) {
		((CreeperAccessor) this).colbycraft$setExplosionRadius(CreeperRules.EXPLOSION_RADIUS);
	}

	/** Flint and steel can't light a creeper that someone is watching. */
	@Inject(method = "ignite", at = @At("HEAD"), cancellable = true)
	private void colbycraft$blockWatchedIgnite(CallbackInfo ci) {
		Creeper self = (Creeper) (Object) this;
		if (!self.level().isClientSide() && !self.isPowered() && CreeperBrain.isCurrentlyWatched(self)) {
			ci.cancel();
		}
	}
}
