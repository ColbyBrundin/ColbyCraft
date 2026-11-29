package com.colbycraft.mixin;

import com.colbycraft.mobs.PetRules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Pets make ambient sounds a quarter as often. Vanilla rolls for an ambient
 * sound once a tick and makes the roll likelier every tick it misses. For pets,
 * that roll and its build-up happen every 4th tick only. That is the same
 * random pattern stretched to four times as long, so sounds still come at
 * irregular moments. Getting hurt still restarts the wait.
 */
@Mixin(Mob.class)
public abstract class MobAmbientSoundMixin {
	@ModifyExpressionValue(method = "baseTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;isAlive()Z"))
	private boolean colbycraft$quieterPets(boolean alive) {
		Mob self = (Mob) (Object) this;
		return alive && (self.tickCount % PetRules.AMBIENT_SLOWDOWN == 0 || !PetRules.isQuietPet(self));
	}
}
