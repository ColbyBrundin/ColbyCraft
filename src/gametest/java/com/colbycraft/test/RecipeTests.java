package com.colbycraft.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;

public class RecipeTests {
	/** Crafts a 3x3 grid given as 9 items (null = empty). */
	public static Optional<ItemStack> craft(GameTestHelper helper, Item... grid) {
		List<ItemStack> items = new ArrayList<>();
		for (Item item : grid) {
			items.add(item == null ? ItemStack.EMPTY : new ItemStack(item));
		}
		return craftStacks(helper, items);
	}

	public static Optional<ItemStack> craftStacks(GameTestHelper helper, List<ItemStack> items) {
		CraftingInput input = CraftingInput.of(3, 3, items);
		return helper.getLevel().getServer().getRecipeManager()
			.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
			.map(r -> r.value().assemble(input));
	}

	public static void assertCrafts(GameTestHelper helper, Item result, int count, Item... grid) {
		Optional<ItemStack> out = craft(helper, grid);
		helper.assertTrue(out.isPresent(), "no recipe for " + Arrays.toString(grid));
		helper.assertValueEqual(out.get().getItem(), result, "result of " + Arrays.toString(grid));
		helper.assertValueEqual(out.get().getCount(), count, "count of " + result);
	}

	public static void assertNoCraft(GameTestHelper helper, Item... grid) {
		helper.assertTrue(craft(helper, grid).isEmpty(), "unexpected recipe for " + Arrays.toString(grid));
	}

	private static final Item D = Items.DIAMOND, B = Items.DIAMOND_BLOCK, S = Items.STICK;

	@GameTest
	public void blockGear(GameTestHelper helper) {
		// The block can go in any of the three ingot cells.
		assertCrafts(helper, Items.DIAMOND_PICKAXE, 1, B, D, D, null, S, null, null, S, null);
		assertCrafts(helper, Items.DIAMOND_PICKAXE, 1, D, B, D, null, S, null, null, S, null);
		assertCrafts(helper, Items.DIAMOND_PICKAXE, 1, D, D, B, null, S, null, null, S, null);
		assertNoCraft(helper, D, D, D, null, S, null, null, S, null);
		assertNoCraft(helper, B, B, D, null, S, null, null, S, null);
		// Armor: two blocks.
		assertCrafts(helper, Items.DIAMOND_HELMET, 1, B, D, B, D, null, D, null, null, null);
		assertNoCraft(helper, D, D, D, D, null, D, null, null, null);
		Item I = Items.IRON_INGOT, IB = Items.IRON_BLOCK;
		assertCrafts(helper, Items.IRON_CHESTPLATE, 1, IB, null, I, I, IB, I, I, I, I);
		// Enchanting table: both diamonds become blocks.
		assertCrafts(helper, Items.ENCHANTING_TABLE, 1, null, Items.BOOK, null, B, Items.OBSIDIAN, B, Items.OBSIDIAN, Items.OBSIDIAN, Items.OBSIDIAN);
		assertNoCraft(helper, null, Items.BOOK, null, D, Items.OBSIDIAN, D, Items.OBSIDIAN, Items.OBSIDIAN, Items.OBSIDIAN);
		Item P = Items.OAK_PLANKS;
		assertCrafts(helper, Items.SHIELD, 1, P, IB, P, P, P, P, null, P, null);
		helper.succeed();
	}

	@GameTest
	public void otherRecipes(GameTestHelper helper) {
		Item N = Items.NETHERITE_INGOT;
		assertCrafts(helper, Items.NETHERITE_BLOCK, 1, N, N, null, N, N, null, null, null, null);
		assertCrafts(helper, Items.NETHERITE_INGOT, 4, Items.NETHERITE_BLOCK, null, null, null, null, null, null, null, null);
		assertCrafts(helper, Items.IRON_CHAIN, 2, null, Items.IRON_NUGGET, null, null, Items.IRON_INGOT, null, null, Items.IRON_NUGGET, null);
		Item C = Items.IRON_CHAIN;
		assertCrafts(helper, Items.CHAINMAIL_HELMET, 1, C, C, C, C, null, C, null, null, null);
		Item L = Items.LEATHER, R = Items.ROTTEN_FLESH, T = Items.STRING, P = Items.SPRUCE_PLANKS;
		assertCrafts(helper, Items.LEATHER_HELMET, 1, L, R, L, T, null, T, null, null, null);
		assertCrafts(helper, Items.LEATHER_CHESTPLATE, 1, T, null, T, L, P, L, R, P, R);
		assertNoCraft(helper, L, L, L, L, null, L, null, null, null);
		Item I = Items.IRON_INGOT, G = Items.GOLD_INGOT;
		assertCrafts(helper, Items.RAIL, 32, I, null, I, I, S, I, I, null, I);
		assertCrafts(helper, Items.POWERED_RAIL, 16, G, null, G, G, S, G, G, Items.REDSTONE, G);
		Item O = Items.OAK_PLANKS;
		assertCrafts(helper, Items.OAK_TRAPDOOR, 4, O, O, O, O, O, O, null, null, null);
		assertCrafts(helper, Items.IRON_TRAPDOOR, 2, I, I, null, I, I, null, null, null, null);
		Item SH = Items.SHULKER_SHELL;
		assertCrafts(helper, Items.SHULKER_BOX, 1, SH, SH, SH, SH, Items.CHEST, SH, SH, SH, SH);
		assertCrafts(helper, Items.DYE.green(), 2, Items.DYE.yellow(), Items.DYE.blue(), null, null, null, null, null, null, null);
		Item T2 = Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE;
		assertCrafts(helper, T2, 2, L, T2, L, L, Items.COBBLESTONE, L, L, L, L);
		helper.succeed();
	}

	@GameTest
	public void netheriteUpgradeTakesBlock(GameTestHelper helper) {
		var manager = helper.getLevel().getServer().getRecipeManager();
		SmithingRecipeInput withBlock = new SmithingRecipeInput(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
			new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.NETHERITE_BLOCK));
		SmithingRecipeInput withIngot = new SmithingRecipeInput(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE),
			new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.NETHERITE_INGOT));
		helper.assertTrue(manager.getRecipeFor(RecipeType.SMITHING, withBlock, helper.getLevel()).isPresent(), "upgrade with block");
		helper.assertTrue(manager.getRecipeFor(RecipeType.SMITHING, withIngot, helper.getLevel()).isEmpty(), "upgrade with ingot");
		helper.succeed();
	}
}
