package com.colbycraft.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantable;

/**
 * Changes to vanilla items' default components: durability, weapon damage and
 * speed, food saturation, and enchantability for wolf armor. Each changed item
 * is simply different from the moment it exists, with native tooltips. The Paper
 * plugin had to rewrite each stack as it showed up instead.
 */
public final class ItemDefaults {
	private ItemDefaults() {
	}

	/** New max durability. Gold gear is unchanged. */
	public static final Map<Item, Integer> DURABILITY = Map.ofEntries(
		Map.entry(Items.IRON_SWORD, 400), Map.entry(Items.IRON_PICKAXE, 400), Map.entry(Items.IRON_AXE, 400),
		Map.entry(Items.IRON_SHOVEL, 400), Map.entry(Items.IRON_HOE, 400),
		Map.entry(Items.IRON_HELMET, 240), Map.entry(Items.IRON_CHESTPLATE, 330),
		Map.entry(Items.IRON_LEGGINGS, 310), Map.entry(Items.IRON_BOOTS, 275),
		Map.entry(Items.DIAMOND_SWORD, 2000), Map.entry(Items.DIAMOND_PICKAXE, 2000), Map.entry(Items.DIAMOND_AXE, 2000),
		Map.entry(Items.DIAMOND_SHOVEL, 2000), Map.entry(Items.DIAMOND_HOE, 2000),
		Map.entry(Items.DIAMOND_HELMET, 500), Map.entry(Items.DIAMOND_CHESTPLATE, 700),
		Map.entry(Items.DIAMOND_LEGGINGS, 650), Map.entry(Items.DIAMOND_BOOTS, 575),
		Map.entry(Items.NETHERITE_SWORD, 4000), Map.entry(Items.NETHERITE_SPEAR, 4000), Map.entry(Items.NETHERITE_PICKAXE, 4000),
		Map.entry(Items.NETHERITE_AXE, 4000), Map.entry(Items.NETHERITE_SHOVEL, 4000), Map.entry(Items.NETHERITE_HOE, 4000),
		Map.entry(Items.NETHERITE_HELMET, 850), Map.entry(Items.NETHERITE_CHESTPLATE, 1000),
		Map.entry(Items.NETHERITE_LEGGINGS, 950), Map.entry(Items.NETHERITE_BOOTS, 900),
		Map.entry(Items.TRIDENT, 400),
		// Wolf armor's crack stages are fractions of max durability, so they scale with it,
		// and so does an Armadillo Scute's repair (16 instead of 8).
		Map.entry(Items.WOLF_ARMOR, 128)
	);

	/** Total attack damage and attack speed a player has with the item in hand. */
	public record WeaponStats(double damage, double speed) {
	}

	public static final Map<Item, WeaponStats> WEAPON_STATS = Map.ofEntries(
		Map.entry(Items.COPPER_AXE, new WeaponStats(7.0, 0.9)),
		Map.entry(Items.IRON_AXE, new WeaponStats(7.0, 1.0)),
		Map.entry(Items.IRON_HOE, new WeaponStats(1.0, 2.0)),
		Map.entry(Items.STONE_AXE, new WeaponStats(7.0, 0.9)),
		Map.entry(Items.DIAMOND_SWORD, new WeaponStats(8.0, 1.6)),
		Map.entry(Items.DIAMOND_PICKAXE, new WeaponStats(6.0, 1.2)),
		Map.entry(Items.DIAMOND_SHOVEL, new WeaponStats(6.5, 1.0)),
		Map.entry(Items.DIAMOND_SPEAR, new WeaponStats(5.0, 0.95)),
		Map.entry(Items.NETHERITE_SWORD, new WeaponStats(9.0, 1.6)),
		Map.entry(Items.NETHERITE_PICKAXE, new WeaponStats(7.0, 1.2)),
		Map.entry(Items.NETHERITE_SHOVEL, new WeaponStats(7.5, 1.0)),
		Map.entry(Items.NETHERITE_SPEAR, new WeaponStats(6.0, 0.87))
	);

	/** Player base values that the item modifiers add to. */
	public static final double PLAYER_BASE_DAMAGE = 1.0;
	public static final double PLAYER_BASE_SPEED = 4.0;

	/** Saturation is doubled. Nutrition (hunger restored) is unchanged. */
	public static final Set<Item> DOUBLED_SATURATION = Set.of(
		Items.BEEF, Items.COOKED_BEEF, Items.PORKCHOP, Items.COOKED_PORKCHOP,
		Items.CHICKEN, Items.COOKED_CHICKEN, Items.MUTTON, Items.COOKED_MUTTON,
		Items.RABBIT, Items.COOKED_RABBIT, Items.CARROT, Items.POTATO, Items.BAKED_POTATO,
		Items.BEETROOT, Items.MELON_SLICE, Items.BREAD
	);

	/** Iron armor's enchantability, so wolf armor gets the same table odds. */
	public static final int WOLF_ARMOR_ENCHANTABILITY = 9;

	public static void register() {
		DefaultItemComponentEvents.MODIFY.register(context -> {
			DURABILITY.forEach((item, max) -> context.modify(item, (builder, lookup, i) -> builder.set(DataComponents.MAX_DAMAGE, max)));

			WEAPON_STATS.forEach((item, stats) -> context.modify(item, (builder, lookup, i) -> {
				ItemAttributeModifiers current = builder.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
				builder.set(DataComponents.ATTRIBUTE_MODIFIERS, withWeaponStats(current, stats));
			}));

			DOUBLED_SATURATION.forEach(item -> context.modify(item, (builder, lookup, i) -> {
				FoodProperties food = builder.get(DataComponents.FOOD);
				if (food != null) {
					builder.set(DataComponents.FOOD, new FoodProperties(food.nutrition(), food.saturation() * 2.0F, food.canAlwaysEat()));
				}
			}));

			context.modify(Items.WOLF_ARMOR, (builder, lookup, i) -> builder.set(DataComponents.ENCHANTABLE, new Enchantable(WOLF_ARMOR_ENCHANTABILITY)));
		});
	}

	/**
	 * Replaces the amounts of vanilla's own base_attack_damage and base_attack_speed
	 * modifiers and keeps everything else. Because vanilla's IDs are kept, the
	 * tooltip renders like an unmodified item's.
	 */
	static ItemAttributeModifiers withWeaponStats(ItemAttributeModifiers current, WeaponStats stats) {
		List<ItemAttributeModifiers.Entry> out = new ArrayList<>();
		for (ItemAttributeModifiers.Entry e : current.modifiers()) {
			AttributeModifier m = e.modifier();
			if (m.id().equals(Item.BASE_ATTACK_DAMAGE_ID)) {
				m = new AttributeModifier(m.id(), stats.damage() - PLAYER_BASE_DAMAGE, m.operation());
			} else if (m.id().equals(Item.BASE_ATTACK_SPEED_ID)) {
				m = new AttributeModifier(m.id(), stats.speed() - PLAYER_BASE_SPEED, m.operation());
			}
			out.add(new ItemAttributeModifiers.Entry(e.attribute(), m, e.slot(), e.display()));
		}
		return new ItemAttributeModifiers(out);
	}
}
