package com.colbycraft.mixin;

import com.colbycraft.mobs.MobHooks;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobMixin {
	/** The equivalent of Bukkit's EntityTargetLivingEntityEvent: features may refuse or react to a new target. */
	@Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
	private void colbycraft$onSetTarget(@Nullable LivingEntity target, CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		if (!MobHooks.allowTarget(self, target)) {
			ci.cancel();
			return;
		}
		MobHooks.onTargetChanging(self, self.getTarget(), target);
	}

	/** Natural spawn gating: the creeper spawn roll and pods, and the hostile pod cooldown. */
	@Inject(method = "checkSpawnRules", at = @At("RETURN"), cancellable = true)
	private void colbycraft$naturalSpawnRules(LevelAccessor level, EntitySpawnReason reason, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && reason == EntitySpawnReason.NATURAL && !MobHooks.allowNaturalSpawn((Mob) (Object) this, level)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void colbycraft$afterFinalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
		@Nullable SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		MobHooks.afterFinalizeSpawn((Mob) (Object) this, level, reason);
	}
}
