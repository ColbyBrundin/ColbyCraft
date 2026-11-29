package com.colbycraft.progression;

import com.colbycraft.util.Scheduler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Every recipe unlocks in the recipe book as soon as a player holds one of each
 * of its different ingredients at the same time: vanilla's, the datapack's and
 * the mod's. Quantity doesn't matter, so one cobblestone unlocks the furnace.
 * This is on top of vanilla's own unlocks, so a recipe shows up at whichever
 * comes first. Special recipes with no fixed ingredients (fireworks, map
 * copying, armor dyeing and so on) are left to vanilla. Checked when a player
 * joins, the tick after their inventory changes, and after /reload.
 */
public final class RecipeDiscovery {
	private RecipeDiscovery() {
	}

	private record Entry(RecipeHolder<?> holder, List<Ingredient> ingredients) {
	}

	private static final List<Entry> INDEX = new ArrayList<>();
	private static final Map<UUID, Integer> LAST_INVENTORY_CHANGE = new HashMap<>();

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(RecipeDiscovery::rebuild);
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
			rebuild(server);
			server.getPlayerList().getPlayers().forEach(RecipeDiscovery::sweep);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Scheduler.later(1, () -> sweep(handler.player)));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_INVENTORY_CHANGE.remove(handler.player.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				int changes = player.getInventory().getTimesChanged();
				Integer last = LAST_INVENTORY_CHANGE.put(player.getUUID(), changes);
				if (last != null && last != changes) {
					sweep(player);
				}
			}
		});
	}

	static void rebuild(MinecraftServer server) {
		INDEX.clear();
		for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
			PlacementInfo placement = holder.value().placementInfo();
			if (placement.isImpossibleToPlace()) {
				continue;
			}
			List<Ingredient> distinct = new ArrayList<>();
			for (Ingredient ingredient : placement.ingredients()) {
				if (!distinct.contains(ingredient)) {
					distinct.add(ingredient);
				}
			}
			if (!distinct.isEmpty()) {
				INDEX.add(new Entry(holder, distinct));
			}
		}
	}

	public static int sweep(ServerPlayer player) {
		if (INDEX.isEmpty() && player.level().getServer() != null) {
			rebuild(player.level().getServer());
		}
		Inventory inventory = player.getInventory();
		List<ItemStack> held = new ArrayList<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty()) {
				held.add(stack);
			}
		}
		if (held.isEmpty()) {
			return 0;
		}
		List<RecipeHolder<?>> unlock = new ArrayList<>();
		for (Entry entry : INDEX) {
			if (player.getRecipeBook().contains(entry.holder().id())) {
				continue;
			}
			if (holdsAll(entry.ingredients(), held)) {
				unlock.add(entry.holder());
			}
		}
		return unlock.isEmpty() ? 0 : player.awardRecipes(unlock);
	}

	private static boolean holdsAll(List<Ingredient> ingredients, List<ItemStack> held) {
		for (Ingredient ingredient : ingredients) {
			boolean found = false;
			for (ItemStack stack : held) {
				if (ingredient.test(stack)) {
					found = true;
					break;
				}
			}
			if (!found) {
				return false;
			}
		}
		return true;
	}
}
