package com.colbycraft.items;

import com.colbycraft.ColbyCraft;
import com.colbycraft.world.LimitedVeinFeature;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;

/**
 * Ruby: a red gem with its ore, block, tools, weapons and armor. For now every
 * stat matches this mod's iron (see ItemDefaults), which RubyTests checks item
 * by item. The ore's placement is in data/colbycraft/worldgen.
 */
public final class Ruby {
	private Ruby() {
	}

	public static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM, ColbyCraft.id("ruby_tool_materials"));

	public static final Block ORE = block("ruby_ore", p -> new DropExperienceBlock(ConstantInt.of(0), p),
		BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(3.0F, 3.0F));
	public static final Block DEEPSLATE_ORE = block("deepslate_ruby_ore", p -> new DropExperienceBlock(ConstantInt.of(0), p),
		BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(4.5F, 3.0F)
			.sound(SoundType.DEEPSLATE));
	public static final Block BLOCK = block("ruby_block", Block::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.METAL));

	public static final Item ORE_ITEM = blockItem("ruby_ore", ORE);
	public static final Item DEEPSLATE_ORE_ITEM = blockItem("deepslate_ruby_ore", DEEPSLATE_ORE);
	public static final Item BLOCK_ITEM = blockItem("ruby_block", BLOCK);
	public static final Item GEM = item("ruby", new Item.Properties());

	/** Iron's, with this mod's 400 durability. */
	public static final ToolMaterial TOOL = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 400, 6.0F, 2.0F, 14, MATERIALS);
	public static final Item SWORD = item("ruby_sword", new Item.Properties().sword(TOOL, 3.0F, -2.4F));
	/** The mod leaves iron spears at vanilla's 250 durability, so this matches. */
	public static final Item SPEAR = item("ruby_spear",
		new Item.Properties().spear(TOOL, 0.95F, 0.95F, 0.6F, 2.5F, 11.0F, 6.75F, 5.1F, 11.25F, 4.6F).durability(250));
	public static final Item PICKAXE = item("ruby_pickaxe", new Item.Properties().pickaxe(TOOL, 1.0F, -2.8F));
	/** 7 damage at speed 1.0, as the mod's iron axe. */
	public static final Item AXE = item("ruby_axe", new Item.Properties().axe(TOOL, 4.0F, -3.0F));
	public static final Item SHOVEL = item("ruby_shovel", new Item.Properties().shovel(TOOL, 1.5F, -3.0F));
	/** Speed 2.0, as the mod's iron hoe. */
	public static final Item HOE = item("ruby_hoe", new Item.Properties().hoe(TOOL, -2.0F, -2.0F));

	public static final ArmorMaterial ARMOR = new ArmorMaterial(15,
		Map.of(ArmorType.BOOTS, 2, ArmorType.LEGGINGS, 5, ArmorType.CHESTPLATE, 6, ArmorType.HELMET, 2, ArmorType.BODY, 5),
		9, SoundEvents.ARMOR_EQUIP_DIAMOND, 0.0F, 0.0F, MATERIALS, ResourceKey.create(EquipmentAssets.ROOT_ID, ColbyCraft.id("ruby")));
	public static final Item HELMET = item("ruby_helmet", new Item.Properties().humanoidArmor(ARMOR, ArmorType.HELMET).durability(240));
	public static final Item CHESTPLATE = item("ruby_chestplate", new Item.Properties().humanoidArmor(ARMOR, ArmorType.CHESTPLATE).durability(330));
	public static final Item LEGGINGS = item("ruby_leggings", new Item.Properties().humanoidArmor(ARMOR, ArmorType.LEGGINGS).durability(310));
	public static final Item BOOTS = item("ruby_boots", new Item.Properties().humanoidArmor(ARMOR, ArmorType.BOOTS).durability(275));

	/** Everything, in creative-tab order. */
	public static final List<Item> ALL = List.of(ORE_ITEM, DEEPSLATE_ORE_ITEM, GEM, BLOCK_ITEM, SWORD, SPEAR, PICKAXE, AXE, SHOVEL, HOE,
		HELMET, CHESTPLATE, LEGGINGS, BOOTS);

	public static final ResourceKey<PlacedFeature> ORE_PLACED = ResourceKey.create(Registries.PLACED_FEATURE, ColbyCraft.id("ore_ruby"));

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ColbyCraft.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Item blockItem(String name, Block block) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ColbyCraft.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(key)));
	}

	private static Item item(String name, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ColbyCraft.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(properties.setId(key)));
	}

	public static void register() {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, ColbyCraft.id("limited_vein"), LimitedVeinFeature.MAP_CODEC);
		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES, ORE_PLACED);
	}
}
