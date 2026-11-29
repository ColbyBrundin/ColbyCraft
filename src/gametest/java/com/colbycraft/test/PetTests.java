package com.colbycraft.test;

import com.colbycraft.mobs.PetRules;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@SuppressWarnings("removal")
public class PetTests {
	@GameTest
	public void tamedWolfStats(GameTestHelper helper) {
		Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(1, 1, 1));
		TestUtil.assertNear(helper, wolf.getAttributeValue(Attributes.MAX_HEALTH), 8, 1e-6, "wild health");
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		wolf.tame(owner);
		TestUtil.assertNear(helper, wolf.getAttributeValue(Attributes.MAX_HEALTH), 100, 1e-6, "tamed max health");
		TestUtil.assertNear(helper, wolf.getHealth(), 100, 1e-6, "tamed health");
		TestUtil.assertNear(helper, wolf.getAttributeValue(Attributes.ATTACK_DAMAGE), 6, 1e-6, "tamed attack x1.5");
		// Sharper Fangs on wolf armor: +4 on top, 10 in all.
		ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
		armor.enchant(TestUtil.enchantment(helper, "colbycraft:sharper_fangs"), 1);
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		helper.runAfterDelay(2, () -> {
			TestUtil.assertNear(helper, wolf.getAttributeValue(Attributes.ATTACK_DAMAGE), 10, 1e-6, "with sharper fangs");
			owner.discard();
			helper.succeed();
		});
	}

	@GameTest
	public void catNineLives(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Cat cat = helper.spawnWithNoFreeWill(EntityTypes.CAT, new BlockPos(1, 1, 1));
		TestUtil.assertNear(helper, cat.getMaxHealth(), 20, 1e-6, "cat max health");
		helper.assertValueEqual(PetRules.lives(cat), 9, "starts with nine");
		// Each blow must top the last: the revive leaves vanilla's hurt cooldown running,
		// which ignores any hit no bigger than the one before.
		float blow = 1000;
		for (int life = 9; life > 1; life--) {
			blow += 100;
			cat.hurtServer(level, level.damageSources().generic(), blow);
			helper.assertTrue(cat.isAlive(), "survives with " + life + " lives");
			helper.assertValueEqual(PetRules.lives(cat), life - 1, "a life spent");
			TestUtil.assertNear(helper, cat.getHealth(), 20, 1e-6, "back to full");
		}
		cat.hurtServer(level, level.damageSources().generic(), blow + 100);
		helper.assertFalse(cat.isAlive(), "the ninth blow sticks");
		Cat other = helper.spawnWithNoFreeWill(EntityTypes.CAT, new BlockPos(3, 1, 3));
		other.hurtServer(level, level.damageSources().genericKill(), 1000);
		helper.assertFalse(other.isAlive(), "/kill is fatal");
		helper.succeed();
	}

	@GameTest
	public void horseHealthRange(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		double min = 100, max = 0;
		for (int i = 0; i < 300; i++) {
			Horse horse = EntityTypes.HORSE.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
			horse.finalizeSpawn(level, level.getCurrentDifficultyAt(helper.absolutePos(BlockPos.ZERO)), EntitySpawnReason.SPAWN_ITEM_USE, null);
			double h = horse.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
			min = Math.min(min, h);
			max = Math.max(max, h);
			helper.assertTrue(h >= 40 && h <= 60, "spawn health " + h);
		}
		helper.assertTrue(max - min > 8, "spread " + min + "-" + max);
		for (int i = 0; i < 2000; i++) {
			double foal = PetRules.offspringHealth(40, 60, level.getRandom());
			helper.assertTrue(foal >= 40 && foal <= 60, "foal " + foal);
		}
		helper.succeed();
	}

	@GameTest
	public void harnessedHappyGhast(GameTestHelper helper) {
		HappyGhast ghast = helper.spawnWithNoFreeWill(EntityTypes.HAPPY_GHAST, new BlockPos(2, 2, 2));
		TestUtil.assertNear(helper, ghast.getMaxHealth(), 20, 1e-6, "wild");
		ghast.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.HARNESS.white()));
		PetRules.updateHappyGhast(ghast);
		TestUtil.assertNear(helper, ghast.getMaxHealth(), 100, 1e-6, "harnessed");
		TestUtil.assertNear(helper, ghast.getAttributeValue(Attributes.FLYING_SPEED), PetRules.HARNESSED_GHAST_FLYING_SPEED, 1e-6, "flying speed");
		ghast.setItemSlot(EquipmentSlot.BODY, ItemStack.EMPTY);
		PetRules.updateHappyGhast(ghast);
		TestUtil.assertNear(helper, ghast.getMaxHealth(), 20, 1e-6, "harness off");
		helper.assertTrue(ghast.getHealth() <= 20, "health brought down");
		helper.succeed();
	}

	@GameTest
	public void quietPets(GameTestHelper helper) {
		Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, new BlockPos(1, 1, 1));
		helper.assertFalse(PetRules.isQuietPet(wolf), "wild wolf is normal");
		ServerPlayer owner = helper.makeMockServerPlayerInLevel();
		wolf.tame(owner);
		helper.assertTrue(PetRules.isQuietPet(wolf), "tamed wolf is quiet");
		helper.assertTrue(PetRules.isQuietPet(helper.spawnWithNoFreeWill(EntityTypes.HAPPY_GHAST, new BlockPos(3, 2, 3))), "happy ghast is quiet");
		owner.discard();
		helper.succeed();
	}
}
