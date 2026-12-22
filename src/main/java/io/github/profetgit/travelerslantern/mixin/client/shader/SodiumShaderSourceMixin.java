package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if <1.21.2 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.travelerslantern.client.TerrainLight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// Sodium's and Embeddium's shader files as they are read: the terrain's vertex shader gets the lanterns' light.
@Pseudo
@Mixin(targets = {
    "net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader",
    "me.jellysquid.mods.sodium.client.gl.shader.ShaderLoader",
    "org.embeddedt.embeddium.impl.gl.shader.ShaderLoader"
}, remap = false)
public abstract class SodiumShaderSourceMixin {
    @ModifyReturnValue(method = "getShaderSource", at = @At("RETURN"), require = 0, remap = false)
    private static String travelerslantern$patch(String text) {
        return TerrainLight.sodiumSource(text);
    }
}
*///?} else {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 1.21.1 and 1.20.1 only (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class SodiumShaderSourceMixin {
}
//?}
