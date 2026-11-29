package com.colbycraft.progression;

import com.colbycraft.ColbyCraft;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Dying:
 * <ul>
 * <li>Gear is kept: weapons, tools, armor, shields, bows, crossbows, tridents,
 *     elytra, maces, fishing rods, spyglasses, shears, flint and steel, brushes,
 *     the two "on a stick" items, and arrows. They go back into the inventory on
 *     respawn, and any overflow is dropped. Everything else drops as usual.
 *     Kept gear waits on the player's own saved data, so quitting on the death
 *     screen or a restart doesn't lose it.</li>
 * <li>XP: no orbs drop. The player loses a flat 3 levels (floored at 0) and
 *     progress into the level resets.</li>
 * <li>Items dropped by a player's death take 10 minutes to despawn instead of 5.</li>
 * </ul>
 */
public final class DeathRules {
	private DeathRules() {
	}

	public static final int LEVELS_LOST = 3;

	public static final AttachmentType<List<ItemStack>> KEPT_GEAR = AttachmentRegistry.create(ColbyCraft.id("kept_gear"),
		builder -> builder.persistent(ItemStack.CODEC.listOf()).copyOnDeath());

	private static final Set<String> GEAR_ITEMS = Set.of(
		"trident", "bow", "arrow", "spectral_arrow", "tipped_arrow", "crossbow", "shield", "elytra", "mace",
		"fishing_rod", "spyglass", "shears", "flint_and_steel", "brush", "carrot_on_a_stick", "warped_fungus_on_a_stick");
	private static final String[] GEAR_SUFFIXES = {
		"_sword", "_spear", "_pickaxe", "_axe", "_hoe", "_shovel", "_helmet", "_chestplate", "_leggings", "_boots"};

	/** True while a player's death drops are being spawned, so they can be given the longer lifetime. */
	public static boolean droppingDeathLoot;

	public static void register() {
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) {
				newPlayer.setExperienceLevels(Math.max(0, oldPlayer.experienceLevel - LEVELS_LOST));
				newPlayer.experienceProgress = 0.0F;
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> restore(newPlayer));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (handler.player.isAlive()) {
				restore(handler.player);
			}
		});
	}

	public static boolean isGear(ItemStack stack) {
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (GEAR_ITEMS.contains(path)) {
			return true;
		}
		for (String suffix : GEAR_SUFFIXES) {
			if (path.endsWith(suffix)) {
				return true;
			}
		}
		return false;
	}

	/** Takes the gear out of a dying player's inventory before vanilla drops the rest. */
	public static void keepGear(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		List<ItemStack> kept = new ArrayList<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			// Curse of Vanishing still destroys an item; vanilla removes those right after this.
			if (!stack.isEmpty() && isGear(stack) && !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
				kept.add(inventory.removeItemNoUpdate(i));
			}
		}
		if (!kept.isEmpty()) {
			List<ItemStack> existing = player.getAttached(KEPT_GEAR);
			if (existing != null) {
				kept.addAll(0, existing);
			}
			player.setAttached(KEPT_GEAR, kept);
		}
	}

	private static void restore(ServerPlayer player) {
		List<ItemStack> kept = player.getAttached(KEPT_GEAR);
		if (kept == null) {
			return;
		}
		player.removeAttached(KEPT_GEAR);
		for (ItemStack stack : kept) {
			ItemStack copy = stack.copy();
			if (!player.getInventory().add(copy) && !copy.isEmpty()) {
				player.drop(copy, false, net.minecraft.util.Prediction.SERVER_ONLY);
			}
		}
	}
}
