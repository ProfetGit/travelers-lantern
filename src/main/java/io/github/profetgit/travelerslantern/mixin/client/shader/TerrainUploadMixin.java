package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.4 || (>=26.3 && fabric) {
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Writes the lanterns' block once a frame, before the level's passes run. */
@Mixin(LevelRenderer.class)
public abstract class TerrainUploadMixin {
    @Inject(method = "render", require = 0, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V"))
    private void travelerslantern$lights(CallbackInfo ci, @Local(argsOnly = true) CameraRenderState camera) {
        //? if >=26.4 {
        /*var view = camera.viewRotationMatrix;
        io.github.profetgit.travelerslantern.client.TerrainLight.frame(camera.pos.x, camera.pos.y, camera.pos.z, -view.m02(), -view.m12(), -view.m22());
        *///?} else {
        io.github.profetgit.travelerslantern.client.LanternShader.frame(camera.pos);
        //?}
    }
}
//?} else {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 26.4 and 26.3 Fabric only (see TerrainLight, LanternShader): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class TerrainUploadMixin {
}
*///?}
