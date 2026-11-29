package com.colbycraft.test;

import com.colbycraft.ModComponents;
import com.colbycraft.anvil.AnvilRules;
import com.colbycraft.combat.CombatCaps;
import com.colbycraft.combat.DamageHooks;
import com.colbycraft.combat.DeepQuiver;
import com.colbycraft.items.ModItems;
import com.colbycraft.progression.DeathRules;
import com.colbycraft.progression.MobXp;
import com.colbycraft.progression.XpCap;
import com.colbycraft.world.ConcretePowder;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("removal")
public class ProgressionTests {
	private static ServerPlayer survivalPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setExperienceLevels(100);
		return player;
	}

	private static AnvilMenu anvil(ServerPlayer player, ItemStack base, ItemStack addition) {
		AnvilMenu menu = new AnvilMenu(1, player.getInventory());
		menu.getSlot(0).set(base);
		menu.getSlot(1).set(addition);
		return menu;
	}

	private static ItemStack damaged(ItemStack stack, double fractionLost) {
		stack.setDamageValue((int) Math.round(stack.getMaxDamage() * fractionLost));
		return stack;
	}

	@GameTest
	public void anvilBlockRepair(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		helper.assertValueEqual(AnvilRules.repairMaterial(Items.DIAMOND_PICKAXE), Items.DIAMOND_BLOCK, "repair material lookup");
		AnvilMenu probe = new AnvilMenu(1, player.getInventory());
		probe.getSlot(0).set(damaged(new ItemStack(Items.DIAMOND_PICKAXE), 0.9));
		probe.getSlot(1).set(new ItemStack(Items.DIAMOND_BLOCK, 1));
		helper.assertTrue(probe.getSlot(0).getItem().is(Items.DIAMOND_PICKAXE) && probe.getSlot(1).getItem().is(Items.DIAMOND_BLOCK),
			"inputs: " + probe.getSlot(0).getItem() + " / " + probe.getSlot(1).getItem() + " / result " + probe.getSlot(2).getItem());
		probe.createResult();
		helper.assertFalse(probe.getSlot(2).getItem().isEmpty(), "explicit createResult gives " + probe.getSlot(2).getItem() + " cost " + probe.getCost());
		// A diamond pickaxe at 10% durability: one block restores 75% (1500 of 2000).
		AnvilMenu menu = anvil(player, damaged(new ItemStack(Items.DIAMOND_PICKAXE), 0.9), new ItemStack(Items.DIAMOND_BLOCK, 1));
		ItemStack result = menu.getSlot(2).getItem();
		helper.assertValueEqual(result.getDamageValue(), 1800 - 1500, "damage after one block");
		helper.assertValueEqual(menu.getCost(), 1, "cost: penalty 0 + 1 block");
		helper.assertValueEqual(result.getOrDefault(ModComponents.REPAIR_PENALTY, 0), 1, "repair penalty 0 -> 1");
		helper.assertValueEqual(result.getOrDefault(DataComponents.REPAIR_COST, 0), 0, "combining penalty untouched");
		// Two blocks for a nearly broken one, never more.
		menu = anvil(player, damaged(new ItemStack(Items.DIAMOND_PICKAXE), 1.0 - 1.0 / 2000), new ItemStack(Items.DIAMOND_BLOCK, 5));
		helper.assertValueEqual(menu.getSlot(2).getItem().getDamageValue(), 0, "fully repaired");
		helper.assertValueEqual(menu.getCost(), 2, "two blocks");
		// Ingots no longer repair a diamond pickaxe.
		menu = anvil(player, damaged(new ItemStack(Items.DIAMOND_PICKAXE), 0.5), new ItemStack(Items.DIAMOND, 4));
		helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), "diamonds don't repair");
		// Netherite takes an ingot.
		menu = anvil(player, damaged(new ItemStack(Items.NETHERITE_SWORD), 0.5), new ItemStack(Items.NETHERITE_INGOT));
		helper.assertValueEqual(menu.getSlot(2).getItem().getDamageValue(), 0, "netherite ingot repair");
		// Trident with a Heart of the Sea: 300 of 400.
		menu = anvil(player, damaged(new ItemStack(Items.TRIDENT), 0.9), new ItemStack(Items.HEART_OF_THE_SEA));
		helper.assertValueEqual(menu.getSlot(2).getItem().getDamageValue(), 360 - 300, "trident heart repair");
		// Warden Helmet with Echo Shards: 450 of 600.
		menu = anvil(player, damaged(new ItemStack(ModItems.WARDEN_HELMET), 0.9), new ItemStack(Items.ECHO_SHARD, 1));
		helper.assertValueEqual(menu.getSlot(2).getItem().getDamageValue(), 540 - 450, "warden helmet echo repair");
		// One Phantom Membrane fully repairs an Elytra.
		menu = anvil(player, damaged(new ItemStack(Items.ELYTRA), 0.95), new ItemStack(Items.PHANTOM_MEMBRANE, 4));
		helper.assertValueEqual(menu.getSlot(2).getItem().getDamageValue(), 0, "elytra membrane");
		helper.assertValueEqual(menu.getCost(), 1, "one membrane");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void anvilPenaltySequence(GameTestHelper helper) {
		int[] expected = {0, 1, 3, 6, 10, 16, 25, 39};
		int n = 0;
		for (int i = 0; i < expected.length; i++) {
			helper.assertValueEqual(n, expected[i], "penalty after " + i + " repairs");
			n = AnvilRules.increasedPenalty(n);
		}
		// The 8th repair (penalty 39 + 1 unit = 40 levels) is too expensive.
		ServerPlayer player = survivalPlayer(helper);
		ItemStack worn = damaged(new ItemStack(Items.IRON_PICKAXE), 0.5);
		worn.set(ModComponents.REPAIR_PENALTY, 39);
		helper.assertTrue(anvil(player, worn, new ItemStack(Items.IRON_BLOCK)).getSlot(2).getItem().isEmpty(), "too expensive");
		ItemStack worn2 = damaged(new ItemStack(Items.IRON_PICKAXE), 0.5);
		worn2.set(ModComponents.REPAIR_PENALTY, 38);
		AnvilMenu ok = anvil(player, worn2, new ItemStack(Items.IRON_BLOCK));
		helper.assertFalse(ok.getSlot(2).getItem().isEmpty(), "39 levels is fine (cost " + ok.getCost() + ", damage " + worn2.getDamageValue() + "/" + worn2.getMaxDamage() + ")");
		helper.assertValueEqual(ok.getCost(), 39, "39 levels");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void anvilCombineAndRename(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		book.set(DataComponents.STORED_ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
		net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(book,
			m -> m.set(TestUtil.enchantment(helper, "minecraft:unbreaking"), 1));
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.set(ModComponents.REPAIR_PENALTY, 6);
		AnvilMenu menu = anvil(player, sword, book);
		ItemStack result = menu.getSlot(2).getItem();
		helper.assertFalse(result.isEmpty(), "book applies");
		helper.assertValueEqual(result.getOrDefault(DataComponents.REPAIR_COST, 0), 1, "combining penalty 0 -> 1");
		helper.assertValueEqual(result.getOrDefault(ModComponents.REPAIR_PENALTY, 0), 6, "repair penalty kept, not raised");
		// A rename on its own costs nothing, and can be taken.
		ItemStack plain = new ItemStack(Items.IRON_SWORD);
		plain.set(DataComponents.REPAIR_COST, 15);
		menu = anvil(player, plain, ItemStack.EMPTY);
		menu.setItemName("Pointy");
		helper.assertValueEqual(menu.getCost(), 0, "free rename");
		helper.assertFalse(menu.getSlot(2).getItem().isEmpty(), "rename result offered");
		helper.assertTrue(menu.getSlot(2).mayPickup(player), "free rename can be taken");
		helper.assertValueEqual(menu.getSlot(2).getItem().getOrDefault(DataComponents.REPAIR_COST, 0), 15, "rename leaves penalty");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void elytraTakesNoMending(GameTestHelper helper) {
		var mending = TestUtil.enchantment(helper, "minecraft:mending");
		helper.assertFalse(mending.value().canEnchant(new ItemStack(Items.ELYTRA)), "elytra");
		helper.assertTrue(mending.value().canEnchant(new ItemStack(Items.DIAMOND_SWORD)), "sword still");
		ServerPlayer player = survivalPlayer(helper);
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(book, m -> m.set(mending, 1));
		helper.assertTrue(anvil(player, new ItemStack(Items.ELYTRA), book).getSlot(2).getItem().isEmpty(), "no result for a mending book");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void xpCapAndMobXp(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		player.setExperienceLevels(0);
		XpCap.reset(player);
		ServerLevel level = helper.getLevel();
		Vec3 at = player.position();
		int total = 0;
		for (int i = 0; i < 15; i++) {
			player.takeXpDelay = 0;
			new ExperienceOrb(level, at.x, at.y, at.z, 100).playerTouch(player);
			total += 100;
		}
		helper.assertValueEqual(XpCap.gained(player), XpCap.CAP, "capped at 1000");
		helper.assertValueEqual(player.totalExperience, XpCap.CAP, "only 1000 reached the player");
		XpCap.reset(player);
		// Mob XP: 5 XP averages exactly 7.5; Wisdom III averages 11.25.
		helper.assertTrue(Math.abs(MobXp.boosted(5, 0) - 7.5) < 1e-9 && Math.abs(MobXp.boosted(5, 3) - 11.25) < 1e-9, "boost math");
		long sum = 0;
		int n = 100_000;
		for (int i = 0; i < n; i++) {
			int v = MobXp.roundProbabilistically(7.5, level.getRandom());
			helper.assertTrue(v == 7 || v == 8, "rounds to a neighbour");
			sum += v;
		}
		TestUtil.assertNear(helper, sum / (double) n, 7.5, 0.01, "average");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void deathKeepsGear(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		player.getInventory().add(new ItemStack(Items.DIAMOND_SWORD));
		player.getInventory().add(new ItemStack(Items.ARROW, 32));
		player.getInventory().add(new ItemStack(Items.DIRT, 16));
		player.getInventory().add(new ItemStack(ModItems.WARDEN_HELMET));
		DeathRules.keepGear(player);
		List<ItemStack> kept = player.getAttached(DeathRules.KEPT_GEAR);
		helper.assertTrue(kept != null && kept.size() == 3, "kept sword, arrows and helmet: " + kept);
		helper.assertTrue(player.getInventory().contains(new ItemStack(Items.DIRT)), "dirt left to drop");
		helper.assertFalse(player.getInventory().contains(new ItemStack(Items.DIAMOND_SWORD)), "sword taken");
		player.removeAttached(DeathRules.KEPT_GEAR);
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void meleeCaps(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 1, 2));
		ServerLevel level = helper.getLevel();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE));
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(pig, level, level.damageSources().playerAttack(player), 95), 40, 1e-6, "mace cap");
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(pig, level, level.damageSources().playerAttack(player), 30), 30, 1e-6, "under cap");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR));
		double cap = CombatCaps.spearReferenceDamage(player, player.getMainHandItem()) * 5;
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(pig, level, level.damageSources().playerAttack(player), 500), cap, 1e-4, "spear cap");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void concretePowderSets(GameTestHelper helper) {
		helper.setBlock(1, 0, 1, Blocks.STONE);
		helper.setBlock(1, 1, 1, Blocks.WATER);
		ItemEntity item = new ItemEntity(helper.getLevel(), 0, 0, 0, new ItemStack(Items.CONCRETE_POWDER.red(), 12));
		Vec3 at = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
		item.snapTo(at.x, at.y, at.z, 0, 0);
		item.setDeltaMovement(Vec3.ZERO);
		helper.getLevel().addFreshEntity(item);
		helper.assertValueEqual(ConcretePowder.concreteFor(new ItemStack(Items.CONCRETE_POWDER.lime())), Items.CONCRETE.lime(), "mapping");
		helper.succeedWhen(() -> {
			helper.assertTrue(item.getItem().is(Items.CONCRETE.red()), "became concrete");
			helper.assertValueEqual(item.getItem().getCount(), 12, "same count");
		});
	}

	@GameTest
	public void enderChestRefusesShulkers(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		ChestMenu menu = ChestMenu.threeRows(2, player.getInventory(), player.getEnderChestInventory());
		helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.SHULKER_BOX)), "shulker box refused");
		helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.DYED_SHULKER_BOX.blue())), "dyed too");
		helper.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)), "diamond fine");
		helper.assertTrue(menu.getSlot(30).mayPlace(new ItemStack(Items.SHULKER_BOX)), "player inventory fine");
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 10)
	public void shieldBreaksOnHeavyHit(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper);
		ItemStack shield = new ItemStack(Items.SHIELD);
		player.setItemInHand(InteractionHand.OFF_HAND, shield);
		com.colbycraft.combat.ShieldBreak.afterBlocking(player, helper.getLevel(), 12.0F, 12.0F, shield);
		ItemStack shield2 = new ItemStack(Items.SHIELD);
		helper.runAfterDelay(2, () -> {
			helper.assertFalse(player.getCooldowns().isOnCooldown(shield), "12 is not enough");
			com.colbycraft.combat.ShieldBreak.afterBlocking(player, helper.getLevel(), 12.5F, 12.5F, shield2);
		});
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(player.getCooldowns().isOnCooldown(shield2), "over 12 disables the shield");
			player.discard();
			helper.succeed();
		});
	}

	@GameTest
	public void deepQuiverDetected(GameTestHelper helper) {
		ItemStack bow = new ItemStack(Items.BOW);
		helper.assertFalse(DeepQuiver.has(helper.getLevel(), bow), "plain bow");
		bow.enchant(TestUtil.enchantment(helper, "colbycraft:deep_quiver"), 1);
		helper.assertTrue(DeepQuiver.has(helper.getLevel(), bow), "deep quiver bow");
		helper.succeed();
	}
}
