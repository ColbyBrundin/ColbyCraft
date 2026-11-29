package com.colbycraft.combat;

import com.colbycraft.util.Scheduler;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;

/**
 * A blocked hit worth more than 12 knocks the shield down the way an axe does.
 * The hit is still blocked, then the shield goes on a 5-second cooldown with
 * the shield-break sound. "Worth" is the hit before the shield took any of it.
 */
public final class ShieldBreak {
	private ShieldBreak() {
	}

	public static final float THRESHOLD = 12.0F;
	public static final float DISABLE_SECONDS = 5.0F;

	/** Called after vanilla's own blocking step with what the hit was worth and what the shield took. */
	public static void afterBlocking(LivingEntity entity, ServerLevel level, float originalDamage, float blocked, ItemStack shield) {
		if (!(entity instanceof Player player) || blocked <= 0.0F || originalDamage <= THRESHOLD) {
			return;
		}
		BlocksAttacks blocks = shield.get(DataComponents.BLOCKS_ATTACKS);
		if (blocks == null) {
			return;
		}
		Scheduler.later(1, () -> {
			if (!player.isAlive() || player.getCooldowns().isOnCooldown(shield)) {
				return;
			}
			blocks.disable(level, player, DISABLE_SECONDS, shield);
		});
	}
}
