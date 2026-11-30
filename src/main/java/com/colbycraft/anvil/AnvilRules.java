package com.colbycraft.anvil;

import com.colbycraft.ModComponents;
import com.colbycraft.items.ModItems;
import com.colbycraft.items.Ruby;
import com.colbycraft.mixin.AnvilMenuAccessor;
import com.colbycraft.mixin.ItemCombinerMenuAccessor;
import com.colbycraft.progression.Advancements;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Anvil changes:
 * <ul>
 * <li><b>Block repairs:</b> iron, gold, diamond and ruby gear is repaired by a block of
 *     its material (75% each, at most 2) instead of ingots, which no longer
 *     work. Netherite gear takes a Netherite Ingot on the same terms. A trident
 *     takes a Heart of the Sea, and the Warden Helmet an Echo Shard, 75% each.</li>
 * <li>One Phantom Membrane fully repairs an Elytra.</li>
 * <li><b>Two penalties:</b> every material repair charges and raises a repair
 *     penalty of its own, stored on the item (colbycraft:repair_penalty). It
 *     costs the penalty plus 1 level per unit, and grows n to ceil(1.5n + 1).
 *     Combining (books, or two items) uses only vanilla's repair_cost, raised
 *     n to 2n+1 as in vanilla. A combined item keeps the higher of each
 *     penalty. Vanilla's own 25%-per-unit repairs (copper, leather, shields,
 *     the mace, ...) are priced on the repair penalty too.</li>
 * <li>"Too Expensive!" (40+ levels) still applies, except in Creative.</li>
 * <li><b>Free renaming:</b> a rename on its own costs 0 levels. Alongside
 *     combining, it no longer adds its 1 level.</li>
 * </ul>
 */
public final class AnvilRules {
	private AnvilRules() {
	}

	public static final double REPAIR_FRACTION_PER_UNIT = 0.75;
	public static final double PENALTY_GROWTH = 1.5;
	public static final int TOO_EXPENSIVE = 40;

	private static final Map<Item, Item> VANILLA_INGOT = new HashMap<>();
	private static final Map<Item, Item> REPAIR_MATERIAL = new HashMap<>();

	static {
		tier(Items.IRON_INGOT, Items.IRON_BLOCK, Items.IRON_SWORD, Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE,
			Items.IRON_SPEAR, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
		tier(Items.GOLD_INGOT, Items.GOLD_BLOCK, Items.GOLDEN_SWORD, Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE,
			Items.GOLDEN_SPEAR, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS);
		tier(Items.DIAMOND, Items.DIAMOND_BLOCK, Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE,
			Items.DIAMOND_SPEAR, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
		tier(Ruby.GEM, Ruby.BLOCK_ITEM, Ruby.SWORD, Ruby.PICKAXE, Ruby.AXE, Ruby.SHOVEL, Ruby.HOE, Ruby.SPEAR,
			Ruby.HELMET, Ruby.CHESTPLATE, Ruby.LEGGINGS, Ruby.BOOTS);
		tier(Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL,
			Items.NETHERITE_HOE, Items.NETHERITE_SPEAR, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);
		REPAIR_MATERIAL.put(Items.TRIDENT, Items.HEART_OF_THE_SEA);
	}

	private static void tier(Item ingot, Item material, Item... items) {
		for (Item item : items) {
			VANILLA_INGOT.put(item, ingot);
			REPAIR_MATERIAL.put(item, material);
		}
	}

	/** The repair material for an item, or null for vanilla's own repair rules. */
	public static Item repairMaterial(Item item) {
		if (item == ModItems.WARDEN_HELMET) {
			return Items.ECHO_SHARD;
		}
		return REPAIR_MATERIAL.get(item);
	}

	public static int repairPenalty(ItemStack stack) {
		return stack.getOrDefault(ModComponents.REPAIR_PENALTY, 0);
	}

	public static int increasedPenalty(int prior) {
		return (int) Math.min(Integer.MAX_VALUE, (long) Math.ceil(prior * PENALTY_GROWTH) + 1);
	}

	/** Runs after vanilla's createResult and reshapes its result and cost. */
	public static void afterCreateResult(AnvilMenu menu) {
		ItemCombinerMenuAccessor combiner = (ItemCombinerMenuAccessor) menu;
		AnvilMenuAccessor anvil = (AnvilMenuAccessor) menu;
		Container inputs = combiner.colbycraft$inputSlots();
		ItemStack base = inputs.getItem(0);
		ItemStack material = inputs.getItem(1);
		Player player = combiner.colbycraft$player();
		if (base.isEmpty()) {
			return;
		}

		freeRename(menu, base);

		if (material.isEmpty()) {
			return;
		}
		if (base.is(Items.ELYTRA) && material.is(Items.PHANTOM_MEMBRANE)) {
			if (base.getDamageValue() > 0) {
				repairWithMaterial(menu, base, 1, 0, player);
			}
			return;
		}
		Item repairMaterial = repairMaterial(base.getItem());
		if (repairMaterial != null) {
			Item ingot = VANILLA_INGOT.get(base.getItem());
			if (!material.is(repairMaterial) && ingot != null && material.is(ingot)) {
				// Ingots no longer repair this tier.
				setResult(menu, ItemStack.EMPTY, 0);
				return;
			}
			if (material.is(repairMaterial)) {
				repairPerUnit(menu, base, material, (int) Math.ceil(base.getMaxDamage() * REPAIR_FRACTION_PER_UNIT), player);
				return;
			}
		} else if (base.isDamageableItem() && base.isValidRepairItem(material)) {
			repairPerUnit(menu, base, material, base.getMaxDamage() / 4, player);
			return;
		}
		combine(menu, base, material);
	}

	private static void freeRename(AnvilMenu menu, ItemStack base) {
		ItemStack result = result(menu);
		if (result.isEmpty()) {
			return;
		}
		if (Objects.equals(base.get(DataComponents.CUSTOM_NAME), result.get(DataComponents.CUSTOM_NAME))) {
			return;
		}
		DataSlotView cost = new DataSlotView(menu);
		if (sameExceptNameAndPenalty(base, result)) {
			result.set(DataComponents.REPAIR_COST, base.getOrDefault(DataComponents.REPAIR_COST, 0));
			cost.set(0);
		} else if (cost.get() > 1) {
			cost.set(cost.get() - 1);
		}
	}

	private static boolean sameExceptNameAndPenalty(ItemStack base, ItemStack result) {
		ItemStack a = base.copy(), b = result.copy();
		a.remove(DataComponents.CUSTOM_NAME);
		b.remove(DataComponents.CUSTOM_NAME);
		a.remove(DataComponents.REPAIR_COST);
		b.remove(DataComponents.REPAIR_COST);
		return ItemStack.isSameItemSameComponents(a, b) && a.getCount() == b.getCount();
	}

	/** True while the result on offer is a rename and nothing else, which costs no levels. */
	public static boolean isFreeRename(AnvilMenu menu) {
		ItemCombinerMenuAccessor combiner = (ItemCombinerMenuAccessor) menu;
		ItemStack base = combiner.colbycraft$inputSlots().getItem(0);
		ItemStack result = result(menu);
		return !base.isEmpty() && !result.isEmpty()
			&& !Objects.equals(base.get(DataComponents.CUSTOM_NAME), result.get(DataComponents.CUSTOM_NAME))
			&& sameExceptNameAndPenalty(base, result);
	}

	private static void repairPerUnit(AnvilMenu menu, ItemStack base, ItemStack material, int perUnit, Player player) {
		int damage = base.getDamageValue();
		if (damage <= 0 || perUnit <= 0) {
			return;
		}
		int units = Math.min(material.getCount(), (int) Math.ceil((double) damage / perUnit));
		repairWithMaterial(menu, base, units, Math.max(0, damage - units * perUnit), player);
	}

	private static void repairWithMaterial(AnvilMenu menu, ItemStack base, int units, int newDamage, Player player) {
		if (units <= 0) {
			return;
		}
		int prior = repairPenalty(base);
		int levelCost = prior + units;
		if (levelCost >= TOO_EXPENSIVE && !player.hasInfiniteMaterials()) {
			setResult(menu, ItemStack.EMPTY, 0);
			return;
		}
		ItemStack result = result(menu);
		if (result.isEmpty() || !result.is(base.getItem())) {
			// Vanilla offered nothing (blocks aren't vanilla repair items), so start from the base.
			// As in the plugin, a new name typed alongside is not applied.
			result = base.copy();
		}
		result.setDamageValue(newDamage);
		result.set(DataComponents.REPAIR_COST, base.getOrDefault(DataComponents.REPAIR_COST, 0));
		result.set(ModComponents.REPAIR_PENALTY, increasedPenalty(prior));
		((AnvilMenuAccessor) menu).colbycraft$setRepairItemCountCost(units);
		setResult(menu, result, levelCost);
	}

	private static void combine(AnvilMenu menu, ItemStack base, ItemStack addition) {
		ItemStack result = result(menu);
		if (result.isEmpty()) {
			return;
		}
		if (!addition.is(base.getItem()) && !addition.is(Items.ENCHANTED_BOOK)) {
			return;
		}
		int combining = Math.max(base.getOrDefault(DataComponents.REPAIR_COST, 0), addition.getOrDefault(DataComponents.REPAIR_COST, 0));
		result.set(DataComponents.REPAIR_COST, (int) Math.min(Integer.MAX_VALUE, 2L * combining + 1));
		int penalty = Math.max(repairPenalty(base), repairPenalty(addition));
		if (penalty > 0) {
			result.set(ModComponents.REPAIR_PENALTY, penalty);
		} else {
			result.remove(ModComponents.REPAIR_PENALTY);
		}
	}

	private static ItemStack result(AnvilMenu menu) {
		return ((ItemCombinerMenuAccessor) menu).colbycraft$resultSlots().getItem(0);
	}

	private static void setResult(AnvilMenu menu, ItemStack result, int cost) {
		((ItemCombinerMenuAccessor) menu).colbycraft$resultSlots().setItem(0, result);
		new DataSlotView(menu).set(cost);
		menu.broadcastChanges();
	}

	/** Awards "Oh Neptune" once a trident repaired with a Heart of the Sea is taken. */
	public static void onTake(AnvilMenu menu, Player player, ItemStack base, ItemStack material, int unitsUsed) {
		if (player instanceof ServerPlayer sp && base.is(Items.TRIDENT) && material.is(Items.HEART_OF_THE_SEA) && unitsUsed > 0) {
			Advancements.award(sp, "oh_neptune");
		}
	}

	private record DataSlotView(AnvilMenu menu) {
		int get() {
			return ((AnvilMenuAccessor) menu).colbycraft$cost().get();
		}

		void set(int value) {
			((AnvilMenuAccessor) menu).colbycraft$cost().set(value);
		}
	}
}
