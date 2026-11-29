package com.colbycraft.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

/**
 * A shaped recipe where {@code count} of the cells marked {@code slot_key} must
 * hold the {@code replacement} ingredient instead, in any combination. The rest
 * of the {@code slot_key} cells keep their normal ingredient.
 *
 * <p>This is how gear made from iron, gold and diamond takes a block in place of
 * some of its ingots: a pickaxe is one block and two ingots, and the block can
 * go in any of the three ingot cells. It is one recipe and one recipe-book
 * entry. The Paper plugin needed one recipe per arrangement instead. The book
 * shows the first arrangement.
 *
 * <pre>{@code
 * { "type": "colbycraft:any_slot_shaped", "category": "equipment",
 *   "pattern": ["XXX", " # ", " # "], "key": {"X": "minecraft:diamond", "#": "minecraft:stick"},
 *   "slot_key": "X", "replacement": "minecraft:diamond_block", "count": 1,
 *   "result": {"id": "minecraft:diamond_pickaxe"} }
 * }</pre>
 */
public class AnySlotShapedRecipe extends NormalCraftingRecipe {
	private static final char BLOCK_SYMBOL = '\u0001';

	public static final MapCodec<AnySlotShapedRecipe> MAP_CODEC = RecordCodecBuilder.<AnySlotShapedRecipe>mapCodec(
		i -> i.group(
				Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
				CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
				ShapedRecipePattern.Data.MAP_CODEC.forGetter(r -> r.data),
				Codec.STRING.fieldOf("slot_key").forGetter(r -> String.valueOf(r.slotKey)),
				Ingredient.CODEC.fieldOf("replacement").forGetter(r -> r.replacement),
				Codec.intRange(1, 9).fieldOf("count").forGetter(r -> r.count),
				ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result)
			)
			.apply(i, AnySlotShapedRecipe::new)
	).validate(AnySlotShapedRecipe::validate);

	/** Recipes stopped being synced to clients wholesale; this exists only because the serializer record wants one. */
	public static final StreamCodec<RegistryFriendlyByteBuf, AnySlotShapedRecipe> STREAM_CODEC = StreamCodec.of(
		(buf, r) -> {
			Recipe.CommonInfo.STREAM_CODEC.encode(buf, r.commonInfo);
			CraftingRecipe.CraftingBookInfo.STREAM_CODEC.encode(buf, r.bookInfo);
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, r.data.pattern());
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, Ingredient.CONTENTS_STREAM_CODEC)
				.encode(buf, toStringKeys(r.data.key()));
			ByteBufCodecs.STRING_UTF8.encode(buf, String.valueOf(r.slotKey));
			Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.replacement);
			ByteBufCodecs.VAR_INT.encode(buf, r.count);
			ItemStackTemplate.STREAM_CODEC.encode(buf, r.result);
		},
		buf -> {
			Recipe.CommonInfo common = Recipe.CommonInfo.STREAM_CODEC.decode(buf);
			CraftingRecipe.CraftingBookInfo book = CraftingRecipe.CraftingBookInfo.STREAM_CODEC.decode(buf);
			List<String> pattern = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf);
			Map<String, Ingredient> key = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, Ingredient.CONTENTS_STREAM_CODEC).decode(buf);
			String slotKey = ByteBufCodecs.STRING_UTF8.decode(buf);
			Ingredient replacement = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
			int count = ByteBufCodecs.VAR_INT.decode(buf);
			ItemStackTemplate result = ItemStackTemplate.STREAM_CODEC.decode(buf);
			Map<Character, Ingredient> charKey = new HashMap<>();
			key.forEach((k, v) -> charKey.put(k.charAt(0), v));
			return new AnySlotShapedRecipe(common, book, new ShapedRecipePattern.Data(charKey, pattern), slotKey, replacement, count, result);
		}
	);

	public static final RecipeSerializer<AnySlotShapedRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private final ShapedRecipePattern.Data data;
	private final char slotKey;
	private final Ingredient replacement;
	private final int count;
	private final ItemStackTemplate result;
	private final List<ShapedRecipePattern> variants;

	public AnySlotShapedRecipe(
		Recipe.CommonInfo commonInfo,
		CraftingRecipe.CraftingBookInfo bookInfo,
		ShapedRecipePattern.Data data,
		String slotKey,
		Ingredient replacement,
		int count,
		ItemStackTemplate result
	) {
		super(commonInfo, bookInfo);
		this.data = data;
		this.slotKey = slotKey.isEmpty() ? ' ' : slotKey.charAt(0);
		this.replacement = replacement;
		this.count = count;
		this.result = result;
		this.variants = buildVariants();
	}

	private static DataResult<AnySlotShapedRecipe> validate(AnySlotShapedRecipe r) {
		if (!r.data.key().containsKey(r.slotKey)) {
			return DataResult.error(() -> "slot_key '" + r.slotKey + "' is not in the key");
		}
		if (r.variants.isEmpty()) {
			return DataResult.error(() -> "pattern has fewer than " + r.count + " '" + r.slotKey + "' cells");
		}
		return DataResult.success(r);
	}

	/** Every way of putting the replacement into {@code count} of the slot-key cells. */
	private List<ShapedRecipePattern> buildVariants() {
		List<int[]> cells = new ArrayList<>();
		List<String> rows = data.pattern();
		for (int r = 0; r < rows.size(); r++) {
			for (int c = 0; c < rows.get(r).length(); c++) {
				if (rows.get(r).charAt(c) == slotKey) {
					cells.add(new int[]{r, c});
				}
			}
		}
		List<ShapedRecipePattern> out = new ArrayList<>();
		if (cells.size() < count || !data.key().containsKey(slotKey)) {
			return out;
		}
		Map<Character, Ingredient> key = new HashMap<>(data.key());
		key.put(BLOCK_SYMBOL, replacement);
		for (List<int[]> combo : combinations(cells, count)) {
			char[][] grid = new char[rows.size()][];
			for (int r = 0; r < rows.size(); r++) {
				grid[r] = rows.get(r).toCharArray();
			}
			for (int[] cell : combo) {
				grid[cell[0]][cell[1]] = BLOCK_SYMBOL;
			}
			List<String> pattern = new ArrayList<>();
			for (char[] row : grid) {
				pattern.add(new String(row));
			}
			// Drop the slot key from the key if every one of its cells was replaced.
			Map<Character, Ingredient> variantKey = new HashMap<>(key);
			if (pattern.stream().noneMatch(s -> s.indexOf(slotKey) >= 0)) {
				variantKey.remove(slotKey);
			}
			out.add(ShapedRecipePattern.of(variantKey, pattern));
		}
		return out;
	}

	private static List<List<int[]>> combinations(List<int[]> items, int k) {
		List<List<int[]>> out = new ArrayList<>();
		combine(items, k, 0, new ArrayList<>(), out);
		return out;
	}

	private static void combine(List<int[]> items, int k, int start, List<int[]> current, List<List<int[]>> out) {
		if (current.size() == k) {
			out.add(new ArrayList<>(current));
			return;
		}
		for (int i = start; i < items.size(); i++) {
			current.add(items.get(i));
			combine(items, k, i + 1, current, out);
			current.removeLast();
		}
	}

	private static HashMap<String, Ingredient> toStringKeys(Map<Character, Ingredient> key) {
		HashMap<String, Ingredient> out = new HashMap<>();
		key.forEach((k, v) -> out.put(String.valueOf(k), v));
		return out;
	}

	/** The arrangement shown in the recipe book. */
	public ShapedRecipePattern displayPattern() {
		return variants.getFirst();
	}

	public List<ShapedRecipePattern> variants() {
		return variants;
	}

	@Override
	public RecipeSerializer<AnySlotShapedRecipe> getSerializer() {
		return SERIALIZER;
	}

	@Override
	protected PlacementInfo createPlacementInfo() {
		return PlacementInfo.createFromOptionals(displayPattern().ingredients());
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		for (ShapedRecipePattern variant : variants) {
			if (variant.matches(input)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		return result.create();
	}

	@Override
	public List<RecipeDisplay> display() {
		ShapedRecipePattern p = displayPattern();
		return List.of(new ShapedCraftingRecipeDisplay(
			p.width(),
			p.height(),
			p.ingredients().stream().map(e -> e.map(Ingredient::display).orElse(SlotDisplay.Empty.INSTANCE)).toList(),
			new SlotDisplay.ItemStackSlotDisplay(result),
			new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)
		));
	}
}
