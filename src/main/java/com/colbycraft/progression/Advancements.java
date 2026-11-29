package com.colbycraft.progression;

import com.colbycraft.ColbyCraft;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.level.ServerPlayer;

/** Awards the mod's code-driven advancements (the ones with an "impossible" criterion). */
public final class Advancements {
	private Advancements() {
	}

	public static void award(ServerPlayer player, String path) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(ColbyCraft.id(path));
		if (holder == null) {
			ColbyCraft.LOGGER.warn("Unknown advancement colbycraft:{}", path);
			return;
		}
		AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
		for (String criterion : progress.getRemainingCriteria()) {
			player.getAdvancements().award(holder, criterion);
		}
	}

	public static boolean has(ServerPlayer player, String path) {
		AdvancementHolder holder = player.level().getServer().getAdvancements().get(ColbyCraft.id(path));
		return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
	}
}
