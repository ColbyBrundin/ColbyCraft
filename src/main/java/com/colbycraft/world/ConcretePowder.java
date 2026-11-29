package com.colbycraft.world;

import com.colbycraft.progression.Advancements;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A dropped or thrown stack of concrete powder that sits in water for 3 seconds
 * without a break becomes concrete of the same color, at the same count.
 * Leaving the water resets the wait. Whoever dropped or threw it earns
 * "Add Some Rebar!".
 */
public final class ConcretePowder {
	private ConcretePowder() {
	}

	public static final int TICKS_REQUIRED = 3 * 20;

	/** Advances one item entity's wait. Returns its new number of ticks in water. */
	public static int tick(ItemEntity item, int ticksInWater) {
		Item concrete = concreteFor(item.getItem());
		if (concrete == null || !item.isInWater()) {
			return 0;
		}
		if (++ticksInWater < TICKS_REQUIRED) {
			return ticksInWater;
		}
		item.setItem(new ItemStack(concrete, item.getItem().getCount()));
		if (item.getOwner() instanceof ServerPlayer thrower) {
			Advancements.award(thrower, "add_some_rebar");
		}
		return 0;
	}

	public static Item concreteFor(ItemStack stack) {
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (!id.getPath().endsWith("_concrete_powder")) {
			return null;
		}
		Identifier concrete = id.withPath(id.getPath().substring(0, id.getPath().length() - "_powder".length()));
		Item item = BuiltInRegistries.ITEM.getValue(concrete);
		return item == Items.AIR ? null : item;
	}
}
