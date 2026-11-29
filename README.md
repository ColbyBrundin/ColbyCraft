# ColbyCraft

Gameplay overhaul for the ColbyCraft server, as a Fabric mod for Minecraft 26.3. It is the Fabric port of the
VanillaKFC Paper plugin. Every change from vanilla is listed in [GAMEPLAY_CHANGES.txt](GAMEPLAY_CHANGES.txt).

**Install it on the server and on every player's client.** It adds real items (Warden Heart, Warden Helmet), sounds
and client-drawn labels, so a vanilla client can't join.

Requires Minecraft 26.3, Fabric Loader 0.20.1+, Fabric API 0.167.0+26.3 and Java 25.

## Building

```sh
./gw.sh build          # compiles, then runs the game tests; jar in build/libs/colbycraft-<version>.jar
./gt.sh                # the same, printing only compile errors and test results
./gw.sh runServer      # local dev server in run/
./gw.sh runClient      # local dev client
./gw.sh runClientGameTest   # opens a world and saves screenshots to build/run/clientGameTest/screenshots
```

`gw.sh` wraps `gradlew` with JDK 25 and the Windows certificate store (needed on this machine, where HTTPS traffic is
inspected). On another machine, plain `./gradlew` with JDK 25 works.

## Layout

| Path | What's there |
| --- | --- |
| `src/main/java/com/colbycraft/` | Server-side features, grouped as `mobs/`, `combat/`, `anvil/`, `items/`, `progression/`, `villagers/`, `world/` |
| `src/main/java/com/colbycraft/mixin/` | Hooks into vanilla code (listed in `colbycraft.mixins.json`; run `python -I tools/sync_mixins.py` after adding one) |
| `src/client/java/com/colbycraft/client/` | Client-side: health/armor/lives labels, the Warden Helmet glow |
| `src/main/resources/data/` | Data-driven changes: enchantments, recipes, loot tables, tags, advancements, dimension types |
| `src/main/resources/assets/` | Textures, models, sounds, translations, the lowered shield model |
| `src/gametest/` | Game tests (run by `build`) and the client screenshot test |
| `tools/` | Scripts that generated some of the data from vanilla 26.3's files |
