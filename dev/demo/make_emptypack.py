#!/usr/bin/env python3
"""The resource pack the "emptylantern" addon loads (not shipped): the lantern's block models have no quads, like a pack whose model only chunk meshing understands."""
import json, zipfile
from pathlib import Path

out = Path(__file__).resolve().parent / ".work" / "emptypack" / "resourcepacks"
out.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(out / "empty_lantern.zip", "w") as z:
    z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 15, "supported_formats": [15, 999], "description": "empty lantern block models"}}))
    for name in ("lantern", "lantern_hanging", "soul_lantern", "soul_lantern_hanging"):
        z.writestr(f"assets/minecraft/models/block/{name}.json", json.dumps({"textures": {"particle": "block/lantern"}}))
print(out / "empty_lantern.zip")
