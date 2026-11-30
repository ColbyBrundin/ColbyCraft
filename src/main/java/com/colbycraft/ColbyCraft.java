package com.colbycraft;

import com.colbycraft.items.ItemDefaults;
import com.colbycraft.items.ModItems;
import com.colbycraft.items.Ruby;
import com.colbycraft.items.WardenHelmet;
import com.colbycraft.mobs.CreeperBrain;
import com.colbycraft.mobs.EndermanRules;
import com.colbycraft.mobs.PetRules;
import com.colbycraft.mobs.SkeletonRules;
import com.colbycraft.progression.DeathRules;
import com.colbycraft.progression.DeathMilestones;
import com.colbycraft.progression.RecipeDiscovery;
import com.colbycraft.progression.XpCap;
import com.colbycraft.util.Scheduler;
import com.colbycraft.world.AnimalRules;
import com.colbycraft.world.DragonFight;
import com.colbycraft.world.HeldTorchLight;
import com.colbycraft.world.LightDebug;
import com.colbycraft.world.SleepStreak;
import com.colbycraft.loot.OreFortuneFunction;
import com.colbycraft.net.WardenGlowPayload;
import com.colbycraft.recipe.AnySlotShapedRecipe;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ColbyCraft implements ModInitializer {
	public static final String MOD_ID = "colbycraft";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		// Registries
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("any_slot_shaped"), AnySlotShapedRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, id("ore_fortune"), OreFortuneFunction.MAP_CODEC);
		ModSounds.register();
		ModComponents.register();
		ModItems.register();
		Ruby.register();
		ItemDefaults.register();
		PayloadTypeRegistry.clientboundPlay().register(WardenGlowPayload.TYPE, WardenGlowPayload.CODEC);

		Scheduler.register();

		// Items
		WardenHelmet.register();

		// Mobs
		CreeperBrain.register();
		SkeletonRules.register();
		EndermanRules.register();
		PetRules.register();

		// Progression
		DeathRules.register();
		XpCap.register();
		RecipeDiscovery.register();
		DeathMilestones.register();

		// World
		DragonFight.register();
		SleepStreak.register();
		AnimalRules.register();
		HeldTorchLight.register();
		LightDebug.register();

		LOGGER.info("ColbyCraft initialised");
	}
}
