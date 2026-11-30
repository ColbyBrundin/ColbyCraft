package com.colbycraft.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;

/**
 * An ore vein with an exact size, picked from a weighted chart:
 * {@code size_weights} holds the weight of a 1-block vein, then 2, and so on.
 * (In vanilla, "size" only steers the shape. A size-12 diamond vein holds
 * anywhere from 3 to 20 blocks.)
 *
 * <p>A block is never placed touching ore of the same kind from another vein,
 * diagonals included, so two veins can't merge into one over the limit. As in
 * vanilla, cells of the vein that land in air or other rock are lost, and so
 * are some of those exposed to air.
 */
public class LimitedVeinFeature extends AbstractOreFeature {
	public static final MapCodec<LimitedVeinFeature> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Codec.list(BlockReplacement.CODEC).fieldOf("targets").forGetter(f -> f.targetStates),
		Codec.intRange(0, 10_000).listOf(1, 64).validate(LimitedVeinFeature::validateWeights).fieldOf("size_weights").forGetter(f -> f.sizeWeights),
		Codec.floatRange(0.0F, 1.0F).optionalFieldOf("empty_chance", 0.0F).forGetter(f -> f.emptyChance),
		Codec.floatRange(0.0F, 1.0F).fieldOf("discard_chance_on_air_exposure").forGetter(f -> f.discardChanceOnAirExposure)
	).apply(i, LimitedVeinFeature::new));

	private final List<Integer> sizeWeights;
	private final int totalWeight;
	private final float emptyChance;
	private final Set<Block> ores = new HashSet<>();

	public LimitedVeinFeature(List<BlockReplacement> targets, List<Integer> sizeWeights, float emptyChance, float discardChanceOnAirExposure) {
		super(targets, sizeWeights.size(), discardChanceOnAirExposure);
		this.sizeWeights = sizeWeights;
		this.totalWeight = sizeWeights.stream().mapToInt(Integer::intValue).sum();
		this.emptyChance = emptyChance;
		targets.forEach(t -> this.ores.add(t.state().getBlock()));
	}

	private static DataResult<List<Integer>> validateWeights(List<Integer> weights) {
		return weights.stream().anyMatch(w -> w > 0) ? DataResult.success(weights) : DataResult.error(() -> "size_weights are all 0");
	}

	@Override
	public MapCodec<LimitedVeinFeature> codec() {
		return MAP_CODEC;
	}

	/** A vein size from the chart. */
	public int rollSize(RandomSource random) {
		int roll = random.nextInt(this.totalWeight);
		for (int i = 0; i < this.sizeWeights.size(); i++) {
			roll -= this.sizeWeights.get(i);
			if (roll < 0) {
				return i + 1;
			}
		}
		throw new IllegalStateException("unreachable: the weights sum to " + this.totalWeight);
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (random.nextFloat() < this.emptyChance) {
			return false;
		}
		int size = this.rollSize(random);
		List<BlockPos> cells = new ArrayList<>(size);
		cells.add(origin.immutable());
		while (cells.size() < size) {
			BlockPos next = cells.get(random.nextInt(cells.size())).relative(Direction.getRandom(random));
			if (!cells.contains(next)) {
				cells.add(next);
			}
		}
		Set<BlockPos> placed = new HashSet<>();
		for (BlockPos cell : cells) {
			if (level.isOutsideBuildHeight(cell.getY()) || !level.ensureCanWrite(cell) || this.touchesOtherVein(level, cell, placed)) {
				continue;
			}
			BlockState current = level.getBlockState(cell);
			for (BlockReplacement target : this.targetStates) {
				if (this.canPlaceOre(current, level::getBlockState, random, target, cell.mutable())) {
					level.setBlock(cell, target.state(), Block.UPDATE_CLIENTS);
					placed.add(cell);
					break;
				}
			}
		}
		return !placed.isEmpty();
	}

	private boolean touchesOtherVein(WorldGenLevel level, BlockPos cell, Set<BlockPos> placed) {
		for (BlockPos near : BlockPos.betweenClosed(cell.offset(-1, -1, -1), cell.offset(1, 1, 1))) {
			if (this.ores.contains(level.getBlockState(near).getBlock()) && !placed.contains(near)) {
				return true;
			}
		}
		return false;
	}
}
