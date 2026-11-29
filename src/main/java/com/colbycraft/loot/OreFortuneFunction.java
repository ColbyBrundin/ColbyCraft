package com.colbycraft.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Replaces vanilla's {@code ore_drops} Fortune formula on ore blocks and amethyst
 * clusters. It multiplies the drop by a value from a fixed table:
 *
 * <pre>
 *   Fortune I    1x 60%, 2x 40%                 (vanilla 1x 66.7%, 2x 33.3%)
 *   Fortune II   1x 40%, 2x 50%, 3x 10%         (vanilla 1x 50%, 2x 25%, 3x 25%)
 *   Fortune III  1x 20%, 2x 60%, 3x 10%, 4x 10% (vanilla 1x 40%, then 20% each)
 * </pre>
 *
 * The table is flatter in the middle and less swingy at the top. Levels above
 * III, which only commands can give, use vanilla's formula.
 */
public class OreFortuneFunction extends LootItemConditionalFunction {
	public static final MapCodec<OreFortuneFunction> MAP_CODEC = RecordCodecBuilder.mapCodec(
		i -> commonFields(i)
			.and(Enchantment.CODEC.fieldOf("enchantment").forGetter(f -> f.enchantment))
			.apply(i, OreFortuneFunction::new)
	);

	/** Cumulative chance of each multiplier (1x, 2x, ...) per Fortune level. */
	static final double[][] CUMULATIVE = {
		{0.60, 1.00},
		{0.40, 0.90, 1.00},
		{0.20, 0.80, 0.90, 1.00},
	};

	private final Holder<Enchantment> enchantment;

	private OreFortuneFunction(Optional<Holder<LootItemCondition>> condition, Holder<Enchantment> enchantment) {
		super(condition);
		this.enchantment = enchantment;
	}

	@Override
	public MapCodec<OreFortuneFunction> codec() {
		return MAP_CODEC;
	}

	@Override
	public Set<ContextKey<?>> getReferencedContextParams() {
		return Set.of(LootContextParams.TOOL);
	}

	@Override
	public ItemStack run(ItemStack stack, LootContext context) {
		ItemInstance tool = context.getOptional(LootContextParams.TOOL);
		if (tool != null) {
			int level = EnchantmentHelper.getItemEnchantmentLevel(enchantment, tool);
			stack.setCount(stack.getCount() * multiplier(context.getRandom(), level));
		}
		return stack;
	}

	public static int multiplier(RandomSource random, int level) {
		if (level <= 0) {
			return 1;
		}
		if (level <= CUMULATIVE.length) {
			double roll = random.nextDouble();
			double[] table = CUMULATIVE[level - 1];
			for (int i = 0; i < table.length; i++) {
				if (roll < table[i]) {
					return i + 1;
				}
			}
			return table.length;
		}
		// Vanilla's ore_drops above Fortune III.
		return Math.max(0, random.nextInt(level + 2) - 1) + 1;
	}
}
