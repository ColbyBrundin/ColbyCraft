"""Generates ColbyCraft's code-built recipes from vanilla 26.3's own recipe files
(the plugin's CustomRecipes.java, as data). Usage:
python -I recipes.py <vanilla data/minecraft> <mod data dir>"""
import json, os, sys

VAN, OUT = sys.argv[1], sys.argv[2]

def load(rel):
    with open(os.path.join(VAN, rel), encoding="utf-8") as f:
        return json.load(f)

def save(rel, obj):
    p = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

# Tier ingredient (as vanilla writes it) -> block.
TIER = {
    "minecraft:iron_ingot": "minecraft:iron_block", "#minecraft:iron_tool_materials": "minecraft:iron_block",
    "minecraft:gold_ingot": "minecraft:gold_block", "#minecraft:gold_tool_materials": "minecraft:gold_block",
    "minecraft:diamond": "minecraft:diamond_block", "#minecraft:diamond_tool_materials": "minecraft:diamond_block",
}

def any_slot(name, count, category=None):
    r = load(f"recipe/{name}.json")
    assert r["type"] == "minecraft:crafting_shaped", name
    slot = next(k for k, v in r["key"].items() if isinstance(v, str) and v in TIER)
    out = {"type": "colbycraft:any_slot_shaped"}
    if category or "category" in r:
        out["category"] = category or r["category"]
    if "group" in r:
        out["group"] = r["group"]
    out.update({"pattern": r["pattern"], "key": r["key"], "slot_key": slot,
                "replacement": TIER[r["key"][slot]], "count": count, "result": r["result"]})
    save(f"minecraft/recipe/{name}.json", out)

n = 0
for tier in ("iron", "golden", "diamond"):
    for tool in ("pickaxe", "axe", "hoe", "shovel", "sword", "spear"):
        any_slot(f"{tier}_{tool}", 1); n += 1
    for piece in ("helmet", "chestplate", "leggings", "boots"):
        any_slot(f"{tier}_{piece}", 2); n += 1
any_slot("shield", 1, "equipment"); n += 1
any_slot("enchanting_table", 2, "misc"); n += 1

# Netherite Block: 4 ingots in a 2x2 instead of 9.
save("minecraft/recipe/netherite_block.json", {
    "type": "minecraft:crafting_shaped", "category": "building",
    "key": {"#": "minecraft:netherite_ingot"}, "pattern": ["##", "##"],
    "result": {"id": "minecraft:netherite_block"}}); n += 1

# ...and un-crafts into the same 4, not vanilla's 9 (which would duplicate ingots).
uncraft = load("recipe/netherite_ingot_from_netherite_block.json")
uncraft["result"]["count"] = 4
save("minecraft/recipe/netherite_ingot_from_netherite_block.json", uncraft); n += 1

# Netherite smithing upgrades take a Netherite Block.
for f in sorted(os.listdir(os.path.join(VAN, "recipe"))):
    if f.startswith("netherite_") and f.endswith("_smithing.json"):
        r = load(f"recipe/{f}")
        if r["type"] == "minecraft:smithing_transform":
            r["addition"] = "minecraft:netherite_block"
            save(f"minecraft/recipe/{f}", r); n += 1

# Chain output doubled.
chain = load("recipe/iron_chain.json")
chain["result"]["count"] = chain["result"].get("count", 1) * 2
chain.setdefault("category", "misc")
save("minecraft/recipe/iron_chain.json", chain); n += 1

# Chainmail armor (no vanilla recipe exists).
CHAINMAIL = {"helmet": ["XXX", "X X"], "chestplate": ["X X", "XXX", "XXX"],
             "leggings": ["XXX", "X X", "X X"], "boots": ["X X", "X X"]}
for piece, shape in CHAINMAIL.items():
    save(f"colbycraft/recipe/chainmail_{piece}.json", {
        "type": "minecraft:crafting_shaped", "category": "equipment",
        "key": {"X": "minecraft:iron_chain"}, "pattern": shape,
        "result": {"id": f"minecraft:chainmail_{piece}"}}); n += 1

# Leather armor: leather (or rotten flesh) + string + planks.
LEATHER = {"helmet": ["LLL", "S S"], "chestplate": ["S S", "LPL", "LPL"],
           "leggings": ["LPL", "S S", "L L"], "boots": ["S S", "L L"]}
for piece, shape in LEATHER.items():
    key = {"L": ["minecraft:leather", "minecraft:rotten_flesh"], "S": "minecraft:string"}
    if any("P" in row for row in shape):
        key["P"] = "#minecraft:planks"
    save(f"minecraft/recipe/leather_{piece}.json", {
        "type": "minecraft:crafting_shaped", "category": "equipment",
        "key": key, "pattern": shape, "result": {"id": f"minecraft:leather_{piece}"}}); n += 1

print(f"{n} recipe files written")
