"""Generates ColbyCraft's loot-table overrides from vanilla 26.3's own tables.
These replace the plugin's post-hoc loot listeners.
Usage: python -I loot.py <vanilla data/minecraft> <mod data dir>"""
import json, os, sys

VAN, OUT = sys.argv[1], sys.argv[2]

def load(rel):
    with open(os.path.join(VAN, "loot_table", rel), encoding="utf-8") as f:
        return json.load(f)

def save(rel, obj):
    p = os.path.join(OUT, "minecraft/loot_table", rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

def walk(node, fn):
    if isinstance(node, dict):
        fn(node)
        for v in list(node.values()):
            walk(v, fn)
    elif isinstance(node, list):
        for v in node:
            walk(v, fn)

def map_modifiers(node, fn):
    """Applies fn to every modifier list (26.x calls loot functions "modifier"; a single one may be a bare object)."""
    def visit(d):
        if "modifier" in d:
            mods = d["modifier"] if isinstance(d["modifier"], list) else [d["modifier"]]
            new = [m2 for m in mods for m2 in fn(m)]
            if not new:
                del d["modifier"]
            else:
                d["modifier"] = new
    walk(node, visit)

# --- Fishing treasure: enchanted book 1/6 -> 1/12, the rest scaled up evenly --
t = load("gameplay/fishing/treasure.json")
for e in t["pools"][0]["entries"]:
    e["weight"] = 5 if e.get("name") == "minecraft:book" else 11
save("gameplay/fishing/treasure.json", t)

# --- Fortune no longer affects crop yields -----------------------------------
for crop in ("wheat", "beetroots", "carrots", "potatoes", "nether_wart", "melon"):
    t = load(f"blocks/{crop}.json")
    map_modifiers(t, lambda m: [] if m.get("type") == "minecraft:apply_bonus" else [m])
    save(f"blocks/{crop}.json", t)

# --- Ores: custom Fortune table; Lapis base drop 1 ---------------------------
ores = []
for f in sorted(os.listdir(os.path.join(VAN, "loot_table/blocks"))):
    t = load(f"blocks/{f}")
    if '"minecraft:ore_drops"' not in json.dumps(t):
        continue
    lapis = "lapis_ore" in f
    def ore(m):
        if m.get("type") == "minecraft:apply_bonus" and m.get("formula") == "minecraft:ore_drops":
            return [{"type": "colbycraft:ore_fortune", "enchantment": m["enchantment"]}]
        if lapis and m.get("type") == "minecraft:set_count":
            return [{"type": "minecraft:set_count", "count": 1}]
        return [m]
    map_modifiers(t, ore)
    save(f"blocks/{f}", t)
    ores.append(f[:-5])

# --- Iron golems drop nothing -------------------------------------------------
t = load("entities/iron_golem.json")
t["pools"] = []
save("entities/iron_golem.json", t)

# --- End City treasure ---------------------------------------------------------
WEIGHTS = {"minecraft:gold_ingot": 20, "minecraft:iron_ingot": 15, "minecraft:diamond": 7, "minecraft:emerald": 3}
t = load("chests/end_city_treasure.json")
def end_city(d):
    name = d.get("name", "")
    if d.get("type") == "minecraft:item" and name in WEIGHTS:
        d["weight"] = WEIGHTS[name]
    elif d.get("type") == "minecraft:item" and name.startswith("minecraft:diamond_") and name != "minecraft:diamond_horse_armor":
        d["weight"] = 1
        def opts(m):
            if m.get("type") == "minecraft:enchant_with_levels":
                m["options"] = "#minecraft:in_enchanting_table"
        walk(d, opts)
walk(t, end_city)
save("chests/end_city_treasure.json", t)

print("ore tables:", " ".join(ores))
