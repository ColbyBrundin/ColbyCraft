package com.colbycraft.test.client;

import com.colbycraft.items.Ruby;
import com.colbycraft.test.OreVeins;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Generates a real overworld (fixed seed), and fails if a diamond vein is over 4,
 * a ruby vein is over 8, or ruby's share of the rock at each height is off the
 * triangle it should follow. Then takes a picture of the ruby set.
 */
public class OreGenerationTest implements FabricClientGameTest {
	private static final int CHUNKS = 24;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
			.adjustSettings(s -> s.setSeed("ruby")).create()) {
			world.getServer().runOnServer(OreGenerationTest::survey);
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				var player = s.getPlayerList().getPlayers().getFirst();
				player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0F, 12.0F);
				BlockPos at = player.blockPosition().offset(0, 0, 4);
				level.setBlockAndUpdate(at.offset(-2, 0, 0), Ruby.ORE.defaultBlockState());
				level.setBlockAndUpdate(at.offset(-3, 0, 0), Ruby.DEEPSLATE_ORE.defaultBlockState());
				level.setBlockAndUpdate(at.offset(-4, 0, 0), Ruby.BLOCK.defaultBlockState());
				ArmorStand stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
				stand.snapTo(at.getX() + 1.5, at.getY(), at.getZ() - 0.5, 180.0F, 0.0F);
				stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Ruby.HELMET));
				stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Ruby.CHESTPLATE));
				stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Ruby.LEGGINGS));
				stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(Ruby.BOOTS));
				level.addFreshEntity(stand);
				for (int i = 0; i < Ruby.ALL.size(); i++) {
					player.getInventory().setItem(i, new ItemStack(Ruby.ALL.get(i)));
				}
				player.getInventory().setSelectedSlot(4);
			});
			context.waitTicks(20);
			context.takeScreenshot("colbycraft-ruby-world");
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(10);
			context.takeScreenshot("colbycraft-ruby-inventory");
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(5);
		}
	}

	private static void survey(MinecraftServer server) {
		ServerLevel level = server.overworld();
		Set<BlockPos> diamonds = new HashSet<>();
		TreeMap<Integer, Integer> rubyByBand = new TreeMap<>(), rubyByY = new TreeMap<>(), rockByY = new TreeMap<>();
		int ruby = 0, rubyMin = 999, rubyMax = -999, gold = 0, iron = 0;
		Set<BlockPos> rubies = new HashSet<>();
		for (int cx = 0; cx < CHUNKS; cx++) {
			for (int cz = 0; cz < CHUNKS; cz++) {
				var chunk = level.getChunk(cx + 40, cz + 40);
				for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), level.getMinY(), chunk.getPos().getMinBlockZ(),
					chunk.getPos().getMaxBlockX(), 80, chunk.getPos().getMaxBlockZ())) {
					BlockState state = chunk.getBlockState(p);
					if (state.is(BlockTags.STONE_ORE_REPLACEABLES) || state.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)
						|| state.is(Ruby.ORE) || state.is(Ruby.DEEPSLATE_ORE)) {
						rockByY.merge(p.getY(), 1, Integer::sum);
					}
					if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
						diamonds.add(p.immutable());
					} else if (state.is(Ruby.ORE) || state.is(Ruby.DEEPSLATE_ORE)) {
						rubies.add(p.immutable());
						ruby++;
						rubyByY.merge(p.getY(), 1, Integer::sum);
						rubyMin = Math.min(rubyMin, p.getY());
						rubyMax = Math.max(rubyMax, p.getY());
						rubyByBand.merge(Math.floorDiv(p.getY(), 8) * 8, 1, Integer::sum);
					} else if (state.is(BlockTags.GOLD_ORES)) {
						gold++;
					} else if (state.is(BlockTags.IRON_ORES)) {
						iron++;
					}
				}
			}
		}
		List<Integer> veins = OreVeins.sizes(diamonds);
		TreeMap<Integer, Integer> sizes = new TreeMap<>();
		veins.forEach(v -> sizes.merge(v, 1, Integer::sum));
		double chunks = CHUNKS * CHUNKS;
		System.out.printf("SURVEY %d chunks: diamond %.2f/chunk in %.2f veins/chunk, sizes %s%n", (int) chunks, diamonds.size() / chunks, veins.size() / chunks, sizes);
		System.out.printf("SURVEY ruby %.2f/chunk, Y %d to %d, by band of 8 from %s; gold %.2f/chunk, iron %.2f/chunk%n", ruby / chunks, rubyMin, rubyMax, rubyByBand, gold / chunks, iron / chunks);
		int largest = veins.stream().mapToInt(Integer::intValue).max().orElse(0);
		if (largest < 1 || largest > 4) {
			throw new AssertionError("largest diamond vein is " + largest);
		}
		List<Integer> rubyVeins = OreVeins.sizes(rubies);
		TreeMap<Integer, Integer> rubySizes = new TreeMap<>();
		rubyVeins.forEach(v -> rubySizes.merge(v, 1, Integer::sum));
		System.out.printf("SURVEY ruby %.2f veins/chunk, sizes %s%n", rubyVeins.size() / chunks, rubySizes);
		// Ruby per block of rock, so caves and bedrock don't hide the shape. Divided by the
		// triangle's height at that level (50 at Y -30, 0 at -80 and 20), it should be level.
		// Y 12 to 19 is printed but has too little ore to judge.
		double[] share = new double[10];
		for (int band = 0; band < 10; band++) {
			int bottom = -60 + band * 8;
			double here = 0, rock = 0, expected = 0;
			for (int y = bottom; y < bottom + 8; y++) {
				here += rubyByY.getOrDefault(y, 0);
				rock += rockByY.getOrDefault(y, 0);
				expected += rockByY.getOrDefault(y, 0) * Math.max(0, 50 - Math.abs(y + 30));
			}
			share[band] = here / Math.max(1, expected);
			System.out.printf("SURVEY ruby Y %d to %d: %.0f ore in %.0f rock, %.1f per 10k%n", bottom, bottom + 7, here, rock, here / Math.max(1, rock) * 10_000);
		}
		double mean = java.util.Arrays.stream(share, 0, 9).average().orElseThrow();
		for (int band = 0; band < 9; band++) {
			System.out.printf("SURVEY ruby from Y %d: %.2f of the triangle%n", -60 + band * 8, share[band] / mean);
		}
		int largestRuby = rubyVeins.stream().mapToInt(Integer::intValue).max().orElse(0);
		if (largestRuby < 1 || largestRuby > 8) {
			throw new AssertionError("largest ruby vein is " + largestRuby);
		}
		if (rubyMax > 20) {
			throw new AssertionError("ruby ore as high as Y " + rubyMax);
		}
		for (int band = 0; band < 9; band++) {
			if (Math.abs(share[band] / mean - 1) > 0.25) {
				throw new AssertionError("ruby from Y " + (-60 + band * 8) + " is " + share[band] / mean + " of the triangle");
			}
		}
	}
}
