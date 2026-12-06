"""Writes the ruby set's data and models, and the limited diamond veins, from
vanilla's diamond and iron files. Run after recipes.py and loot.py.
Usage: python -I tools/ruby.py <extracted dir holding data/ and assets/> src/main/resources"""
import json, os, sys

VAN, OUT = sys.argv[1], sys.argv[2]
VD, VA = os.path.join(VAN, "data/minecraft"), os.path.join(VAN, "assets/minecraft")


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def save(rel, obj):
    path = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps(obj, indent=2) + "\n")


def replaced(obj, *pairs):
    text = json.dumps(obj)
    for old, new in pairs:
        text = text.replace(old, new)
    return json.loads(text)


def add_tag(rel, *values):
    """Adds to one of our tag files, keeping what is already in it."""
    path = os.path.join(OUT, rel)
    tag = load(path) if os.path.exists(path) else {"values": []}
    tag["values"] += [v for v in values if v not in tag["values"]]
    save(rel, tag)


CC = "colbycraft:"
TOOLS = ("sword", "spear", "pickaxe", "axe", "shovel", "hoe")
ARMOR = ("helmet", "chestplate", "leggings", "boots")
ORES = (CC + "ruby_ore", CC + "deepslate_ruby_ore")

# --- Models and item definitions ---------------------------------------------
for b in ("ruby_ore", "deepslate_ruby_ore", "ruby_block"):
    save(f"assets/colbycraft/blockstates/{b}.json", {"variants": {"": {"model": f"{CC}block/{b}"}}})
    save(f"assets/colbycraft/models/block/{b}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{CC}block/{b}"}})
    save(f"assets/colbycraft/items/{b}.json", {"model": {"type": "minecraft:model", "model": f"{CC}block/{b}"}})

TO_RUBY = ("minecraft:item/diamond", CC + "item/ruby")
for n in ["diamond"] + [f"diamond_{x}" for x in TOOLS + ARMOR]:
    save(f"assets/colbycraft/items/{n.replace('diamond', 'ruby', 1)}.json", replaced(load(f"{VA}/items/{n}.json"), TO_RUBY))
for f in sorted(os.listdir(f"{VA}/models/item")):
    stem = f[:-5]
    parts = stem.split("_")
    if stem == "diamond" or (parts[0] == "diamond" and parts[1] in TOOLS + ARMOR):
        # Diamond armor uses a darker diamond trim so it stays visible. Ruby armor doesn't need it.
        model = replaced(load(f"{VA}/models/item/{f}"), TO_RUBY, ("_trim_diamond_darker", "_trim_diamond"))
        save(f"assets/colbycraft/models/item/{stem.replace('diamond', 'ruby', 1)}.json", model)
save("assets/colbycraft/equipment/ruby.json",
     {"layers": {layer: [{"texture": CC + "ruby"}] for layer in ("humanoid", "humanoid_baby", "humanoid_leggings")}})

# --- Tags: wherever iron's counterpart is --------------------------------------
TAGS = "data/minecraft/tags/"
for kind in ("block", "item"):
    add_tag(f"data/colbycraft/tags/{kind}/ruby_ores.json", *ORES)
    add_tag(f"{TAGS}{kind}/ores.json", "#" + CC + "ruby_ores")
for t in ("mineable/pickaxe", "needs_stone_tool"):
    add_tag(f"{TAGS}block/{t}.json", *ORES, CC + "ruby_block")
for t in ("beacon_base_blocks", "blocks_motion_no_leaves"):
    add_tag(f"{TAGS}block/{t}.json", CC + "ruby_block")
add_tag(f"{TAGS}block/snaps_goat_horn.json", CC + "ruby_ore")
add_tag(f"{TAGS}item/beacon_payment_items.json", CC + "ruby")
add_tag(f"{TAGS}item/cluster_max_harvestables.json", CC + "ruby_pickaxe")
add_tag(f"{TAGS}item/sulfur_cube_archetype/slow_flat.json", CC + "ruby_block", "#" + CC + "ruby_ores")
for tool, tag in zip(TOOLS, ("swords", "spears", "pickaxes", "axes", "shovels", "hoes")):
    add_tag(f"{TAGS}item/{tag}.json", f"{CC}ruby_{tool}")
for piece, tag in zip(ARMOR, ("head_armor", "chest_armor", "leg_armor", "foot_armor")):
    add_tag(f"{TAGS}item/{tag}.json", f"{CC}ruby_{piece}")
add_tag("data/colbycraft/tags/item/ruby_tool_materials.json", CC + "ruby")

# --- Recipes: the mod's block-gear rule, as for iron, gold and diamond ------------
for n, count in [(t, 1) for t in TOOLS] + [(a, 2) for a in ARMOR]:
    r = load(f"{VD}/recipe/diamond_{n}.json")
    slot = next(k for k, v in r["key"].items() if "diamond" in str(v))
    r["key"][slot] = CC + "ruby"
    save(f"data/colbycraft/recipe/ruby_{n}.json", {
        "type": CC + "any_slot_shaped", "category": "equipment", "pattern": r["pattern"], "key": r["key"],
        "slot_key": slot, "replacement": CC + "ruby_block", "count": count, "result": {"id": f"{CC}ruby_{n}"}})
save("data/colbycraft/recipe/ruby_block.json", {
    "type": "minecraft:crafting_shaped", "category": "building", "key": {"#": CC + "ruby"},
    "pattern": ["###"] * 3, "result": {"id": CC + "ruby_block"}})
save("data/colbycraft/recipe/ruby.json", {
    "type": "minecraft:crafting_shapeless", "ingredients": [CC + "ruby_block"], "result": {"count": 9, "id": CC + "ruby"}})
for kind in ("smelting", "blasting"):
    for ore in ("ruby_ore", "deepslate_ruby_ore"):
        r = load(f"{VD}/recipe/iron_ingot_from_{kind}_iron_ore.json")
        r.update(group="ruby", ingredient=CC + ore, result={"id": CC + "ruby"})
        save(f"data/colbycraft/recipe/ruby_from_{kind}_{ore}.json", r)

# --- Loot ----------------------------------------------------------------------
for ore in ("ruby_ore", "deepslate_ruby_ore"):
    # Our own diamond ore table, which already uses colbycraft:ore_fortune.
    t = load(os.path.join(OUT, "data/minecraft/loot_table/blocks/diamond_ore.json"))
    save(f"data/colbycraft/loot_table/blocks/{ore}.json", replaced(t, ("minecraft:blocks/diamond_ore", f"{CC}blocks/{ore}"),
         ("minecraft:diamond_ore", CC + ore), ('"minecraft:diamond"', f'"{CC}ruby"')))
save("data/colbycraft/loot_table/blocks/ruby_block.json", replaced(load(f"{VD}/loot_table/blocks/iron_block.json"),
     ("minecraft:blocks/iron_block", CC + "blocks/ruby_block"), ("minecraft:iron_block", CC + "ruby_block")))

# --- Ruby ore: veins of 1 to 8 blocks, 6 tries per chunk, on a triangle over Y -80
# to 20, so it peaks at -30. The part below bedrock generates nothing, as with
# diamond's. The weights are the odds of a 1 to 8 block vein among the diamond veins
# vanilla generates above bedrock, renormalized without the rest (2.5% are bigger).
targets = replaced(load(f"{VD}/worldgen/feature/ore_gold_buried.json"),
                   ("minecraft:deepslate_gold_ore", CC + "deepslate_ruby_ore"), ("minecraft:gold_ore", CC + "ruby_ore"))["targets"]
for t in targets:  # A vein that starts at Y 20 may not grow above it.
    t["target"] = {"predicate_type": "minecraft:all_of", "rules": [
        {"predicate_type": "minecraft:height_match", "min_inclusive": -2032, "max_inclusive": 20}, t["target"]]}
feature = {"type": CC + "limited_vein", "size_weights": [3, 18, 13, 23, 13, 16, 1, 13],
           "discard_chance_on_air_exposure": 0.5, "targets": targets}
save("data/colbycraft/worldgen/feature/ore_ruby.json", feature)
placed = load(f"{VD}/worldgen/placed_feature/ore_gold.json")
placed["feature"] = CC + "ore_ruby"
for m in placed["placement"]:
    if m["type"] == "minecraft:count":
        m["count"] = 6
    if m["type"] == "minecraft:height_range":
        m["height"] = {"type": "minecraft:trapezoid", "min_inclusive": {"absolute": -80}, "max_inclusive": {"absolute": 20}}
save("data/colbycraft/worldgen/placed_feature/ore_ruby.json", placed)

# --- Diamond veins: 1 to 4 blocks. The weights are vanilla's own odds of a 1, 2, 3
# or 4 block vein (its four diamond features together), renormalized without the rest.
for n in ("small", "medium", "large", "buried"):
    f = load(f"{VD}/worldgen/feature/ore_diamond_{n}.json")
    save(f"data/minecraft/worldgen/feature/ore_diamond_{n}.json", {
        "type": CC + "limited_vein", "size_weights": [6, 34, 24, 36],
        # About a quarter of vanilla's small veins come out empty. Kept, so there are as many veins as before.
        "empty_chance": 0.24 if n == "small" else 0.0,
        "discard_chance_on_air_exposure": f["discard_chance_on_air_exposure"], "targets": f["targets"]})

# --- Names ---------------------------------------------------------------------
lang = load(os.path.join(OUT, "assets/colbycraft/lang/en_us.json"))
lang.update({"item.colbycraft.ruby": "Ruby", "block.colbycraft.ruby_ore": "Ruby Ore",
             "block.colbycraft.deepslate_ruby_ore": "Deepslate Ruby Ore", "block.colbycraft.ruby_block": "Block of Ruby",
             "tag.item.colbycraft.ruby_ores": "Ruby Ores", "tag.item.colbycraft.ruby_tool_materials": "Ruby Tool Materials"})
lang.update({f"item.colbycraft.ruby_{n}": f"Ruby {n.title()}" for n in TOOLS + ARMOR})
save("assets/colbycraft/lang/en_us.json", lang)
print("ruby data written")
