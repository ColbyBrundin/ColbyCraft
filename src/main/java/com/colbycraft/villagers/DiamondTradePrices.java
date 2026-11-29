package com.colbycraft.villagers;

import java.util.Optional;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Any villager trade selling a diamond sword, spear, pickaxe, axe, shovel, hoe,
 * helmet, chestplate, leggings or boots costs double: every ingredient's count
 * is doubled (emeralds, and diamonds where asked), capped at 64. Enchanted ones
 * included. It's the base price that doubles, so discounts and demand still
 * apply on top. New trades are doubled as the villager unlocks them.
 */
public final class DiamondTradePrices {
	private DiamondTradePrices() {
	}

	public static final int MULTIPLIER = 2;
	public static final int MAX_PRICE = 64;
	static final Set<Item> DIAMOND_GEAR = Set.of(Items.DIAMOND_SWORD, Items.DIAMOND_SPEAR, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE,
		Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);

	/** Doubles every diamond-gear offer from {@code firstNew} on. */
	public static void doubleNew(MerchantOffers offers, int firstNew) {
		for (int i = firstNew; i < offers.size(); i++) {
			MerchantOffer o = offers.get(i);
			if (DIAMOND_GEAR.contains(o.getResult().getItem())) {
				offers.set(i, doubled(o));
			}
		}
	}

	public static MerchantOffer doubled(MerchantOffer o) {
		return new MerchantOffer(doubled(o.getItemCostA()), o.getItemCostB().map(DiamondTradePrices::doubled), o.getResult().copy(),
			o.getUses(), o.getMaxUses(), o.getXp(), o.getPriceMultiplier(), o.getDemand());
	}

	private static ItemCost doubled(ItemCost cost) {
		int count = Math.min(MAX_PRICE, cost.count() * MULTIPLIER);
		return new ItemCost(cost.item(), count, cost.components());
	}

	static Optional<ItemCost> unused() {
		return Optional.empty();
	}
}
