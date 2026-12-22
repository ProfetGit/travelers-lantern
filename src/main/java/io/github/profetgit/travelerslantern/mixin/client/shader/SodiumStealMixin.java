package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.4 || (>=26.3 && fabric) || <1.21.2 {
import io.github.profetgit.travelerslantern.client.DynamicLight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sodium building a queued chunk mesh on the render thread: that mesh gets no lantern light either. */
@Pseudo
@Mixin(targets = {
    "net.caffeinemc.mods.sodium.client.render.chunk.compile.executor.ChunkBuilder",
    "me.jellysquid.mods.sodium.client.render.chunk.compile.executor.ChunkBuilder",
    "org.embeddedt.embeddium.impl.render.chunk.compile.executor.ChunkBuilder"
}, remap = false)
public abstract class SodiumStealMixin {
    @Inject(method = "tryStealTask", at = @At("HEAD"), require = 0, remap = false)
    private void travelerslantern$start(CallbackInfo ci) {
        DynamicLight.stealing(true);
    }

    @Inject(method = "tryStealTask", at = @At("RETURN"), require = 0, remap = false)
    private void travelerslantern$end(CallbackInfo ci) {
        DynamicLight.stealing(false);
    }
}
//?} else {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// only where the terrain shader draws the light (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class SodiumStealMixin {
}
*///?}
