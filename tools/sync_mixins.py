"""Lists every class in the mixin packages in the mixin configs. Run from the repo root: python -I tools/sync_mixins.py"""
import json, os
for cfg, pkg, key in (("src/main/resources/colbycraft.mixins.json", "src/main/java/com/colbycraft/mixin", "mixins"),
                      ("src/client/resources/colbycraft.client.mixins.json", "src/client/java/com/colbycraft/client/mixin", "client")):
    d = json.load(open(cfg))
    d[key] = sorted(f[:-5] for f in os.listdir(pkg) if f.endswith(".java"))
    open(cfg, "w", newline="\n").write(json.dumps(d, indent="\t") + "\n")
    print(cfg, len(d[key]))
