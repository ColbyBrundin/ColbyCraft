# Data generators

These scripts wrote parts of `src/main/resources/data/` from vanilla 26.3's own
data. They were run once; the output is committed. Re-run one only when moving
to a new Minecraft version, after extracting `data/minecraft` from the version's
jar (for example `~/.gradle/caches/fabric-loom/<ver>/minecraft-common.jar`):

    python -I tools/enchantments.py <extracted>/data/minecraft src/main/resources/data
    python -I tools/recipes.py      <extracted>/data/minecraft src/main/resources/data
    python -I tools/loot.py         <extracted>/data/minecraft src/main/resources/data

    python -I tools/ruby.py          <extracted> src/main/resources
    python -I tools/ruby_textures.py <extracted>/assets/minecraft/textures src/main/resources/assets/colbycraft/textures

`ruby.py` and `ruby_textures.py` also need `assets/minecraft` from the client jar. Run `ruby.py` after `loot.py`.

`enchantments.py` reads the mod's own `bane_of_arthropods.json` and
`fire_protection.json`, the plugin's redefinitions, so run it before anything
else overwrites them. After a first run they hold the disabled versions.
