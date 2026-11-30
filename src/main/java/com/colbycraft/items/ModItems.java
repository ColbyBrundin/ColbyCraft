package com.colbycraft.items;

import com.colbycraft.ColbyCraft;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * ColbyCraft's own items. In the plugin these were vanilla items (a Nether Star
 * and a Netherite Helmet) with their look and stats replaced. Here they are
 * real items, so nothing can mistake one for its old base item.
 */
public final class ModItems {
	private ModItems() {
	}

	public static final TagKey<Item> REPAIRS_WARDEN_ARMOR = TagKey.create(Registries.ITEM, ColbyCraft.id("repairs_warden_armor"));
	public static final ResourceKey<EquipmentAsset> WARDEN_ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID, ColbyCraft.id("warden"));

	public static final int WARDEN_HELMET_DURABILITY = 600;

	/**
	 * +2 armor and +1 toughness, with no knockback resistance. Enchantability is
	 * netherite's (15). Repaired with Echo Shards.
	 */
	public static final ArmorMaterial WARDEN = new ArmorMaterial(
		WARDEN_HELMET_DURABILITY / 11, Map.of(ArmorType.HELMET, 2), 15, SoundEvents.ARMOR_EQUIP_NETHERITE, 1.0F, 0.0F,
		REPAIRS_WARDEN_ARMOR, WARDEN_ASSET
	);

	/** Every Warden drops one. Explosions can't destroy it, the same as a Nether Star. */
	public static final Item WARDEN_HEART = register("warden_heart", Item::new, new Item.Properties()
		.rarity(Rarity.RARE)
		.component(DataComponents.LORE, lore("item.colbycraft.warden_heart.lore", 2))
		.delayedComponent(DataComponents.DAMAGE_RESISTANT, context -> new DamageResistant(context.getOrThrow(DamageTypeTags.IS_EXPLOSION))));

	public static final Item WARDEN_HELMET = register("warden_helmet", Item::new, new Item.Properties()
		.humanoidArmor(WARDEN, ArmorType.HELMET)
		.durability(WARDEN_HELMET_DURABILITY)
		.fireResistant()
		.rarity(Rarity.RARE)
		.component(DataComponents.LORE, lore("item.colbycraft.warden_helmet.lore", 4)));

	public static final ResourceKey<CreativeModeTab> TAB_KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, ColbyCraft.id("colbycraft"));

	private static ItemLore lore(String keyPrefix, int lines) {
		Component[] out = new Component[lines];
		for (int i = 0; i < lines; i++) {
			out[i] = Component.translatable(keyPrefix + "." + (i + 1)).withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false));
		}
		return new ItemLore(List.of(out));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ColbyCraft.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void register() {
		// Dark aqua names, as in the plugin. Set here because the item builder writes
		// its own plain name after any component given in the properties.
		DefaultItemComponentEvents.MODIFY.register(context -> {
			for (Item item : List.of(WARDEN_HEART, WARDEN_HELMET)) {
				context.modify(item, (builder, lookup, i) -> builder.set(DataComponents.ITEM_NAME,
					Component.translatable(i.getDescriptionId()).withStyle(ChatFormatting.DARK_AQUA)));
			}
		});
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.colbycraft"))
			.icon(() -> new ItemStack(WARDEN_HELMET))
			.displayItems((params, output) -> {
				output.accept(WARDEN_HEART);
				output.accept(WARDEN_HELMET);
				Ruby.ALL.forEach(output::accept);
			})
			.build());
	}
}
