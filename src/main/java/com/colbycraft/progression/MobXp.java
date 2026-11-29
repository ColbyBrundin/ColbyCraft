package com.colbycraft.progression;

import com.colbycraft.ColbyCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Mobs drop 50% more XP. A kill with a Wisdom weapon in the killer's main hand
 * multiplies that by 1.15 / 1.30 / 1.50 at I / II / III. Amounts are rounded up
 * or down at random in proportion, so a 5-XP mob drops 7 or 8, averaging 7.5.
 * Vanilla still decides whether a mob drops XP at all.
 */
public final class MobXp {
	private MobXp() {
	}

	public static final ResourceKey<Enchantment> WISDOM = ResourceKey.create(Registries.ENCHANTMENT, ColbyCraft.id("wisdom"));
	static final int[] WISDOM_BONUS_PERCENT = {0, 15, 30, 50};

	public static int boostedAmount(ServerLevel level, Entity killer, int xp) {
		if (xp <= 0) {
			return xp;
		}
		return roundProbabilistically(boosted(xp, wisdomLevel(level, killer)), level.getRandom());
	}

	static int wisdomLevel(ServerLevel level, Entity killer) {
		if (!(killer instanceof Player player)) {
			return 0;
		}
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(WISDOM)
			.map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, player.getMainHandItem())).orElse(0);
	}

	/** xp x 1.5 x (1 + Wisdom bonus), computed exactly. */
	public static double boosted(int xp, int wisdomLevel) {
		int level = Math.clamp(wisdomLevel, 0, WISDOM_BONUS_PERCENT.length - 1);
		long numerator = (long) xp * 3 * (100 + WISDOM_BONUS_PERCENT[level]);
		return numerator / 200.0;
	}

	public static int roundProbabilistically(double xp, RandomSource random) {
		int whole = (int) Math.floor(xp);
		double fraction = xp - whole;
		return fraction > 0.0 && random.nextDouble() < fraction ? whole + 1 : whole;
	}
}
