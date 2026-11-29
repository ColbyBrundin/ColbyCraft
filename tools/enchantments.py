"""Generates the enchantment data for ColbyCraft: the two new enchantments, the
two removed vanilla ones, the Unbreaking curve, and every vanilla tag/loot table
that names a removed enchantment. Run with: python -I enchantments.py <vanilla data/minecraft> <mod data dir>"""
import json, os, sys, copy

VAN = sys.argv[1]          # .../vanilla/data/minecraft
OUT = sys.argv[2]          # .../src/main/resources/data

def load(p):
    with open(p, encoding="utf-8") as f:
        return json.load(f)

def save(rel, obj):
    p = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

BANE, FIRE = "minecraft:bane_of_arthropods", "minecraft:fire_protection"
NEW_BANE, FANGS = "colbycraft:bane_of_the_living", "colbycraft:sharper_fangs"
WISDOM, QUIVER = "colbycraft:wisdom", "colbycraft:deep_quiver"

# --- New enchantments: moved from the plugin's redefined vanilla ones --------
bane = load(os.path.join(OUT, "minecraft/enchantment/bane_of_arthropods.json"))
bane["description"] = {"translate": "enchantment.colbycraft.bane_of_the_living"}
save("colbycraft/enchantment/bane_of_the_living.json", bane)

fangs = load(os.path.join(OUT, "minecraft/enchantment/fire_protection.json"))
fangs["description"] = {"translate": "enchantment.colbycraft.sharper_fangs"}
save("colbycraft/enchantment/sharper_fangs.json", fangs)

# --- Removed vanilla enchantments --------------------------------------------
# A datapack can't delete a registry entry, so they stay registered (old items
# and /enchant still resolve), but they apply to nothing, do nothing, and are
# in no tag that the table, anvil books, trades or loot draw from.
for name in ("bane_of_arthropods", "fire_protection"):
    e = load(os.path.join(VAN, "enchantment", name + ".json"))
    e["effects"] = {}
    e["supported_items"] = "#colbycraft:none"
    e.pop("primary_items", None)
    e.pop("exclusive_set", None)
    e["weight"] = 1
    save(f"minecraft/enchantment/{name}.json", e)
save("colbycraft/tags/item/none.json", {"values": []})

# --- Unbreaking: chance to still take each point = 1 / (1 + L/3) -------------
# remove_binomial removes each point with chance L / (L + 3), on every item.
unb = load(os.path.join(OUT, "minecraft/enchantment/unbreaking.json"))
unb["effects"] = {"minecraft:item_damage": [{"effect": {
    "type": "minecraft:remove_binomial",
    "chance": {"type": "minecraft:fraction",
               "numerator": {"type": "minecraft:linear", "base": 1.0, "per_level_above_first": 1.0},
               "denominator": {"type": "minecraft:linear", "base": 4.0, "per_level_above_first": 1.0}}}}]}
save("minecraft/enchantment/unbreaking.json", unb)

# --- Tags (replace: true so the removed entries really go) ------------------
def swap(values, mapping):
    out = []
    for v in values:
        if v in mapping:
            if mapping[v]:
                out.append(mapping[v])
        else:
            out.append(v)
    return out

def tag(rel, mapping, extra=(), src=None):
    t = load(src or os.path.join(VAN, "tags/enchantment", rel))
    vals = swap(t["values"], mapping) + [e for e in extra if e not in t["values"]]
    save("minecraft/tags/enchantment/" + rel, {"replace": True, "values": vals})

tag("non_treasure.json", {BANE: NEW_BANE, FIRE: FANGS}, [WISDOM, QUIVER])
tag("exclusive_set/armor.json", {FIRE: None})
tag("exclusive_set/damage.json", {BANE: NEW_BANE})
order = load(os.path.join(VAN, "tags/enchantment/tooltip_order.json"))["values"]
order = swap(order, {BANE: NEW_BANE, FIRE: FANGS})
order.insert(order.index("minecraft:looting") + 1, WISDOM)
order.insert(order.index("minecraft:infinity") + 1, QUIVER)
save("minecraft/tags/enchantment/tooltip_order.json", {"replace": True, "values": order})
TR = os.path.join(VAN, "datapacks/trade_rebalance/data/minecraft/tags/enchantment/trades")
for f in ("desert_common.json", "plains_common.json"):
    tag("trades/" + f, {BANE: NEW_BANE, FIRE: FANGS}, src=os.path.join(TR, f))

# --- Loot tables that name the removed enchantments --------------------------
def scrub(node):
    if isinstance(node, dict):
        if node.get("type") == "minecraft:set_enchantments" and FIRE in node.get("enchantments", {}):
            del node["enchantments"][FIRE]
        if node.get("type") == "minecraft:enchant_randomly" and isinstance(node.get("options"), list):
            node["options"] = swap(node["options"], {BANE: NEW_BANE, FIRE: None})
        for v in node.values():
            scrub(v)
    elif isinstance(node, list):
        for v in node:
            scrub(v)

for rel in ("loot_table/chests/trial_chambers/reward_rare.json", "loot_table/equipment/trial_chamber.json"):
    lt = load(os.path.join(VAN, rel))
    scrub(lt)
    save("minecraft/" + rel, lt)

# The plugin's non_treasure addition is folded into the replaced tag above.
print("enchantment data written")
