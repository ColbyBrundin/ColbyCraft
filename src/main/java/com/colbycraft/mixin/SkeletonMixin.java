package com.colbycraft.mixin;

import com.colbycraft.mobs.SkeletonRules;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Skeleton.class)
public abstract class SkeletonMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void colbycraft$init(EntityType<? extends Skeleton> type, Level level, CallbackInfo ci) {
		Skeleton self = (Skeleton) (Object) this;
		self.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(SkeletonRules.VIEW_RANGE);
		if (!level.isClientSide()) {
			((MobAccessor) self).colbycraft$goalSelector().addGoal(0, new SkeletonRules.ThrottleGoal(self));
		}
	}
}
