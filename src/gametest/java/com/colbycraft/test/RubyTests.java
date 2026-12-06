package com.colbycraft.test;

import com.colbycraft.items.Ruby;
import com.colbycraft.world.BeaconRules;
import com.colbycraft.world.LimitedVeinFeature;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;

public class RubyTests {
	private static final Map<Item, Item> LIKE_IRON = Map.of(
		Ruby.SWORD, Items.IRON_SWORD, Ruby.SPEAR, Items.IRON_SPEAR, Ruby.PICKAXE, Items.IRON_PICKAXE, Ruby.AXE, Items.IRON_AXE,
		Ruby.SHOVEL, Items.IRON_SHOVEL, Ruby.HOE, Items.IRON_HOE, Ruby.HELMET, Items.IRON_HELMET, Ruby.CHESTPLATE, Items.IRON_CHESTPLATE,
		Ruby.LEGGINGS, Items.IRON_LEGGINGS, Ruby.BOOTS, Items.IRON_BOOTS);

	/** Identity, looks and repair material are meant to differ. Everything else must be exactly iron's. */
	private static final Set<DataComponentType<?>> MAY_DIFFER = Set.of(
		DataComponents.ITEM_NAME, DataComponents.ITEM_MODEL, DataComponents.REPAIRABLE, DataComponents.EQUIPPABLE);

	@GameTest
	public void everyStatMatchesIron(GameTestHelper helper) {
		LIKE_IRON.forEach((ruby, iron) -> {
			ItemStack r = new ItemStack(ruby), i = new ItemStack(iron);
			Set<DataComponentType<?>> types = new HashSet<>(i.getComponents().keySet());
			types.addAll(r.getComponents().keySet());
			types.removeAll(MAY_DIFFER);
			helper.assertTrue(types.contains(DataComponents.MAX_DAMAGE) && types.contains(DataComponents.ATTRIBUTE_MODIFIERS), "compares real stats");
			for (DataComponentType<?> type : types) {
				helper.assertTrue(Objects.equals(r.get(type), i.get(type)), ruby + " " + type + ": " + r.get(type) + " vs iron " + i.get(type));
			}
			for (Enchantment e : helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements().map(h -> h.value()).toList()) {
				helper.assertTrue(e.canEnchant(r) == e.canEnchant(i), ruby + " takes the same enchantments: " + e);
			}
		});
		helper.succeed();
	}

	@GameTest
	public void miningMatchesIronOre(GameTestHelper helper) {
		Map<Block, Block> like = Map.of(Ruby.ORE, Blocks.IRON_ORE, Ruby.DEEPSLATE_ORE, Blocks.DEEPSLATE_IRON_ORE, Ruby.BLOCK, Blocks.IRON_BLOCK);
		like.forEach((ruby, iron) -> {
			helper.assertValueEqual(ruby.defaultDestroyTime(), iron.defaultDestroyTime(), ruby + " hardness");
			helper.assertValueEqual(ruby.getExplosionResistance(), iron.getExplosionResistance(), ruby + " blast resistance");
			for (Item tool : List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.STONE_SHOVEL)) {
				helper.assertValueEqual(new ItemStack(tool).isCorrectToolForDrops(ruby.defaultBlockState()),
					new ItemStack(tool).isCorrectToolForDrops(iron.defaultBlockState()), ruby + " with " + tool);
			}
		});
		helper.assertFalse(new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(Ruby.ORE.defaultBlockState()), "wood isn't enough");
		// Drops: a ruby, itself with Silk Touch, and the mod's Fortune table.
		ItemStack pick = new ItemStack(Items.IRON_PICKAXE), silk = new ItemStack(Items.IRON_PICKAXE), fortune = new ItemStack(Items.IRON_PICKAXE);
		silk.enchant(TestUtil.enchantment(helper, "minecraft:silk_touch"), 1);
		fortune.enchant(TestUtil.enchantment(helper, "minecraft:fortune"), 3);
		for (Block ore : List.of(Ruby.ORE, Ruby.DEEPSLATE_ORE)) {
			ItemStack drop = drops(helper, ore, pick).getFirst();
			helper.assertTrue(drop.is(Ruby.GEM) && drop.getCount() == 1, ore + " drops " + drop);
			helper.assertTrue(drops(helper, ore, silk).getFirst().is(ore.asItem()), ore + " silk touch");
			long sum = 0;
			for (int i = 0; i < 20_000; i++) sum += drops(helper, ore, fortune).getFirst().getCount();
			TestUtil.assertNear(helper, sum / 20_000.0, 2.1, 0.05, ore + " Fortune III average");
		}
		helper.assertTrue(drops(helper, Ruby.BLOCK, pick).getFirst().is(Ruby.BLOCK_ITEM), "block drops itself");
		helper.succeed();
	}

	private static List<ItemStack> drops(GameTestHelper helper, Block block, ItemStack tool) {
		return Block.getDrops(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, tool);
	}

	@GameTest
	public void recipes(GameTestHelper helper) {
		Item R = Ruby.GEM, B = Ruby.BLOCK_ITEM, S = Items.STICK;
		RecipeTests.assertCrafts(helper, B, 1, R, R, R, R, R, R, R, R, R);
		RecipeTests.assertCrafts(helper, R, 9, B, null, null, null, null, null, null, null, null);
		RecipeTests.assertCrafts(helper, Ruby.PICKAXE, 1, R, B, R, null, S, null, null, S, null);
		RecipeTests.assertNoCraft(helper, R, R, R, null, S, null, null, S, null);
		RecipeTests.assertCrafts(helper, Ruby.SWORD, 1, null, R, null, null, B, null, null, S, null);
		RecipeTests.assertCrafts(helper, Ruby.AXE, 1, B, R, null, R, S, null, null, S, null);
		RecipeTests.assertCrafts(helper, Ruby.SHOVEL, 1, null, B, null, null, S, null, null, S, null);
		RecipeTests.assertCrafts(helper, Ruby.HOE, 1, B, R, null, null, S, null, null, S, null);
		RecipeTests.assertCrafts(helper, Ruby.HELMET, 1, B, R, B, R, null, R, null, null, null);
		RecipeTests.assertCrafts(helper, Ruby.CHESTPLATE, 1, B, null, R, R, B, R, R, R, R);
		RecipeTests.assertCrafts(helper, Ruby.LEGGINGS, 1, B, B, R, R, null, R, R, null, R);
		RecipeTests.assertCrafts(helper, Ruby.BOOTS, 1, B, null, R, B, null, R, null, null, null);
		var manager = helper.getLevel().getServer().getRecipeManager();
		for (String id : List.of("ruby_spear", "ruby_from_smelting_ruby_ore", "ruby_from_blasting_deepslate_ruby_ore")) {
			helper.assertTrue(manager.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse("colbycraft:" + id))).isPresent(), id);
		}
		helper.succeed();
	}

	@SuppressWarnings("removal")
	@GameTest
	public void anvilAndBeacon(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		for (boolean withBlock : new boolean[]{true, false}) {
			ItemStack worn = new ItemStack(Ruby.PICKAXE);
			worn.setDamageValue(350);
			AnvilMenu menu = new AnvilMenu(1, player.getInventory());
			menu.getSlot(0).set(worn);
			menu.getSlot(1).set(new ItemStack(withBlock ? Ruby.BLOCK_ITEM : Ruby.GEM));
			ItemStack result = menu.getSlot(2).getItem();
			if (withBlock) {
				helper.assertTrue(result.is(Ruby.PICKAXE) && result.getDamageValue() == 50, "a block restores 300 of 400: " + result);
			} else {
				helper.assertTrue(result.isEmpty(), "gems don't repair, as ingots don't");
			}
		}
		player.discard();
		for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) helper.setBlock(x, 1, z, Ruby.BLOCK);
		BeaconRules.Pyramid p = BeaconRules.scan(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 1)));
		helper.assertTrue(p.tier() == 1 && p.radius() == 13, "beacon base like iron: " + p);
		helper.succeed();
	}

	/** The real diamond features, placed in solid stone: the chart's odds, and never more than 4. */
	@GameTest(maxTicks = 200)
	public void diamondVeinSizes(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
		double[] chart = {0.06, 0.34, 0.24, 0.36};
		for (String name : List.of("small", "medium", "large", "buried")) {
			Feature feature = features.getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace("ore_diamond_" + name))).value();
			helper.assertTrue(feature instanceof LimitedVeinFeature, name + " is limited: "
				+ Feature.DIRECT_CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), feature).result().isPresent());
			int[] rolled = new int[5];
			int n = 40_000;
			for (int i = 0; i < n; i++) rolled[((LimitedVeinFeature) feature).rollSize(level.getRandom())]++;
			for (int s = 1; s <= 4; s++) TestUtil.assertNear(helper, rolled[s] / (double) n, chart[s - 1], 0.01, name + " size " + s);
		}
		LimitedVeinFeature feature = (LimitedVeinFeature) features.getOrThrow(
			ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace("ore_diamond_medium"))).value();
		BlockPos center = helper.absolutePos(new BlockPos(4, 5, 4));
		int[] hist = new int[6];
		int n = 300;
		for (int i = 0; i < n; i++) {
			fill(level, center);
			feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), center);
			int count = diamonds(level, center).size();
			helper.assertTrue(count >= 1 && count <= 4, "vein of " + count);
			hist[count]++;
		}
		for (int s = 1; s <= 4; s++) TestUtil.assertNear(helper, hist[s] / (double) n, chart[s - 1], 0.1, "placed veins of " + s);
		// Veins packed on top of each other never join into something bigger.
		for (int round = 0; round < 10; round++) {
			fill(level, center);
			for (int i = 0; i < 200; i++) {
				feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(),
					center.offset(level.getRandom().nextInt(5) - 2, level.getRandom().nextInt(5) - 2, level.getRandom().nextInt(5) - 2));
			}
			int largest = OreVeins.sizes(diamonds(level, center)).stream().mapToInt(Integer::intValue).max().orElse(0);
			helper.assertTrue(largest >= 1 && largest <= 4, "packed veins: largest is " + largest);
		}
		BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
		helper.succeed();
	}

	/** The real ruby feature: the chart's odds, and never more than 8, and nothing above Y 20. Placed well below the other tests. */
	@GameTest(maxTicks = 400)
	public void rubyVeinSizes(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Feature feature = level.registryAccess().lookupOrThrow(Registries.FEATURE)
			.getOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.parse("colbycraft:ore_ruby"))).value();
		helper.assertTrue(feature instanceof LimitedVeinFeature, "ruby veins are limited");
		double[] chart = {0.03, 0.18, 0.13, 0.23, 0.13, 0.16, 0.01, 0.13};
		int[] rolled = new int[9];
		int n = 40_000;
		for (int i = 0; i < n; i++) rolled[((LimitedVeinFeature) feature).rollSize(level.getRandom())]++;
		for (int s = 1; s <= 8; s++) TestUtil.assertNear(helper, rolled[s] / (double) n, chart[s - 1], 0.01, "ruby size " + s);
		BlockPos center = helper.absolutePos(new BlockPos(4, 0, 4)).atY(-30);
		int[] hist = new int[9];
		int placed = 400;
		for (int i = 0; i < placed; i++) {
			box(center).forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2));
			feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), center);
			int count = rubies(level, center).size();
			helper.assertTrue(count >= 1 && count <= 8, "ruby vein of " + count);
			hist[count]++;
		}
		for (int s = 1; s <= 8; s++) TestUtil.assertNear(helper, hist[s] / (double) placed, chart[s - 1], 0.08, "placed ruby veins of " + s);
		// Veins packed on top of each other never join into something bigger.
		for (int round = 0; round < 5; round++) {
			box(center).forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2));
			for (int i = 0; i < 150; i++) {
				feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(),
					center.offset(level.getRandom().nextInt(5) - 2, level.getRandom().nextInt(5) - 2, level.getRandom().nextInt(5) - 2));
			}
			int largest = OreVeins.sizes(rubies(level, center)).stream().mapToInt(Integer::intValue).max().orElse(0);
			helper.assertTrue(largest >= 1 && largest <= 8, "packed ruby veins: largest is " + largest);
		}
		box(center).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
		// At the very top of its range, nothing is placed above Y 20.
		BlockPos top = center.atY(20);
		int atTop = 0;
		for (int i = 0; i < 100; i++) {
			BlockPos.betweenClosed(top.offset(-4, -2, -4), top.offset(4, 4, 4)).forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2));
			feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), top);
			for (BlockPos p : rubies(level, top)) {
				helper.assertTrue(p.getY() <= 20, "ruby at Y " + p.getY());
				if (p.getY() == 20) atTop++;
			}
		}
		helper.assertTrue(atTop >= 100, "ruby reaches Y 20");
		BlockPos.betweenClosed(top.offset(-4, -2, -4), top.offset(4, 4, 4)).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
		helper.succeed();
	}

	/** Reaches past any 8-block vein started at the center. */
	private static Iterable<BlockPos> box(BlockPos center) {
		return BlockPos.betweenClosed(center.offset(-8, -8, -8), center.offset(8, 8, 8));
	}

	private static Set<BlockPos> rubies(ServerLevel level, BlockPos center) {
		Set<BlockPos> out = new HashSet<>();
		for (BlockPos p : box(center)) {
			if (level.getBlockState(p).is(Ruby.ORE) || level.getBlockState(p).is(Ruby.DEEPSLATE_ORE)) out.add(p.immutable());
		}
		return out;
	}

	private static void fill(ServerLevel level, BlockPos center) {
		BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4)).forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2));
	}

	private static Set<BlockPos> diamonds(ServerLevel level, BlockPos center) {
		Set<BlockPos> out = new HashSet<>();
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4))) {
			if (level.getBlockState(p).is(Blocks.DIAMOND_ORE) || level.getBlockState(p).is(Blocks.DEEPSLATE_DIAMOND_ORE)) out.add(p.immutable());
		}
		return out;
	}
}
