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
 * Generates a real overworld (fixed seed), counts ruby ore by Y level and
 * diamond veins by size, and fails if any diamond vein is over 4. Then takes a
 * picture of the ruby set.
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
		TreeMap<Integer, Integer> rubyByBand = new TreeMap<>();
		int ruby = 0, rubyMin = 999, rubyMax = -999, gold = 0, iron = 0;
		Set<BlockPos> rubies = new HashSet<>();
		for (int cx = 0; cx < CHUNKS; cx++) {
			for (int cz = 0; cz < CHUNKS; cz++) {
				var chunk = level.getChunk(cx + 40, cz + 40);
				for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), level.getMinY(), chunk.getPos().getMinBlockZ(),
					chunk.getPos().getMaxBlockX(), 80, chunk.getPos().getMaxBlockZ())) {
					BlockState state = chunk.getBlockState(p);
					if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
						diamonds.add(p.immutable());
					} else if (state.is(Ruby.ORE) || state.is(Ruby.DEEPSLATE_ORE)) {
						rubies.add(p.immutable());
						ruby++;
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
		int peak = rubyByBand.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).orElseThrow().getKey();
		if (ruby == 0 || rubyMax > 24 || peak < -48 || peak > -16) {
			throw new AssertionError("ruby ore: " + ruby + " blocks, top Y " + rubyMax + ", most in the band from " + peak);
		}
	}
}
