package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if <1.21.2 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.travelerslantern.client.TerrainLight;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla's terrain layers: their shader gets the lanterns while a layer is drawn. Left out with Sodium or Embeddium, which
// overwrite this method (MixinPlugin); the priority is for any other renderer that does: injecting into an overwrite of the
// same priority crashes the game.
@Mixin(value = LevelRenderer.class, priority = 1500)
public abstract class TerrainLayerMixin {
    @WrapOperation(method = "renderSectionLayer", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderInstance;apply()V"))
    private void travelerslantern$start(ShaderInstance shader, Operation<Void> original) {
        original.call(shader);
        TerrainLight.layer(shader.getId());
    }

    @WrapOperation(method = "renderSectionLayer", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ShaderInstance;clear()V"))
    private void travelerslantern$end(ShaderInstance shader, Operation<Void> original) {
        TerrainLight.layerDone(shader.getId());
        original.call(shader);
    }
}
*///?} else {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 1.21.1 and 1.20.1 only (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class TerrainLayerMixin {
}
//?}
