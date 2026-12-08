#!/usr/bin/env python3
"""The resource pack the "recolor" addon loads (not shipped): the lantern and soul lantern textures with a red metal frame and a pink flame, plus a green hand-made unlit soul lantern (the override path)."""
import io, json, zipfile
from pathlib import Path
from PIL import Image

res = Path.home() / ".cache/mcsrc/26.3/res/assets/minecraft/textures/block"
out = Path(__file__).resolve().parent / ".work" / "recolorpack" / "resourcepacks"
out.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(out / "recolor_lantern.zip", "w") as z:
    z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 34, "supported_formats": [15, 999], "min_format": 15, "max_format": 999, "description": "recoloured lanterns"}}))
    for name in ("lantern", "soul_lantern"):
        img = Image.open(res / f"{name}.png").convert("RGBA")
        px = img.load()
        for y in range(img.height):
            for x in range(img.width):
                r, g, b, a = px[x, y]
                metal = b > r and max(r, g, b) < 120
                px[x, y] = (min(255, b * 2), g // 2, r // 2, a) if metal else (max(r, g, b), min(r, g, b), (r + g + b) // 3, a)
        data = io.BytesIO()
        img.save(data, "PNG")
        z.writestr(f"assets/minecraft/textures/block/{name}.png", data.getvalue())
        z.writestr(f"assets/minecraft/textures/block/{name}.png.mcmeta", json.dumps({"animation": {"frametime": 8}}))
    soul = Image.open(res / "soul_lantern.png").convert("RGBA")
    own = Image.new("RGBA", soul.size, (60, 200, 60, 255))
    own.putalpha(soul.getchannel("A"))
    data = io.BytesIO()
    own.save(data, "PNG")
    z.writestr("assets/travelers_lantern/textures/block/soul_lantern_off.png", data.getvalue())
print(out / "recolor_lantern.zip")
