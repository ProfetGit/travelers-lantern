package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.3 && fabric {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.profetgit.travelerslantern.client.LanternShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Sodium's terrain draw: binds the lanterns' block (see LanternShader.terrain). */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer", remap = false)
public abstract class SodiumTerrainBindMixin {
    //? if >=26.4 {
    /*@WrapOperation(method = "render", require = 0, remap = false, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
    private CompiledRenderPipeline travelerslantern$bind(RenderPipeline pipeline, com.mojang.renderpearl.api.pipeline.RenderPassLayout.Subpass subpass,
                                                         Operation<CompiledRenderPipeline> original, @Local(argsOnly = true) RenderPass pass) {
        return LanternShader.terrain(pass, () -> original.call(pipeline, subpass));
    }
    *///?} else {
    @WrapOperation(method = "render", require = 0, remap = false, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"))
    private CompiledRenderPipeline travelerslantern$bind(RenderPipeline pipeline, Operation<CompiledRenderPipeline> original,
                                                         @Local(argsOnly = true) RenderPass pass) {
        return LanternShader.terrain(pass, () -> original.call(pipeline));
    }
    //?}
}
//?} else {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 26.3 Fabric only (see LanternShader): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class SodiumTerrainBindMixin {
}
*///?}
