package com.colbycraft.mixin;

import com.colbycraft.progression.DeathRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerDeathMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"))
	private void colbycraft$keepGear(ServerLevel level, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player && !level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
			DeathRules.keepGear(player);
			DeathRules.droppingDeathLoot = true;
		}
	}

	@Inject(method = "dropEquipment", at = @At("RETURN"))
	private void colbycraft$doneDropping(ServerLevel level, CallbackInfo ci) {
		DeathRules.droppingDeathLoot = false;
	}

	/** A dying player drops no XP orbs. Their levels are reduced on respawn instead. */
	@Inject(method = "getBaseExperienceReward", at = @At("HEAD"), cancellable = true)
	private void colbycraft$noDeathXp(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(0);
	}
}
