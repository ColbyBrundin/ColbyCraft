package com.colbycraft.mixin;

import com.colbycraft.world.SleepStreak;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelSleepMixin {
	/** The night is being skipped by sleep: the streak, the storm roll and Gambling Addiction, before anyone wakes. */
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;wakeUpAllPlayers()V"))
	private void colbycraft$nightSkipped(BooleanSupplier haveTime, CallbackInfo ci) {
		SleepStreak.onNightSkipped((ServerLevel) (Object) this);
	}
}
