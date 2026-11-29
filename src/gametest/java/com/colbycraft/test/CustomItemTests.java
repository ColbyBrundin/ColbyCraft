package com.colbycraft.test;

import com.colbycraft.items.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;

public class CustomItemTests {
	@GameTest
	public void wardenHelmetStats(GameTestHelper helper) {
		ItemStack helmet = new ItemStack(ModItems.WARDEN_HELMET);
		helper.assertValueEqual(helmet.getMaxDamage(), 600, "durability");
		ItemAttributeModifiers mods = helmet.get(DataComponents.ATTRIBUTE_MODIFIERS);
		TestUtil.assertNear(helper, mods.compute(Attributes.ARMOR, 0, EquipmentSlot.HEAD), 2.0, 1e-6, "armor");
		TestUtil.assertNear(helper, mods.compute(Attributes.ARMOR_TOUGHNESS, 0, EquipmentSlot.HEAD), 1.0, 1e-6, "toughness");
		TestUtil.assertNear(helper, mods.compute(Attributes.KNOCKBACK_RESISTANCE, 0, EquipmentSlot.HEAD), 0.0, 1e-6, "knockback resistance");
		helper.assertValueEqual(helmet.get(DataComponents.ENCHANTABLE).value(), 15, "enchantability");
		helper.assertTrue(helmet.isValidRepairItem(new ItemStack(Items.ECHO_SHARD)), "repairs with echo shard");
		helper.assertFalse(helmet.isValidRepairItem(new ItemStack(Items.NETHERITE_INGOT)), "not with netherite");
		helper.assertFalse(helmet.canBeHurtBy(helper.getLevel().damageSources().lava()), "fire resistant");
		for (String id : new String[]{"minecraft:protection", "minecraft:respiration", "minecraft:aqua_affinity", "minecraft:thorns", "minecraft:unbreaking", "minecraft:mending"}) {
			Enchantment e = TestUtil.enchantment(helper, id).value();
			helper.assertTrue(e.canEnchant(helmet), "helmet takes " + id);
		}
		helper.succeed();
	}

	@GameTest
	public void wardenHelmetRecipe(GameTestHelper helper) {
		RecipeTests.assertCrafts(helper, ModItems.WARDEN_HELMET, 1,
			Items.AMETHYST_SHARD, ModItems.WARDEN_HEART, Items.AMETHYST_SHARD, Items.ECHO_SHARD, null, Items.ECHO_SHARD, null, null, null);
		// A Nether Star is no Heart, and a Heart is no Nether Star.
		RecipeTests.assertNoCraft(helper,
			Items.AMETHYST_SHARD, Items.NETHER_STAR, Items.AMETHYST_SHARD, Items.ECHO_SHARD, null, Items.ECHO_SHARD, null, null, null);
		RecipeTests.assertNoCraft(helper,
			Items.GLASS, Items.GLASS, Items.GLASS, Items.GLASS, ModItems.WARDEN_HEART, Items.GLASS, Items.OBSIDIAN, Items.OBSIDIAN, Items.OBSIDIAN);
		helper.succeed();
	}

	@GameTest
	public void wardenHeartIsExplosionProof(GameTestHelper helper) {
		ItemStack heart = new ItemStack(ModItems.WARDEN_HEART);
		helper.assertFalse(heart.canBeHurtBy(helper.getLevel().damageSources().explosion(null, null)), "explosion");
		helper.assertTrue(heart.canBeHurtBy(helper.getLevel().damageSources().lava()), "lava still burns it");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void wardenDropsHeart(GameTestHelper helper) {
		Warden warden = helper.spawnWithNoFreeWill(EntityTypes.WARDEN, new BlockPos(1, 1, 1));
		warden.kill(helper.getLevel());
		helper.succeedWhen(() -> helper.assertItemEntityPresent(ModItems.WARDEN_HEART));
	}

	@GameTest
	public void resistanceBelowZero(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.WARDEN_HELMET));
		player.setPos(player.getX(), -10, player.getZ());
		com.colbycraft.items.WardenHelmet.pulse(player);
		helper.assertTrue(player.hasEffect(MobEffects.RESISTANCE), "resistance below y=0");
		player.removeAllEffects();
		player.setPos(player.getX(), 10, player.getZ());
		com.colbycraft.items.WardenHelmet.pulse(player);
		helper.assertFalse(player.hasEffect(MobEffects.RESISTANCE), "no resistance above y=0");
		helper.succeed();
	}
}
