package com.colbycraft.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spiders move 1.5x as fast (0.3 to 0.45). Cave spiders, a separate type, are unchanged. */
@Mixin(Spider.class)
public abstract class SpiderMixin {
	private static final double SPEED_MULTIPLIER = 1.5;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void colbycraft$faster(EntityType<? extends Spider> type, Level level, CallbackInfo ci) {
		if (type == EntityTypes.SPIDER) {
			AttributeInstance speed = ((Spider) (Object) this).getAttribute(Attributes.MOVEMENT_SPEED);
			speed.setBaseValue(speed.getBaseValue() * SPEED_MULTIPLIER);
		}
	}
}
