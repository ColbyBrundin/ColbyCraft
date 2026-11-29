package com.colbycraft.world;

import com.colbycraft.ModSounds;
import com.colbycraft.util.Scheduler;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * The Ender Dragon fight:
 * <ul>
 * <li>Crystals come back. Every 30 seconds while a dragon is alive, if any
 *     pillar is missing its End Crystal, one empty pillar (chosen at random)
 *     gets a new crystal on its bedrock. Pillars whose bedrock is gone, and
 *     pillars in unloaded chunks, are skipped.</li>
 * <li>When a player destroys a crystal by hand or with their own projectile,
 *     one random Enderman within 64 blocks that isn't already after them turns
 *     on them.</li>
 * <li>A player who arrives in the End while a dragon is alive hears a custom
 *     clip, played to them only. The dragon is looked for every half second
 *     for 5 seconds, since it may not be loaded yet.</li>
 * </ul>
 */
public final class DragonFight {
	private DragonFight() {
	}

	static final int RESPAWN_INTERVAL_TICKS = 30 * 20;
	static final int PILLAR_COUNT = 10;
	static final double PILLAR_CIRCLE_RADIUS = 42.0;
	static final double ENDERMAN_RANGE = 64.0;
	static final int ARRIVAL_CHECK_INTERVAL_TICKS = 10;
	static final int ARRIVAL_CHECKS = 10;

	private static final Integer[] PILLAR_TOPS = new Integer[PILLAR_COUNT];

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (Scheduler.now() % RESPAWN_INTERVAL_TICKS == 0) {
				respawnOneCrystal(server);
			}
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> arrive(player, 1));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> arrive(handler.player, 1));
	}

	public static boolean dragonAlive(ServerLevel end) {
		for (EnderDragon dragon : end.getDragons()) {
			if (dragon.isAlive()) {
				return true;
			}
		}
		return false;
	}

	private static void arrive(ServerPlayer player, int attempt) {
		if (player.hasDisconnected() || player.level().dimension() != Level.END) {
			return;
		}
		ServerLevel end = (ServerLevel) player.level();
		if (dragonAlive(end)) {
			player.connection.send(new ClientboundSoundPacket(ModSounds.END_DRAGON_ALIVE, SoundSource.MASTER,
				player.getX(), player.getEyeY(), player.getZ(), 1.0F, 1.0F, player.getRandom().nextLong()));
			return;
		}
		if (attempt < ARRIVAL_CHECKS) {
			Scheduler.later(ARRIVAL_CHECK_INTERVAL_TICKS, () -> arrive(player, attempt + 1));
		}
	}

	public static void respawnOneCrystal(MinecraftServer server) {
		ServerLevel end = server.getLevel(Level.END);
		if (end == null || !dragonAlive(end)) {
			return;
		}
		List<BlockPos> empty = new ArrayList<>();
		for (int i = 0; i < PILLAR_COUNT; i++) {
			BlockPos spot = crystalSpot(end, i);
			if (spot != null && end.getEntitiesOfClass(EndCrystal.class, new AABB(spot).inflate(1.0)).isEmpty()) {
				empty.add(spot);
			}
		}
		if (empty.isEmpty()) {
			return;
		}
		BlockPos spot = empty.get(end.getRandom().nextInt(empty.size()));
		EndCrystal crystal = new EndCrystal(end, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
		crystal.setShowBottom(true);
		end.addFreshEntity(crystal);
	}

	/** The block above pillar {@code index}'s bedrock cap, or null if its chunk is unloaded or the cap is gone. */
	static BlockPos crystalSpot(ServerLevel end, int index) {
		double angle = 2.0 * (-Math.PI + (Math.PI / 10.0) * index);
		int x = Mth.floor(PILLAR_CIRCLE_RADIUS * Math.cos(angle));
		int z = Mth.floor(PILLAR_CIRCLE_RADIUS * Math.sin(angle));
		if (!end.hasChunk(x >> 4, z >> 4)) {
			return null;
		}
		Integer top = PILLAR_TOPS[index];
		if (top == null || !isPillarTop(end, x, top, z)) {
			top = null;
			for (int y = end.getMaxY(); y > end.getMinY(); y--) {
				if (isPillarTop(end, x, y, z)) {
					top = y;
					break;
				}
			}
			PILLAR_TOPS[index] = top;
		}
		return top == null ? null : new BlockPos(x, top + 1, z);
	}

	private static boolean isPillarTop(ServerLevel level, int x, int y, int z) {
		return level.getBlockState(new BlockPos(x, y, z)).is(Blocks.BEDROCK)
			&& level.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.OBSIDIAN);
	}

	public static void onCrystalDestroyed(ServerLevel level, DamageSource source) {
		Player player = destroyer(source);
		if (player == null) {
			return;
		}
		Enderman chosen = pickEnderman(level, player);
		if (chosen != null) {
			chosen.setTarget(player);
		}
	}

	/** The player who destroyed a crystal by hand or with their own projectile. Explosions don't count. */
	public static Player destroyer(DamageSource source) {
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			return null;
		}
		Entity direct = source.getDirectEntity();
		if (direct instanceof Player p) {
			return p;
		}
		if (direct instanceof Projectile && source.getEntity() instanceof Player p) {
			return p;
		}
		return null;
	}

	/** A random Enderman within 64 blocks of the player that isn't already after them. */
	public static Enderman pickEnderman(ServerLevel level, Player player) {
		List<Enderman> candidates = level.getEntitiesOfClass(Enderman.class, player.getBoundingBox().inflate(ENDERMAN_RANGE),
			e -> e.isAlive() && e.getTarget() != player && e.distanceToSqr(player) <= ENDERMAN_RANGE * ENDERMAN_RANGE);
		return candidates.isEmpty() ? null : candidates.get(level.getRandom().nextInt(candidates.size()));
	}
}
