package com.colbycraft.mixin;

import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The dragon gets the same x1.5 XP: 18,000 the first time, 750 after. */
@Mixin(EnderDragon.class)
public abstract class EnderDragonXpMixin {
	@ModifyConstant(method = "tickDeath", constant = @Constant(intValue = 500))
	private int colbycraft$laterDragonXp(int xp) {
		return xp * 3 / 2;
	}

	@ModifyConstant(method = "tickDeath", constant = @Constant(intValue = 12000))
	private int colbycraft$firstDragonXp(int xp) {
		return xp * 3 / 2;
	}
}
