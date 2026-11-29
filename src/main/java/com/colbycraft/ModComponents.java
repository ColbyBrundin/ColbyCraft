package com.colbycraft;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;

/** Custom item data components. */
public final class ModComponents {
	private ModComponents() {
	}

	/**
	 * The repair penalty: what material repairs at an anvil charge and raise.
	 * Vanilla's own repair_cost component is left to combining (books and
	 * merging two items). An item without this component has a repair penalty of 0.
	 */
	public static final DataComponentType<Integer> REPAIR_PENALTY = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		ColbyCraft.id("repair_penalty"),
		DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	/** Marks an item dropped by a player's death, so it gets a second despawn cycle (10 minutes in all). */
	public static final DataComponentType<Unit> DEATH_DROP = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
		ColbyCraft.id("death_drop"),
		DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());

	public static void register() {
		// Class load registers the fields above.
	}
}
