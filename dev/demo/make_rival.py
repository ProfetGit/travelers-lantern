#!/usr/bin/env python3
"""A stand-in for another mod that also sets the entity light (addon "rival", not shipped). Var rival=early: applied
before this mod's hook, it returns the value itself, so later injects never run; rival=late: applied after, it puts the
world's block light (none in the dark) over whatever is there. Loads on NeoForge 1.21.1 and on Fabric/NeoForge 26.x."""
import json, subprocess, tempfile, zipfile
from pathlib import Path

out = Path(__file__).resolve().parent / ".work" / "rival"
mixin = next(Path.home().glob(".gradle/caches/modules-2/files-2.1/net.fabricmc/sponge-mixin/*0.8.7/*/sponge-mixin-*[0-9].jar"))
SOURCE = """package rivallights;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.entity.EntityRenderer", priority = %d)
public abstract class %s {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true, remap = false)
    private void rivallights$light(CallbackInfoReturnable<Integer> cir) {
        if ("%s".equals(System.getProperty("travelers_lantern.test.rival"))) cir.setReturnValue(%s);
    }
}
"""
MIXINS = {"Early": (800, "early", "cir.getReturnValue()"), "Late": (1500, "late", "cir.getReturnValue() & 0xFFFF0000")}

out.mkdir(parents=True, exist_ok=True)
with tempfile.TemporaryDirectory() as tmp:
    sources = []
    for name, (priority, mode, value) in MIXINS.items():
        src = Path(tmp, name + ".java")
        src.write_text(SOURCE % (priority, name, mode, value))
        sources.append(str(src))
    subprocess.run(["javac", "--release", "17", "-proc:none", "-cp", str(mixin), "-d", tmp, *sources], check=True)
    with zipfile.ZipFile(out / "rival-lights.jar", "w") as z:
        for name in MIXINS:
            z.write(Path(tmp, "rivallights", name + ".class"), f"rivallights/{name}.class")
        z.writestr("rivallights.mixins.json", json.dumps({"required": True, "package": "rivallights", "client": list(MIXINS),
                                                          "injectors": {"defaultRequire": 1}}))
        z.writestr("fabric.mod.json", json.dumps({"schemaVersion": 1, "id": "rivallights", "version": "1.0.0",
                                                  "mixins": ["rivallights.mixins.json"]}))
        z.writestr("META-INF/neoforge.mods.toml", '''modLoader = "lowcodefml"
loaderVersion = "[1,)"
license = "test"
[[mods]]
modId = "rivallights"
version = "1.0.0"
[[mixins]]
config = "rivallights.mixins.json"
''')
print(out / "rival-lights.jar")
