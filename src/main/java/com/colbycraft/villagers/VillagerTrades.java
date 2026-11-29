package com.colbycraft.villagers;

import com.colbycraft.ColbyCraft;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Librarian trades. Levels 1-4, plus a second enchanted book at level 5, are
 * built here. Any enchanted-book trade vanilla tries to add is dropped, and the
 * trades a level should have are topped up when a player opens the trade menu.
 * <ul>
 * <li>Novice: 24 Paper for 1 Emerald, and 9 Emeralds for 1 Bookshelf.</li>
 * <li>Apprentice: 4 Books for 1 Emerald, and 1 Emerald for 1 Lantern.</li>
 * <li>Journeyman: either 5 Ink Sacs for 1 Emerald or 1 Emerald for 4 Glass
 *     (chosen once per villager), and one enchanted book.</li>
 * <li>Expert: 2 Book and Quills for 1 Emerald, and either a Clock for 5 Emeralds
 *     or a Compass for 4 (chosen once).</li>
 * <li>Master: a second enchanted book, never the same enchantment as the first.</li>
 * </ul>
 * With trade_rebalance on, books come from the villager's biome pool: its
 * regular enchants at level 1-2 for 5-32 emeralds, plus its strongest enchant
 * at a fixed level for 11-46 emeralds (level III) or 8-33 (lower). Otherwise,
 * books come from the enchanting-table pool at level 1-2 for 5-32 emeralds.
 * Mending and curses are never offered. Swamp's strongest is Thorns II
 * instead of vanilla's Mending.
 */
public final class VillagerTrades {
	private VillagerTrades() {
	}

	private record Spec(ResourceKey<Enchantment> enchantment, int level) {
		static Spec rolled(ResourceKey<Enchantment> e) {
			return new Spec(e, 0);
		}
	}

	private static ResourceKey<Enchantment> key(String id) {
		return ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(id));
	}

	private static final Map<ResourceKey<VillagerType>, List<Spec>> BIOME_POOLS = Map.of(
		VillagerType.DESERT, List.of(Spec.rolled(key("colbycraft:sharper_fangs")), Spec.rolled(key("thorns")), Spec.rolled(key("infinity")), new Spec(key("efficiency"), 3)),
		VillagerType.JUNGLE, List.of(Spec.rolled(key("feather_falling")), Spec.rolled(key("projectile_protection")), Spec.rolled(key("power")), new Spec(key("unbreaking"), 2)),
		VillagerType.PLAINS, List.of(Spec.rolled(key("punch")), Spec.rolled(key("smite")), Spec.rolled(key("colbycraft:bane_of_the_living")), new Spec(key("protection"), 3)),
		VillagerType.SAVANNA, List.of(Spec.rolled(key("knockback")), Spec.rolled(key("sweeping_edge")), new Spec(key("sharpness"), 3)),
		VillagerType.SNOW, List.of(Spec.rolled(key("aqua_affinity")), Spec.rolled(key("looting")), Spec.rolled(key("frost_walker")), new Spec(key("silk_touch"), 1)),
		VillagerType.SWAMP, List.of(Spec.rolled(key("depth_strider")), Spec.rolled(key("respiration")), new Spec(key("thorns"), 2)),
		VillagerType.TAIGA, List.of(Spec.rolled(key("blast_protection")), Spec.rolled(key("fire_aspect")), Spec.rolled(key("flame")), new Spec(key("fortune"), 2))
	);

	/** "ink_sac"/"glass" and "clock"/"compass": each villager's fixed side trades. */
	public static final AttachmentType<String> JOURNEYMAN_SIDE = AttachmentRegistry.create(ColbyCraft.id("journeyman_side"),
		b -> b.persistent(Codec.STRING));
	public static final AttachmentType<String> EXPERT_SIDE = AttachmentRegistry.create(ColbyCraft.id("expert_side"),
		b -> b.persistent(Codec.STRING));

	public static boolean isLibrarian(Villager villager) {
		return villager.getVillagerData().profession().is(VillagerProfession.LIBRARIAN);
	}

	/** Drops enchanted-book offers vanilla just added (everything from {@code firstNew} on). */
	public static void dropVanillaBooks(Villager villager, MerchantOffers offers, int firstNew) {
		if (!isLibrarian(villager)) {
			return;
		}
		for (int i = offers.size() - 1; i >= firstNew; i--) {
			if (offers.get(i).getResult().is(Items.ENCHANTED_BOOK)) {
				offers.remove(i);
			}
		}
	}

	/** Brings a librarian's offers up to what its level should have. Called when a player opens its menu. */
	public static void reconcile(ServerLevel level, Villager villager) {
		if (!isLibrarian(villager)) {
			return;
		}
		MerchantOffers offers = villager.getOffers();
		RandomSource random = villager.getRandom();
		int villagerLevel = villager.getVillagerData().level();
		offers.removeIf(o -> isBook(o) && hasCurse(o));
		ensure(offers, o -> costIs(o, Items.PAPER), () -> offer(Items.PAPER, 24, Items.EMERALD, 1, 16, 2));
		ensure(offers, o -> o.getResult().is(Items.BOOKSHELF), () -> offer(Items.EMERALD, 9, Items.BOOKSHELF, 1, 12, 2));
		if (villagerLevel >= 2) {
			ensure(offers, o -> o.getResult().is(Items.EMERALD) && costIs(o, Items.BOOK), () -> offer(Items.BOOK, 4, Items.EMERALD, 1, 12, 10));
			ensure(offers, o -> o.getResult().is(Items.LANTERN), () -> offer(Items.EMERALD, 1, Items.LANTERN, 1, 12, 5));
		}
		if (villagerLevel >= 3) {
			String side = villager.getAttached(JOURNEYMAN_SIDE);
			if (side == null) {
				side = random.nextBoolean() ? "ink_sac" : "glass";
				villager.setAttached(JOURNEYMAN_SIDE, side);
			}
			if (side.equals("ink_sac")) {
				ensure(offers, o -> costIs(o, Items.INK_SAC), () -> offer(Items.INK_SAC, 5, Items.EMERALD, 1, 12, 20));
				offers.removeIf(o -> o.getResult().is(Items.GLASS));
			} else {
				ensure(offers, o -> o.getResult().is(Items.GLASS), () -> offer(Items.EMERALD, 1, Items.GLASS, 4, 12, 10));
				offers.removeIf(o -> costIs(o, Items.INK_SAC));
			}
			if (offers.stream().filter(VillagerTrades::isBook).count() < 1) {
				offers.add(book(level, villager, offers));
			}
		}
		if (villagerLevel >= 4) {
			ensure(offers, o -> costIs(o, Items.WRITABLE_BOOK), () -> offer(Items.WRITABLE_BOOK, 2, Items.EMERALD, 1, 12, 30));
			String side = villager.getAttached(EXPERT_SIDE);
			if (side == null) {
				side = random.nextBoolean() ? "clock" : "compass";
				villager.setAttached(EXPERT_SIDE, side);
			}
			if (side.equals("clock")) {
				ensure(offers, o -> o.getResult().is(Items.CLOCK), () -> offer(Items.EMERALD, 5, Items.CLOCK, 1, 12, 15));
				offers.removeIf(o -> o.getResult().is(Items.COMPASS));
			} else {
				ensure(offers, o -> o.getResult().is(Items.COMPASS), () -> offer(Items.EMERALD, 4, Items.COMPASS, 1, 12, 15));
				offers.removeIf(o -> o.getResult().is(Items.CLOCK));
			}
		}
		if (villagerLevel >= 5 && offers.stream().filter(VillagerTrades::isBook).count() < 2) {
			offers.add(book(level, villager, offers));
		}
	}

	private static void ensure(MerchantOffers offers, Predicate<MerchantOffer> has, java.util.function.Supplier<MerchantOffer> make) {
		if (offers.stream().noneMatch(has)) {
			offers.add(make.get());
		}
	}

	private static boolean costIs(MerchantOffer offer, Item item) {
		return offer.getItemCostA().item().value() == item || offer.getItemCostB().map(c -> c.item().value() == item).orElse(false);
	}

	private static boolean isBook(MerchantOffer offer) {
		return offer.getResult().is(Items.ENCHANTED_BOOK);
	}

	private static boolean hasCurse(MerchantOffer offer) {
		ItemEnchantments stored = EnchantmentHelper.getEnchantmentsForCrafting(offer.getResult());
		return stored.keySet().stream().anyMatch(h -> h.is(EnchantmentTags.CURSE));
	}

	private static MerchantOffer offer(Item cost, int costCount, Item result, int resultCount, int maxUses, int xp) {
		return new MerchantOffer(new ItemCost(cost, costCount), new ItemStack(result, resultCount), maxUses, xp, 0.05F);
	}

	/** A fresh enchanted-book offer, avoiding enchantments this librarian already sells. */
	private static MerchantOffer book(ServerLevel level, Villager villager, MerchantOffers offers) {
		RandomSource random = villager.getRandom();
		var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		boolean biome = level.enabledFeatures().contains(FeatureFlags.TRADE_REBALANCE);
		List<Spec> pool = new ArrayList<>();
		if (biome) {
			villager.getVillagerData().type().unwrapKey().map(BIOME_POOLS::get).ifPresent(pool::addAll);
		}
		if (pool.isEmpty()) {
			lookup.getTagOrEmpty(EnchantmentTags.IN_ENCHANTING_TABLE).forEach(h -> {
				if (!h.is(EnchantmentTags.CURSE) && !h.is(net.minecraft.world.item.enchantment.Enchantments.MENDING)) {
					h.unwrapKey().ifPresent(k -> pool.add(Spec.rolled(k)));
				}
			});
		}
		Set<ResourceKey<Enchantment>> alreadySold = new HashSet<>();
		for (MerchantOffer o : offers) {
			if (isBook(o)) {
				EnchantmentHelper.getEnchantmentsForCrafting(o.getResult()).keySet().forEach(h -> h.unwrapKey().ifPresent(alreadySold::add));
			}
		}
		List<Spec> fresh = pool.stream().filter(s -> !alreadySold.contains(s.enchantment())).toList();
		List<Spec> choices = fresh.isEmpty() ? pool : fresh;
		Spec picked = choices.get(random.nextInt(choices.size()));
		Holder<Enchantment> enchantment = lookup.getOrThrow(picked.enchantment());
		if (picked.level() != 0) {
			int price = picked.level() >= 3 ? 11 + random.nextInt(36) : 8 + random.nextInt(26);
			return bookOffer(enchantment, picked.level(), price, 30);
		}
		int bookLevel = 1 + random.nextInt(Math.min(enchantment.value().getMaxLevel(), 2));
		int price = 5 + random.nextInt(28);
		return bookOffer(enchantment, bookLevel, price, 10);
	}

	private static MerchantOffer bookOffer(Holder<Enchantment> enchantment, int level, int price, int xp) {
		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		EnchantmentHelper.updateEnchantments(book, m -> m.set(enchantment, level));
		return new MerchantOffer(new ItemCost(Items.EMERALD, price), Optional.of(new ItemCost(Items.BOOK)), book, 12, xp, 0.2F);
	}
}
