package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if <1.21.2 {
/*import io.github.profetgit.travelerslantern.client.TerrainLight;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Sodium's and Embeddium's shader programs: the terrain ones get the lanterns when they are bound.
@Pseudo
@Mixin(targets = {
    "net.caffeinemc.mods.sodium.client.gl.shader.GlProgram",
    "me.jellysquid.mods.sodium.client.gl.shader.GlProgram",
    "org.embeddedt.embeddium.impl.gl.shader.GlProgram"
}, remap = false)
public abstract class SodiumProgramMixin {
    @Unique
    private int travelerslantern$id;

    @Inject(method = "<init>", at = @At("TAIL"), require = 0, remap = false)
    private void travelerslantern$made(int id, Function<?, ?> factory, CallbackInfo ci) {
        travelerslantern$id = id;
    }

    @Inject(method = "bind", at = @At("TAIL"), require = 0, remap = false)
    private void travelerslantern$lanterns(CallbackInfo ci) {
        if (travelerslantern$id != 0) TerrainLight.use(travelerslantern$id);
    }
}
*///?} else {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 1.21.1 and 1.20.1 only (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class SodiumProgramMixin {
}
//?}
