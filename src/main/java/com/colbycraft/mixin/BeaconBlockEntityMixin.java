package com.colbycraft.mixin;

import com.colbycraft.world.BeaconRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BeaconBlockEntity.class)
public abstract class BeaconBlockEntityMixin {
	@Inject(method = "applyEffects", at = @At("HEAD"), cancellable = true)
	private static void colbycraft$applyEffects(Level level, BlockPos pos, int levels, @Nullable Holder<MobEffect> primary,
		@Nullable Holder<MobEffect> secondary, CallbackInfo ci) {
		BeaconRules.applyEffects(level, pos, levels, primary, secondary);
		ci.cancel();
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private static void colbycraft$holdChunk(Level level, BlockPos pos, BlockState state, BeaconBlockEntity entity, CallbackInfo ci) {
		if (level instanceof ServerLevel serverLevel && level.getGameTime() % 80L == 0L) {
			BeaconBlockEntityAccessor acc = (BeaconBlockEntityAccessor) entity;
			BeaconRules.updateHold(serverLevel, pos, acc.colbycraft$levels() > 0 && !acc.colbycraft$beamSections().isEmpty());
		}
	}

	@Inject(method = "setRemoved", at = @At("HEAD"))
	private void colbycraft$releaseChunk(CallbackInfo ci) {
		BeaconBlockEntity self = (BeaconBlockEntity) (Object) this;
		if (self.getLevel() instanceof ServerLevel serverLevel) {
			BeaconRules.onRemoved(serverLevel, self.getBlockPos());
		}
	}
}
