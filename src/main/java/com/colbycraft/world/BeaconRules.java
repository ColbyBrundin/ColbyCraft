package com.colbycraft.world;

import com.colbycraft.ColbyCraft;
import com.colbycraft.items.Ruby;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Beacons:
 * <ul>
 * <li>Effects reach the full height of the world, bottom to build limit.</li>
 * <li>Radius: 10 plus the sum over the pyramid's blocks, rounded up. Iron and
 *     ruby add 0.3 per block, gold 0.5, emerald 0.7, diamond 2.0 and netherite 30.0.
 *     Only complete layers count. A full tier-4 netherite pyramid reaches every
 *     player in its dimension.</li>
 * <li>Radius is a square measured from the beacon block's edges to the
 *     player's hitbox, like vanilla's.</li>
 * <li>Everything else is vanilla: every 4 seconds, 9 + 2 x tier seconds long,
 *     the secondary or level II at tier 4, and the beam must reach the sky.
 *     The beam check, cycle and menu are vanilla's own. Only who gets the
 *     effect has changed.</li>
 * <li>An active beacon force-loads its chunk, so it keeps working with nobody
 *     nearby. Like a spawn chunk, that chunk's mobs, crops and redstone keep
 *     running. A beacon that loses its base or beam lets the chunk go.
 *     Force-loading is saved by the game, so it survives restarts. Chunks the
 *     mod forced are remembered, so it never undoes a /forceload.</li>
 * </ul>
 */
public final class BeaconRules {
	private BeaconRules() {
	}

	public static final int MAX_TIER = 4;
	public static final int BASE_RADIUS = 10;
	static final double PLAYER_HALF_WIDTH = 0.3;
	static final Map<Block, Integer> TENTHS_PER_BLOCK = Map.of(
		Blocks.IRON_BLOCK, 3, Ruby.BLOCK, 3, Blocks.GOLD_BLOCK, 5, Blocks.EMERALD_BLOCK, 7, Blocks.DIAMOND_BLOCK, 20, Blocks.NETHERITE_BLOCK, 300);

	/** Chunks (packed ChunkPos) this mod force-loaded for a beacon, per level. */
	public static final AttachmentType<List<Long>> FORCED_BY_BEACONS = AttachmentRegistry.create(ColbyCraft.id("beacon_forced_chunks"),
		builder -> builder.persistent(Codec.LONG.listOf()));

	public record Pyramid(int tier, int radius, boolean wholeDimension) {
	}

	public static Pyramid scan(Level level, BlockPos beacon) {
		int tier = 0, tenths = 0;
		boolean allNetherite = true;
		for (int layer = 1; layer <= MAX_TIER; layer++) {
			int y = beacon.getY() - layer;
			if (y < level.getMinY()) {
				break;
			}
			int layerTenths = 0;
			boolean layerNetherite = true, complete = true;
			for (int x = beacon.getX() - layer; x <= beacon.getX() + layer && complete; x++) {
				for (int z = beacon.getZ() - layer; z <= beacon.getZ() + layer; z++) {
					var state = level.getBlockState(new BlockPos(x, y, z));
					if (!state.is(BlockTags.BEACON_BASE_BLOCKS)) {
						complete = false;
						break;
					}
					layerTenths += TENTHS_PER_BLOCK.getOrDefault(state.getBlock(), 0);
					layerNetherite &= state.is(Blocks.NETHERITE_BLOCK);
				}
			}
			if (!complete) {
				break;
			}
			tier = layer;
			tenths += layerTenths;
			allNetherite &= layerNetherite;
		}
		return new Pyramid(tier, BASE_RADIUS + (tenths + 9) / 10, tier == MAX_TIER && allNetherite);
	}

	/** Replaces vanilla's applyEffects. Vanilla calls it every 80 ticks while the beacon is active. */
	public static void applyEffects(Level level, BlockPos pos, int levels, Holder<MobEffect> primary, Holder<MobEffect> secondary) {
		if (level.isClientSide() || primary == null) {
			return;
		}
		Pyramid pyramid = scan(level, pos);
		int tier = Math.max(1, Math.min(levels, pyramid.tier()));
		int duration = (9 + tier * 2) * 20;
		int amplifier = tier >= MAX_TIER && Objects.equals(primary, secondary) ? 1 : 0;
		boolean hasSecondary = tier >= MAX_TIER && secondary != null && !Objects.equals(primary, secondary);
		double minX = pos.getX() - pyramid.radius() - PLAYER_HALF_WIDTH, maxX = pos.getX() + 1 + pyramid.radius() + PLAYER_HALF_WIDTH;
		double minZ = pos.getZ() - pyramid.radius() - PLAYER_HALF_WIDTH, maxZ = pos.getZ() + 1 + pyramid.radius() + PLAYER_HALF_WIDTH;
		for (ServerPlayer player : ((ServerLevel) level).players()) {
			if (!player.isAlive()) {
				continue;
			}
			if (!pyramid.wholeDimension() && (player.getX() < minX || player.getX() > maxX || player.getZ() < minZ || player.getZ() > maxZ)) {
				continue;
			}
			player.addEffect(new MobEffectInstance(primary, duration, amplifier, true, true));
			if (hasSecondary) {
				player.addEffect(new MobEffectInstance(secondary, duration, 0, true, true));
			}
		}
	}

	/** Every 80 ticks: hold an active beacon's chunk loaded, and let an inactive one's go. */
	public static void updateHold(ServerLevel level, BlockPos pos, boolean active) {
		ChunkPos chunk = ChunkPos.containing(pos);
		long key = chunk.pack();
		Set<Long> ours = new HashSet<>(level.getAttachedOrElse(FORCED_BY_BEACONS, List.of()));
		if (active && !ours.contains(key)) {
			if (level.getForceLoadedChunks().contains(key)) {
				return;
			}
			level.setChunkForced(chunk.x(), chunk.z(), true);
			ours.add(key);
			level.setAttached(FORCED_BY_BEACONS, new ArrayList<>(ours));
		} else if (!active && ours.contains(key) && !anotherActiveBeacon(level, chunk, pos)) {
			release(level, chunk, ours);
		}
	}

	/**
	 * The beacon block is gone (not just unloaded): let its chunk go. It reads
	 * the block only from a chunk that is already loaded. During a save or
	 * unload, asking the level for the block would try to load the very chunk
	 * being unloaded and hang the server.
	 */
	public static void onRemoved(ServerLevel level, BlockPos pos) {
		ChunkPos chunk = ChunkPos.containing(pos);
		var loaded = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
		if (loaded == null || loaded.getBlockState(pos).is(Blocks.BEACON)) {
			return;
		}
		Set<Long> ours = new HashSet<>(level.getAttachedOrElse(FORCED_BY_BEACONS, List.of()));
		if (ours.contains(chunk.pack()) && !anotherActiveBeacon(level, chunk, pos)) {
			release(level, chunk, ours);
		}
	}

	private static void release(ServerLevel level, ChunkPos chunk, Set<Long> ours) {
		level.setChunkForced(chunk.x(), chunk.z(), false);
		ours.remove(chunk.pack());
		level.setAttached(FORCED_BY_BEACONS, new ArrayList<>(ours));
	}

	/** Two beacons can share a chunk; one going dark mustn't unload the other. */
	private static boolean anotherActiveBeacon(ServerLevel level, ChunkPos chunk, BlockPos except) {
		var lc = level.getChunkSource().getChunkNow(chunk.x(), chunk.z());
		if (lc == null) {
			return false;
		}
		for (var be : lc.getBlockEntities().values()) {
			if (be instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity beacon && !be.getBlockPos().equals(except)
				&& ((com.colbycraft.mixin.BeaconBlockEntityAccessor) beacon).colbycraft$levels() > 0) {
				return true;
			}
		}
		return false;
	}
}
