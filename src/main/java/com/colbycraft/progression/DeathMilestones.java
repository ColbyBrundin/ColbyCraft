package com.colbycraft.progression;

import com.colbycraft.util.Scheduler;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * "Dying Grace" at 40 deaths and "Great Scott!" at 200. The count comes from
 * any scoreboard objective with the deathCount criterion, whatever it's called
 * (the highest if there are several), so it agrees with a death counter
 * players already see. With no such objective, it uses the player's deaths
 * statistic. Checked a tick after each death and on joining, so anyone already
 * past a milestone earns it on the way in.
 */
public final class DeathMilestones {
	private DeathMilestones() {
	}

	private record Milestone(int deaths, String advancement) {
	}

	private static final List<Milestone> MILESTONES = List.of(new Milestone(40, "dying_grace"), new Milestone(200, "great_scott"));

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) {
				Scheduler.later(1, () -> check(player));
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Scheduler.later(1, () -> check(handler.player)));
	}

	static void check(ServerPlayer player) {
		if (player.hasDisconnected()) {
			return;
		}
		int deaths = deathCount(player);
		for (Milestone m : MILESTONES) {
			if (deaths >= m.deaths()) {
				Advancements.award(player, m.advancement());
			}
		}
	}

	public static int deathCount(ServerPlayer player) {
		Scoreboard scoreboard = player.level().getServer().getScoreboard();
		int best = -1;
		for (Objective objective : scoreboard.getObjectives()) {
			if (objective.getCriteria() != ObjectiveCriteria.DEATH_COUNT) {
				continue;
			}
			ReadOnlyScoreInfo info = scoreboard.getPlayerScoreInfo(player, objective);
			if (info != null && info.value() > best) {
				best = info.value();
			}
		}
		return best >= 0 ? best : player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
	}
}
