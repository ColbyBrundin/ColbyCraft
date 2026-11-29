package com.colbycraft.test;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;

public final class TestUtil {
	private TestUtil() {
	}

	public static Holder<Enchantment> enchantment(GameTestHelper helper, String id) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
			.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(id)));
	}

	/** Fails unless {@code actual} is within {@code tolerance} of {@code expected}. */
	public static void assertNear(GameTestHelper helper, double actual, double expected, double tolerance, String what) {
		helper.assertTrue(Math.abs(actual - expected) <= tolerance,
			what + ": expected " + expected + " +/- " + tolerance + ", got " + actual);
	}
}
