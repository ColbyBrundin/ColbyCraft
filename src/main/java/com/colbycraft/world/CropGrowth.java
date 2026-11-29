package com.colbycraft.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Farmland crops: everything in vanilla's #minecraft:crops tag (wheat, carrots,
 * potatoes, beetroot, pumpkin and melon stems, torchflower and pitcher crops).
 * <ul>
 * <li>They need a clear sky (sky light 15). Glass, trapdoors and bars still let
 *     them grow, but a solid roof stops them entirely.</li>
 * <li>Growth runs at half rate at night (by the world clock) and in thunderstorms.</li>
 * <li>No crop may get more than 2 stages ahead of the least-grown crop of the
 *     same kind within 4 blocks, so a field matures together.</li>
 * <li>Bone meal is exempt. It takes a different path, so none of this sees it.
 *     A mature stem's pumpkin or melon is unaffected too.</li>
 * </ul>
 */
public final class CropGrowth {
	private CropGrowth() {
	}

	static final int MAX_SKY_LIGHT = 15;
	public static final double NIGHT_AND_STORM_KEEP_CHANCE = 0.5;
	public static final int MAX_STAGES_AHEAD = 2;
	static final int FIELD_RADIUS = 4;

	/** Whether this random tick may grow the crop. Called before vanilla's own growth roll. */
	public static boolean allowRandomGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!state.is(BlockTags.CROPS)) {
			return true;
		}
		IntegerProperty ageProperty = ageProperty(state);
		if (ageProperty != null && state.getValue(ageProperty) >= maxAge(ageProperty)
			&& !state.hasProperty(BlockStateProperties.HALF)) {
			// A mature stem placing its fruit, or a crop with nothing left to grow.
			return true;
		}
		if (level.getBrightness(LightLayer.SKY, pos) < MAX_SKY_LIGHT) {
			return false;
		}
		double keep = 1.0;
		if (WorldTime.isNight(level) || level.isThundering()) {
			keep *= NIGHT_AND_STORM_KEEP_CHANCE;
		}
		if (ageProperty != null) {
			int age = state.getValue(ageProperty);
			Integer trailing = trailingNeighbourAge(level, pos, state.getBlock(), ageProperty);
			if (trailing != null && age - trailing >= MAX_STAGES_AHEAD) {
				return false;
			}
		}
		return keep >= 1.0 || random.nextDouble() < keep;
	}

	static IntegerProperty ageProperty(BlockState state) {
		for (var property : state.getProperties()) {
			if (property instanceof IntegerProperty ip && property.getName().equals("age")) {
				return ip;
			}
		}
		return null;
	}

	private static int maxAge(IntegerProperty property) {
		return property.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
	}

	/** The lowest age among same-kind crops within 4 blocks on the same level, or null if there are none. */
	static Integer trailingNeighbourAge(ServerLevel level, BlockPos pos, Block block, IntegerProperty ageProperty) {
		Integer trailing = null;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int dx = -FIELD_RADIUS; dx <= FIELD_RADIUS; dx++) {
			for (int dz = -FIELD_RADIUS; dz <= FIELD_RADIUS; dz++) {
				if (dx == 0 && dz == 0) {
					continue;
				}
				cursor.set(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
				if (!level.isLoaded(cursor)) {
					continue;
				}
				BlockState other = level.getBlockState(cursor);
				if (other.is(block) && other.hasProperty(ageProperty)) {
					int age = other.getValue(ageProperty);
					trailing = trailing == null ? age : Math.min(trailing, age);
				}
			}
		}
		return trailing;
	}
}
