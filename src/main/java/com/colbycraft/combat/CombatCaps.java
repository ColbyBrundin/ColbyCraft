package com.colbycraft.combat;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Caps on runaway melee damage. Each is applied to the hit's raw damage, before
 * armor:
 * <ul>
 * <li>Mace: 40. The smash bonus from falling otherwise has no ceiling.</li>
 * <li>Spear: the charge bonus is capped at 5x the hit without it, which is the
 *     player's attack damage plus Sharpness.</li>
 * </ul>
 */
public final class CombatCaps {
	private CombatCaps() {
	}

	public static final float MACE_CAP = 40.0F;
	public static final double SPEAR_CAP_MULTIPLIER = 5.0;

	static float apply(LivingEntity victim, DamageSource source, float damage) {
		if (!(source.getDirectEntity() instanceof Player player) || source.getEntity() != player) {
			return damage;
		}
		ItemStack weapon = player.getMainHandItem();
		if (weapon.is(Items.MACE) && damage > MACE_CAP) {
			return MACE_CAP;
		}
		if (weapon.is(ItemTags.SPEARS)) {
			double cap = spearReferenceDamage(player, weapon) * SPEAR_CAP_MULTIPLIER;
			if (damage > cap) {
				return (float) cap;
			}
		}
		return damage;
	}

	/** The hit a spear would deal without its charge bonus: attack damage plus Sharpness (0.5 per level + 0.5). */
	public static double spearReferenceDamage(Player player, ItemStack weapon) {
		double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		int sharpness = EnchantmentHelper.getItemEnchantmentLevel(
			player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), weapon);
		return base + (sharpness > 0 ? 0.5 * sharpness + 0.5 : 0.0);
	}
}
