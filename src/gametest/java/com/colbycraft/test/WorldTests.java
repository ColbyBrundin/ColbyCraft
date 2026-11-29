package com.colbycraft.test;

import com.colbycraft.progression.DeathMilestones;
import com.colbycraft.progression.RecipeDiscovery;
import com.colbycraft.villagers.DiamondTradePrices;
import com.colbycraft.villagers.VillagerTrades;
import com.colbycraft.world.AnimalRules;
import com.colbycraft.world.BeaconRules;
import com.colbycraft.world.CropGrowth;
import com.colbycraft.world.HeldTorchLight;
import com.colbycraft.world.SleepStreak;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

@SuppressWarnings("removal")
public class WorldTests {
	@GameTest(maxTicks = 40)
	public void cropNeighbourCapAndRoof(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (int x = 0; x < 4; x++) {
			helper.setBlock(x, 0, 1, Blocks.FARMLAND);
		}
		helper.setBlock(0, 1, 1, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 4));
		helper.setBlock(1, 1, 1, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 2));
		helper.setBlock(2, 1, 1, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
		BlockPos ahead = helper.absolutePos(new BlockPos(0, 1, 1));
		BlockPos trailing = helper.absolutePos(new BlockPos(1, 1, 1));
		int sky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, ahead);
		if (sky >= 15) {
			for (int i = 0; i < 200; i++) {
				helper.assertFalse(CropGrowth.allowRandomGrowth(level.getBlockState(ahead), level, ahead, level.getRandom()), "2 ahead is held back");
			}
			int allowed = 0;
			for (int i = 0; i < 2000; i++) {
				if (CropGrowth.allowRandomGrowth(level.getBlockState(trailing), level, trailing, level.getRandom())) allowed++;
			}
			helper.assertTrue(allowed > 0, "trailing crop grows");
		}
		// A solid roof stops growth entirely, once the light engine has caught up.
		helper.setBlock(2, 3, 1, Blocks.STONE);
		BlockPos roofed = helper.absolutePos(new BlockPos(2, 1, 1));
		helper.runAfterDelay(10, () -> {
			for (int i = 0; i < 200; i++) {
				helper.assertFalse(CropGrowth.allowRandomGrowth(level.getBlockState(roofed), level, roofed, level.getRandom()), "roofed crop");
			}
			helper.succeed();
		});
	}

	@GameTest
	public void beaconRadius(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		// A tier-1 iron pyramid: 9 blocks at 0.3 each = 2.7, plus 10, rounded up = 13.
		for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) helper.setBlock(x, 1, z, Blocks.IRON_BLOCK);
		helper.setBlock(1, 2, 1, Blocks.BEACON);
		BeaconRules.Pyramid p = BeaconRules.scan(level, helper.absolutePos(new BlockPos(1, 2, 1)));
		helper.assertValueEqual(p.tier(), 1, "tier");
		helper.assertValueEqual(p.radius(), 13, "radius");
		helper.assertFalse(p.wholeDimension(), "not dimension-wide");
		// Diamond tier 1: 9 x 2.0 = 18 + 10 = 28.
		for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) helper.setBlock(x, 1, z, Blocks.DIAMOND_BLOCK);
		helper.assertValueEqual(BeaconRules.scan(level, helper.absolutePos(new BlockPos(1, 2, 1))).radius(), 28, "diamond radius");
		helper.succeed();
	}

	@GameTest
	public void librarianTrades(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 1, 1));
		var professions = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION);
		villager.setVillagerData(villager.getVillagerData().withProfession(professions.getOrThrow(VillagerProfession.LIBRARIAN)).withLevel(5));
		villager.getOffers().clear();
		VillagerTrades.reconcile(level, villager);
		MerchantOffers offers = villager.getOffers();
		long books = offers.stream().filter(o -> o.getResult().is(Items.ENCHANTED_BOOK)).count();
		helper.assertValueEqual(books, 2L, "two books at master");
		helper.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(Items.BOOKSHELF)), "bookshelf");
		helper.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(Items.LANTERN)), "lantern");
		boolean ink = offers.stream().anyMatch(o -> o.getItemCostA().item().value() == Items.INK_SAC);
		boolean glass = offers.stream().anyMatch(o -> o.getResult().is(Items.GLASS));
		helper.assertTrue(ink ^ glass, "exactly one journeyman side trade");
		boolean clock = offers.stream().anyMatch(o -> o.getResult().is(Items.CLOCK));
		boolean compass = offers.stream().anyMatch(o -> o.getResult().is(Items.COMPASS));
		helper.assertTrue(clock ^ compass, "exactly one expert side trade");
		var enchants = offers.stream().filter(o -> o.getResult().is(Items.ENCHANTED_BOOK))
			.map(o -> net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantmentsForCrafting(o.getResult()).keySet().iterator().next()).toList();
		helper.assertFalse(enchants.get(0).equals(enchants.get(1)), "two different book enchantments");
		for (var e : enchants) {
			helper.assertFalse(e.is(net.minecraft.world.item.enchantment.Enchantments.MENDING), "no mending");
			helper.assertFalse(e.is(net.minecraft.tags.EnchantmentTags.CURSE), "no curses");
		}
		// Reconciling again changes nothing.
		int size = offers.size();
		VillagerTrades.reconcile(level, villager);
		helper.assertValueEqual(villager.getOffers().size(), size, "stable");
		helper.succeed();
	}

	@GameTest
	public void diamondTradesDoubled(GameTestHelper helper) {
		MerchantOffers offers = new MerchantOffers();
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 17), new ItemStack(Items.DIAMOND_SWORD), 3, 30, 0.2F));
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 40), Optional.of(new ItemCost(Items.DIAMOND, 1)), new ItemStack(Items.DIAMOND_CHESTPLATE), 3, 30, 0.05F));
		offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.IRON_SWORD), 12, 5, 0.2F));
		DiamondTradePrices.doubleNew(offers, 0);
		helper.assertValueEqual(offers.get(0).getItemCostA().count(), 34, "sword doubled");
		helper.assertValueEqual(offers.get(0).getMaxUses(), 3, "uses kept");
		helper.assertValueEqual(offers.get(1).getItemCostA().count(), 64, "capped at 64");
		helper.assertValueEqual(offers.get(1).getItemCostB().get().count(), 2, "diamonds doubled");
		helper.assertValueEqual(offers.get(2).getItemCostA().count(), 3, "iron untouched");
		helper.succeed();
	}

	@GameTest
	public void sleepStreakOdds(GameTestHelper helper) {
		TestUtil.assertNear(helper, SleepStreak.stormChanceAfterSleeping(0), 0.0, 1e-9, "1st night");
		TestUtil.assertNear(helper, SleepStreak.stormChanceAfterSleeping(1), 0.25, 1e-9, "2nd night");
		TestUtil.assertNear(helper, SleepStreak.stormChanceAfterSleeping(3), 0.75, 1e-9, "4th night");
		TestUtil.assertNear(helper, SleepStreak.stormChanceAfterSleeping(4), 1.0, 1e-9, "5th night");
		TestUtil.assertNear(helper, SleepStreak.stormChanceAfterSleeping(9), 1.0, 1e-9, "capped");
		helper.succeed();
	}

	@GameTest
	public void recipesUnlockFromIngredients(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		ResourceKey<Recipe<?>> rail = ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.withDefaultNamespace("rail"));
		ResourceKey<Recipe<?>> furnace = ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.withDefaultNamespace("furnace"));
		helper.assertFalse(player.getRecipeBook().contains(rail), "rail locked to start");
		player.getInventory().add(new ItemStack(Items.IRON_INGOT));
		player.getInventory().add(new ItemStack(Items.STICK));
		player.getInventory().add(new ItemStack(Items.COBBLESTONE));
		RecipeDiscovery.sweep(player);
		helper.assertTrue(player.getRecipeBook().contains(rail), "iron + sticks unlock rails");
		helper.assertTrue(player.getRecipeBook().contains(furnace), "one cobblestone unlocks the furnace");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void bredBabiesGrowSlower(GameTestHelper helper) {
		Cow calf = helper.spawnWithNoFreeWill(EntityTypes.COW, new BlockPos(1, 1, 1));
		calf.setAge(-24000);
		AnimalRules.slowBredGrowth(calf);
		helper.assertValueEqual(calf.getAge(), -72000, "3x as long");
		helper.succeed();
	}

	@GameTest
	public void heldTorchLevels(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		helper.assertValueEqual(HeldTorchLight.heldLightLevel(player), 0, "empty hands");
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SOUL_TORCH));
		helper.assertValueEqual(HeldTorchLight.heldLightLevel(player), 10, "soul torch");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
		helper.assertValueEqual(HeldTorchLight.heldLightLevel(player), 14, "brighter wins");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.REDSTONE_TORCH));
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		helper.assertValueEqual(HeldTorchLight.heldLightLevel(player), 0, "redstone torch doesn't count");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void deathCountFromStats(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getStats().setValue(player, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.DEATHS), 41);
		helper.assertValueEqual(DeathMilestones.deathCount(player), 41, "deaths stat");
		player.discard();
		helper.succeed();
	}
}
