package com.colbycraft.combat;

import com.colbycraft.ColbyCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/**
 * Deep Quiver (bows and crossbows, I-III). The chance not to use up the arrow
 * is in its data definition. This part makes every arrow from such a weapon
 * one that can't be picked back up.
 */
public final class DeepQuiver {
	private DeepQuiver() {
	}

	public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, ColbyCraft.id("deep_quiver"));

	public static boolean has(Level level, ItemStack weapon) {
		return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(KEY)
			.map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, weapon) > 0).orElse(false);
	}
}
