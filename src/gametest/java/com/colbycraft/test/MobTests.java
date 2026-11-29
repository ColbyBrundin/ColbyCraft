package com.colbycraft.test;

import com.colbycraft.combat.DamageHooks;
import com.colbycraft.mixin.CreeperAccessor;
import com.colbycraft.mobs.CreeperBrain;
import com.colbycraft.mobs.CreeperRules;
import com.colbycraft.mobs.MobHooks;
import com.colbycraft.mobs.SkeletonRules;
import com.colbycraft.world.DragonFight;
import com.colbycraft.world.Lightning;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class MobTests {
	private static void floor(GameTestHelper helper, int size) {
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				helper.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	@GameTest
	public void creeperStats(GameTestHelper helper) {
		Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(1, 1, 1));
		TestUtil.assertNear(helper, creeper.getAttributeValue(Attributes.MAX_HEALTH), 60, 1e-6, "max health");
		TestUtil.assertNear(helper, creeper.getHealth(), 60, 1e-6, "health");
		TestUtil.assertNear(helper, creeper.getAttributeValue(Attributes.FOLLOW_RANGE), 32, 1e-6, "follow range");
		TestUtil.assertNear(helper, creeper.getAttributeValue(Attributes.STEP_HEIGHT), 1.2, 1e-6, "step height");
		TestUtil.assertNear(helper, creeper.getAttributeValue(Attributes.JUMP_STRENGTH), 0.63, 1e-6, "jump strength");
		helper.assertValueEqual(((CreeperAccessor) creeper).colbycraft$getExplosionRadius(), 4, "explosion radius");
		helper.succeed();
	}

	@GameTest
	public void creeperFuseHealth(GameTestHelper helper) {
		// Driven directly rather than by ignite(): mock players from neighbouring
		// tests can be "watching" this creeper, which rightly blocks ignite().
		Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(1, 1, 1));
		creeper.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10);
		((CreeperAccessor) creeper).colbycraft$setSwell(5);
		CreeperRules.applyFuseHealth(creeper);
		TestUtil.assertNear(helper, creeper.getAttributeValue(Attributes.MAX_HEALTH), 1, 1e-6, "lit max health");
		TestUtil.assertNear(helper, creeper.getHealth(), 1, 1e-6, "lit health");
		// Once the fuse is fully out: a full 60, even though it was hurt before.
		((CreeperAccessor) creeper).colbycraft$setSwell(0);
		CreeperRules.applyFuseHealth(creeper);
		TestUtil.assertNear(helper, creeper.getAttributeValue(Attributes.MAX_HEALTH), 60, 1e-6, "unlit max health");
		TestUtil.assertNear(helper, creeper.getHealth(), 60, 1e-6, "healed to full");
		helper.succeed();
	}

	@GameTest
	public void creeperNaturalSpawnOdds(GameTestHelper helper) {
		Creeper first = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(1, 1, 1));
		int n = 40_000, allowed = 0;
		for (int i = 0; i < n; i++) {
			if (CreeperRules.allowNaturalSpawn(first, helper.getLevel(), first.getRandom())) allowed++;
		}
		TestUtil.assertNear(helper, allowed / (double) n, 0.35, 0.01, "solo spawn chance");
		Creeper second = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(3, 1, 3));
		allowed = 0;
		for (int i = 0; i < n; i++) {
			if (CreeperRules.allowNaturalSpawn(first, helper.getLevel(), first.getRandom())) allowed++;
		}
		TestUtil.assertNear(helper, allowed / (double) n, 0.175, 0.01, "second in pod chance");
		helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(5, 1, 5));
		for (int i = 0; i < 1000; i++) {
			helper.assertFalse(CreeperRules.allowNaturalSpawn(first, helper.getLevel(), first.getRandom()), "third in pod");
		}
		helper.succeed();
	}

	@SuppressWarnings("removal")
	@GameTest(maxTicks = 20)
	public void creeperSightThroughGlassNotStone(GameTestHelper helper) {
		floor(helper, 8);
		Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(6, 1, 4));
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 eyeSpot = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 4)));
		player.snapTo(eyeSpot.x, eyeSpot.y, eyeSpot.z, 0, 0);
		player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, creeper.position().add(0, 1, 0));
		ServerLevel level = helper.getLevel();
		helper.assertTrue(CreeperBrain.isWatchedBy(level, creeper, player), "open sight");
		for (int y = 1; y <= 4; y++) for (int z = 2; z <= 6; z++) helper.setBlock(3, y, z, Blocks.GLASS);
		helper.assertTrue(CreeperBrain.isWatchedBy(level, creeper, player), "through glass");
		for (int y = 1; y <= 4; y++) for (int z = 2; z <= 6; z++) helper.setBlock(3, y, z, Blocks.OAK_LEAVES);
		helper.assertTrue(CreeperBrain.isWatchedBy(level, creeper, player), "through one leaf");
		for (int y = 1; y <= 4; y++) for (int z = 2; z <= 6; z++) {
			helper.setBlock(2, y, z, Blocks.OAK_LEAVES);
			helper.setBlock(4, y, z, Blocks.OAK_LEAVES);
		}
		helper.assertFalse(CreeperBrain.isWatchedBy(level, creeper, player), "three leaves hide it");
		for (int y = 1; y <= 4; y++) for (int z = 2; z <= 6; z++) {
			helper.setBlock(2, y, z, Blocks.AIR);
			helper.setBlock(3, y, z, Blocks.STONE);
			helper.setBlock(4, y, z, Blocks.AIR);
		}
		helper.assertFalse(CreeperBrain.isWatchedBy(level, creeper, player), "stone hides it");
		// Looking away doesn't count either.
		for (int y = 1; y <= 4; y++) for (int z = 2; z <= 6; z++) helper.setBlock(3, y, z, Blocks.AIR);
		player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, eyeSpot.add(-10, 1, 0));
		helper.assertFalse(CreeperBrain.isWatchedBy(level, creeper, player), "looking away");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void skeletonStatsAndDamage(GameTestHelper helper) {
		Skeleton skeleton = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(1, 1, 1));
		TestUtil.assertNear(helper, skeleton.getAttributeValue(Attributes.FOLLOW_RANGE), 32, 1e-6, "follow range");
		Pig victim = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
		ServerLevel level = helper.getLevel();
		float expected = SkeletonRules.flatDamage(level.getDifficulty());
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(victim, level, level.damageSources().mobAttack(skeleton), 9.0F), expected, 1e-6, "melee");
		AbstractArrow arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.EVENT);
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(victim, level, level.damageSources().arrow(arrow, skeleton), 30.0F), expected, 1e-6, "arrow");
		// A stray is untouched.
		var stray = helper.spawnWithNoFreeWill(EntityTypes.STRAY, new BlockPos(5, 1, 5));
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(victim, level, level.damageSources().mobAttack(stray), 9.0F), 9.0, 1e-6, "stray");
		helper.succeed();
	}

	/** Shots land exactly one interval apart. */
	@GameTest(maxTicks = 600)
	public void skeletonShotCadence(GameTestHelper helper) {
		floor(helper, 8);
		Skeleton skeleton = helper.spawn(EntityTypes.SKELETON, new BlockPos(1, 1, 1));
		skeleton.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
		Pig target = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 1, 6));
		target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100000, 10));
		target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 100000, 10));
		List<Long> shotTicks = new ArrayList<>();
		Set<Integer> seen = new HashSet<>();
		int interval = SkeletonRules.shotInterval(helper.getLevel().getDifficulty());
		helper.onEachTick(() -> {
			skeleton.setTarget(target);
			AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16);
			for (AbstractArrow a : helper.getLevel().getEntitiesOfClass(AbstractArrow.class, area)) {
				if (seen.add(a.getId())) {
					shotTicks.add(helper.getTick());
				}
			}
			if (shotTicks.size() >= 3) {
				long gap1 = shotTicks.get(1) - shotTicks.get(0);
				long gap2 = shotTicks.get(2) - shotTicks.get(1);
				helper.assertTrue(Math.abs(gap1 - interval) <= 1 && Math.abs(gap2 - interval) <= 1,
					"shot gaps " + gap1 + ", " + gap2 + " (expected " + interval + ")");
				helper.succeed();
			}
		});
	}

	@GameTest
	public void spiderSpeed(GameTestHelper helper) {
		Spider spider = helper.spawnWithNoFreeWill(EntityTypes.SPIDER, new BlockPos(1, 1, 1));
		TestUtil.assertNear(helper, spider.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), 0.45, 1e-6, "spider");
		var cave = helper.spawnWithNoFreeWill(EntityTypes.CAVE_SPIDER, new BlockPos(3, 1, 3));
		TestUtil.assertNear(helper, cave.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue(), 0.3, 1e-6, "cave spider");
		helper.succeed();
	}

	@GameTest
	public void drownedTridentHalved(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Drowned drowned = helper.spawnWithNoFreeWill(EntityTypes.DROWNED, new BlockPos(1, 1, 1));
		Pig victim = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(3, 1, 3));
		ThrownTrident trident = EntityTypes.TRIDENT.create(level, EntitySpawnReason.EVENT);
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(victim, level, level.damageSources().trident(trident, drowned), 8), 4, 1e-6, "thrown");
		TestUtil.assertNear(helper, DamageHooks.modifyIncoming(victim, level, level.damageSources().mobAttack(drowned), 8), 8, 1e-6, "melee");
		helper.succeed();
	}

	/** Spawning these loads the classes whose mixins only apply on first use, so a broken injection fails here. */
	@GameTest
	public void lazyMixinTargetsLoad(GameTestHelper helper) {
		Enderman enderman = helper.spawn(EntityTypes.ENDERMAN, new BlockPos(1, 1, 1));
		helper.spawn(EntityTypes.SHULKER, new BlockPos(3, 1, 3));
		helper.assertTrue(enderman.isAlive(), "enderman");
		helper.succeed();
	}

	@GameTest(dimension = "minecraft:the_nether", maxTicks = 20)
	public void bedExplodesWeaklyInNether(GameTestHelper helper) {
		floor(helper, 8);
		BlockPos foot = new BlockPos(4, 1, 4);
		helper.setBlock(foot, Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
		helper.setBlock(foot.north(), Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
		// Dirt 3 blocks out: power 5 would destroy it, power 1 can't reach it.
		helper.setBlock(new BlockPos(4, 1, 0), Blocks.DIRT);
		helper.setBlock(new BlockPos(7, 1, 3), Blocks.DIRT);
		@SuppressWarnings("removal")
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos abs = helper.absolutePos(foot);
		BlockState bed = helper.getLevel().getBlockState(abs);
		bed.useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
		helper.runAfterDelay(2, () -> {
			helper.assertBlockPresent(Blocks.DIRT, new BlockPos(4, 1, 0));
			helper.assertBlockPresent(Blocks.DIRT, new BlockPos(7, 1, 3));
			helper.assertBlockNotPresent(Blocks.BED.red(), foot);
			for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) {
				helper.assertBlockNotPresent(Blocks.FIRE, new BlockPos(x, 1, z));
			}
			player.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 20)
	public void lightningFindsRod(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
		// A rod only counts when it's the top block of its column, so build up to the surface.
		int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, base.getX(), base.getZ());
		for (int y = base.getY(); y < surface; y++) {
			level.setBlockAndUpdate(new BlockPos(base.getX(), y, base.getZ()), Blocks.STONE.defaultBlockState());
		}
		BlockPos rod = new BlockPos(base.getX(), Math.max(surface, base.getY()), base.getZ());
		level.setBlockAndUpdate(rod, Blocks.LIGHTNING_ROD.weathering().unaffected().defaultBlockState());
		helper.runAfterDelay(2, () -> {
			LightningBolt bolt = Lightning.strikeIn(level, net.minecraft.world.level.ChunkPos.containing(rod));
			helper.assertTrue(bolt != null, "bolt");
			helper.assertValueEqual(bolt.blockPosition(), rod.above(), "bolt hits the rod");
			for (int y = base.getY(); y <= rod.getY(); y++) {
				level.setBlockAndUpdate(new BlockPos(base.getX(), y, base.getZ()), Blocks.AIR.defaultBlockState());
			}
			helper.succeed();
		});
	}

	@SuppressWarnings("removal")
	@GameTest
	public void crystalAngersEnderman(GameTestHelper helper) {
		Enderman enderman = helper.spawnWithNoFreeWill(EntityTypes.ENDERMAN, new BlockPos(1, 1, 1));
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 near = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 3)));
		player.snapTo(near.x, near.y, near.z, 0, 0);
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		// Mock players can't be targeted in the test world, so this checks who would be
		// chosen rather than the anger itself, which is a plain setTarget().
		ServerLevel level = helper.getLevel();
		helper.assertValueEqual(DragonFight.destroyer(level.damageSources().playerAttack(player)), player, "destroyer");
		helper.assertTrue(DragonFight.destroyer(level.damageSources().explosion(null, player)) == null, "explosions don't count");
		helper.assertValueEqual(DragonFight.pickEnderman(level, player), enderman, "chosen enderman");
		player.discard();
		helper.succeed();
	}

	@GameTest
	public void chargedCreeperName(GameTestHelper helper) {
		Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, new BlockPos(1, 1, 1));
		helper.assertValueEqual(creeper.getName().getString(), "Creeper", "plain name");
		creeper.thunderHit(helper.getLevel(), EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.EVENT));
		helper.assertTrue(creeper.isPowered(), "powered");
		helper.assertTrue(creeper.getName().getString().contains("charged_creeper") || creeper.getName().getString().equals("Charged Creeper"),
			"charged name, got " + creeper.getName().getString());
		helper.succeed();
	}

	@GameTest
	public void zombiePodAndSpawnCooldown(GameTestHelper helper) {
		com.colbycraft.mobs.PodSpawnCooldown.clear();
		ServerLevel level = helper.getLevel();
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
		int before = helper.getEntities(EntityTypes.ZOMBIE).size();
		MobHooks.afterFinalizeSpawn(zombie, level, EntitySpawnReason.NATURAL);
		helper.assertValueEqual(helper.getEntities(EntityTypes.ZOMBIE).size(), before + 1, "bonus zombie");
		// The zombie's natural spawn now blocks other hostiles within 6 blocks for 5 minutes.
		Skeleton near = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(4, 1, 1));
		helper.assertFalse(MobHooks.allowNaturalSpawn(near, level), "blocked within 6");
		Skeleton far = EntityTypes.SKELETON.create(level, EntitySpawnReason.EVENT);
		Vec3 farPos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))).add(10, 0, 0);
		far.snapTo(farPos.x, farPos.y, farPos.z, 0, 0);
		helper.assertTrue(MobHooks.allowNaturalSpawn(far, level), "allowed 10 blocks away");
		com.colbycraft.mobs.PodSpawnCooldown.clear();
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ironGolemDropsNothing(GameTestHelper helper) {
		var golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(2, 1, 2));
		golem.kill(helper.getLevel());
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(10)).isEmpty(), "no drops");
			helper.succeed();
		});
	}
}
