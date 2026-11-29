package com.colbycraft.test;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public class LootTests {
	private static ItemStack tool(GameTestHelper helper, int fortune) {
		ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
		if (fortune > 0) {
			pick.enchant(TestUtil.enchantment(helper, "minecraft:fortune"), fortune);
		}
		return pick;
	}

	private static int dropCount(GameTestHelper helper, BlockState state, ItemStack tool) {
		BlockPos pos = helper.absolutePos(BlockPos.ZERO);
		return Block.getDrops(state, helper.getLevel(), pos, null, null, tool).stream().mapToInt(ItemStack::getCount).sum();
	}

	@GameTest(maxTicks = 200)
	public void oreFortuneTable(GameTestHelper helper) {
		double[][] expected = {{0.6, 0.4}, {0.4, 0.5, 0.1}, {0.2, 0.6, 0.1, 0.1}};
		int n = 40_000;
		for (int level = 1; level <= 3; level++) {
			int[] hist = new int[6];
			ItemStack tool = tool(helper, level);
			for (int i = 0; i < n; i++) {
				hist[dropCount(helper, Blocks.DIAMOND_ORE.defaultBlockState(), tool)]++;
			}
			for (int k = 1; k <= expected[level - 1].length; k++) {
				TestUtil.assertNear(helper, hist[k] / (double) n, expected[level - 1][k - 1], 0.015, "fortune " + level + " x" + k);
			}
		}
		// Copper's 2-5 base is multiplied: Fortune III averages 3.5 * 2.1.
		long sum = 0;
		ItemStack f3 = tool(helper, 3);
		for (int i = 0; i < n; i++) {
			sum += dropCount(helper, Blocks.COPPER_ORE.defaultBlockState(), f3);
		}
		TestUtil.assertNear(helper, sum / (double) n, 3.5 * 2.1, 0.1, "copper fortune III average");
		for (int i = 0; i < 200; i++) {
			helper.assertValueEqual(dropCount(helper, Blocks.LAPIS_ORE.defaultBlockState(), tool(helper, 0)), 1, "lapis base drop");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void fortuneDoesNotAffectCrops(GameTestHelper helper) {
		BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
		BlockState potato = Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
		int n = 20_000;
		ItemStack plainTool = tool(helper, 0), fortuneTool = tool(helper, 3);
		for (BlockState crop : new BlockState[]{wheat, potato}) {
			long plain = 0, fortune = 0;
			for (int i = 0; i < n; i++) {
				plain += dropCount(helper, crop, plainTool);
				fortune += dropCount(helper, crop, fortuneTool);
			}
			TestUtil.assertNear(helper, fortune / (double) n, plain / (double) n, 0.05, crop + " fortune vs plain");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void fishingBooksHalved(GameTestHelper helper) {
		LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING_TREASURE);
		LootParams params = new LootParams.Builder(helper.getLevel())
			.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
			.withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
			.create(LootContextParamSets.FISHING);
		int n = 60_000;
		int[] books = {0}, tags = {0};
		for (int i = 0; i < n; i++) {
			table.getRandomItems(params, stack -> {
				if (stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.BOOK)) books[0]++;
				if (stack.is(Items.NAME_TAG)) tags[0]++;
			});
		}
		TestUtil.assertNear(helper, books[0] / (double) n, 1.0 / 12, 0.006, "book chance");
		TestUtil.assertNear(helper, tags[0] / (double) n, 11.0 / 60, 0.008, "name tag chance");
		helper.succeed();
	}
}
