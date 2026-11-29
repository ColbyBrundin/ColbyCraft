package com.colbycraft.mixin;

import com.colbycraft.world.Lightning;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class ServerLevelLightningMixin {
	/** Once per ticking chunk per tick: the extra lightning roll. */
	@Inject(method = "tickChunk", at = @At("HEAD"))
	private void colbycraft$extraLightning(LevelChunk chunk, int tickSpeed, CallbackInfo ci) {
		Lightning.extraRoll((ServerLevel) (Object) this, chunk);
	}
}
