package com.colbycraft.world;

import com.colbycraft.mixin.ServerLevelInvoker;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * During a thunderstorm, each loaded chunk gets a second, independent
 * 1-in-100,000 strike roll every tick, on top of vanilla's own. That roughly
 * doubles the strike rate. Like vanilla's, a strike goes to the nearest exposed
 * lightning rod within 128 blocks, or otherwise to the highest block in a
 * random column of the chunk. Both the rain and thunder flags must be set.
 */
public final class Lightning {
	private Lightning() {
	}

	public static final int STRIKE_CHANCE_DENOMINATOR = 100_000;

	public static void extraRoll(ServerLevel level, LevelChunk chunk) {
		if (!level.isThundering() || !level.isRaining()) {
			return;
		}
		if (level.getRandom().nextInt(STRIKE_CHANCE_DENOMINATOR) != 0) {
			return;
		}
		strikeIn(level, chunk.getPos());
	}

	public static LightningBolt strikeIn(ServerLevel level, ChunkPos chunk) {
		int x = chunk.getMinBlockX() + level.getRandom().nextInt(16);
		int z = chunk.getMinBlockZ() + level.getRandom().nextInt(16);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		BlockPos target = new BlockPos(x, y, z);
		Optional<BlockPos> rod = ((ServerLevelInvoker) level).colbycraft$findLightningRod(target);
		if (rod.isPresent()) {
			target = rod.get();
		}
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT);
		if (bolt == null) {
			return null;
		}
		bolt.snapTo(Vec3.atBottomCenterOf(target));
		level.addFreshEntity(bolt);
		return bolt;
	}
}
