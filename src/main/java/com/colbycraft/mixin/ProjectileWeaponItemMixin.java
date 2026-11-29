package com.colbycraft.mixin;

import com.colbycraft.combat.DeepQuiver;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileWeaponItem.class)
public abstract class ProjectileWeaponItemMixin {
	/** No arrow fired from a Deep Quiver bow or crossbow can be picked back up, as with Infinity. */
	@Inject(method = "createProjectile", at = @At("RETURN"))
	private void colbycraft$deepQuiverNoPickup(Level level, LivingEntity shooter, ItemStack weapon, ItemStack projectile, boolean isCrit,
		CallbackInfoReturnable<Projectile> cir) {
		if (cir.getReturnValue() instanceof AbstractArrow arrow && arrow.pickup == AbstractArrow.Pickup.ALLOWED && DeepQuiver.has(level, weapon)) {
			arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
		}
	}
}
