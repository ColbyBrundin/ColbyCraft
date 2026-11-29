package com.colbycraft.test;

import com.colbycraft.items.ItemDefaults;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

public class ItemDataTests {
	@GameTest
	public void durabilityDefaults(GameTestHelper helper) {
		ItemDefaults.DURABILITY.forEach((item, max) ->
			helper.assertValueEqual(new ItemStack(item).getMaxDamage(), max, item + " max durability"));
		helper.assertValueEqual(new ItemStack(Items.GOLDEN_PICKAXE).getMaxDamage(), 32, "gold untouched");
		helper.succeed();
	}

	@GameTest
	public void weaponStats(GameTestHelper helper) {
		ItemDefaults.WEAPON_STATS.forEach((item, stats) -> {
			ItemAttributeModifiers mods = new ItemStack(item).getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
			TestUtil.assertNear(helper, mods.compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND), stats.damage(), 1e-6, item + " damage");
			TestUtil.assertNear(helper, mods.compute(Attributes.ATTACK_SPEED, 4.0, EquipmentSlot.MAINHAND), stats.speed(), 1e-6, item + " speed");
		});
		helper.succeed();
	}

	@GameTest
	public void foodSaturationDoubled(GameTestHelper helper) {
		FoodProperties beef = new ItemStack(Items.COOKED_BEEF).get(DataComponents.FOOD);
		TestUtil.assertNear(helper, beef.saturation(), 25.6, 1e-4, "cooked beef saturation");
		helper.assertValueEqual(beef.nutrition(), 8, "cooked beef nutrition");
		TestUtil.assertNear(helper, new ItemStack(Items.BREAD).get(DataComponents.FOOD).saturation(), 12.0, 1e-4, "bread");
		TestUtil.assertNear(helper, new ItemStack(Items.COOKED_COD).get(DataComponents.FOOD).saturation(), 6.0, 1e-4, "cod untouched");
		helper.succeed();
	}

	@GameTest
	public void wolfArmorEnchantable(GameTestHelper helper) {
		helper.assertValueEqual(new ItemStack(Items.WOLF_ARMOR).get(DataComponents.ENCHANTABLE).value(), 9, "wolf armor enchantability");
		Holder<Enchantment> fangs = TestUtil.enchantment(helper, "colbycraft:sharper_fangs");
		helper.assertTrue(fangs.value().canEnchant(new ItemStack(Items.WOLF_ARMOR)), "sharper fangs on wolf armor");
		helper.assertFalse(fangs.value().canEnchant(new ItemStack(Items.DIAMOND_CHESTPLATE)), "sharper fangs not on armor");
		helper.assertTrue(TestUtil.enchantment(helper, "minecraft:thorns").value().canEnchant(new ItemStack(Items.WOLF_ARMOR)), "thorns on wolf armor");
		helper.assertFalse(TestUtil.enchantment(helper, "minecraft:mending").value().canEnchant(new ItemStack(Items.WOLF_ARMOR)), "no mending on wolf armor");
		helper.succeed();
	}

	@GameTest
	public void removedEnchantmentsAreGone(GameTestHelper helper) {
		for (String id : new String[]{"minecraft:bane_of_arthropods", "minecraft:fire_protection"}) {
			Holder<Enchantment> e = TestUtil.enchantment(helper, id);
			helper.assertFalse(e.is(EnchantmentTags.IN_ENCHANTING_TABLE), id + " in table");
			helper.assertFalse(e.is(EnchantmentTags.TRADEABLE), id + " tradeable");
			helper.assertFalse(e.is(EnchantmentTags.ON_RANDOM_LOOT), id + " on loot");
			helper.assertFalse(e.value().canEnchant(new ItemStack(Items.DIAMOND_SWORD)), id + " on sword");
			helper.assertFalse(e.value().canEnchant(new ItemStack(Items.DIAMOND_CHESTPLATE)), id + " on chestplate");
		}
		Holder<Enchantment> bane = TestUtil.enchantment(helper, "colbycraft:bane_of_the_living");
		helper.assertTrue(bane.is(EnchantmentTags.IN_ENCHANTING_TABLE), "bane of the living in table");
		helper.assertTrue(bane.value().canEnchant(new ItemStack(Items.DIAMOND_SWORD)), "bane of the living on sword");
		helper.assertFalse(Enchantment.areCompatible(bane, TestUtil.enchantment(helper, "minecraft:sharpness")), "bane vs sharpness exclusive");
		helper.assertTrue(TestUtil.enchantment(helper, "colbycraft:wisdom").is(EnchantmentTags.IN_ENCHANTING_TABLE), "wisdom in table");
		helper.assertTrue(TestUtil.enchantment(helper, "colbycraft:deep_quiver").is(EnchantmentTags.IN_ENCHANTING_TABLE), "deep quiver in table");
		helper.succeed();
	}

	/** Unbreaking keeps each point of damage with chance 1 / (1 + L/3): 75% / 60% / 50%, on tools and armor alike. */
	@GameTest
	public void unbreakingCurve(GameTestHelper helper) {
		Holder<Enchantment> unbreaking = TestUtil.enchantment(helper, "minecraft:unbreaking");
		double[] expected = {0.75, 0.60, 0.50};
		for (ItemStack base : new ItemStack[]{new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.BOW)}) {
			for (int level = 1; level <= 3; level++) {
				ItemStack stack = base.copy();
				stack.enchant(unbreaking, level);
				int trials = 200_000;
				long kept = 0;
				for (int i = 0; i < trials / 10; i++) {
					kept += EnchantmentHelper.processDurabilityChange(helper.getLevel(), stack, 10);
				}
				TestUtil.assertNear(helper, kept / (double) trials, expected[level - 1], 0.01, base.getItem() + " unbreaking " + level);
			}
		}
		helper.succeed();
	}
}
