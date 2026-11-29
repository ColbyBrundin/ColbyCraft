package com.colbycraft.mixin;

import com.colbycraft.world.CropGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Natural (random-tick) growth of farmland crops. Bone meal doesn't come through here. */
@Mixin({CropBlock.class, StemBlock.class, PitcherCropBlock.class})
public abstract class CropRandomTickMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void colbycraft$cropRules(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (!CropGrowth.allowRandomGrowth(state, level, pos, random)) {
			ci.cancel();
		}
	}
}
