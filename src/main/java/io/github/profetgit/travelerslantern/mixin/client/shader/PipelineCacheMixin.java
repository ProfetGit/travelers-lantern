package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.4 && fabric {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.PipelineBuilder;
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import io.github.profetgit.travelerslantern.client.LanternShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Compiles Sodium's terrain pipelines with the lantern light patched in.
@Mixin(PipelineCache.class)
public abstract class PipelineCacheMixin {
    @WrapOperation(method = "get(Lcom/mojang/blaze3d/pipeline/PipelineCache$Key;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;",
        require = 0, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/pipeline/PipelineBuilder;compilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;Lcom/mojang/blaze3d/pipeline/ShaderSource;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline$Pending;"))
    private CompiledRenderPipeline.Pending travelerslantern$patch(PipelineBuilder builder, RenderPipeline pipeline, RenderPassLayout.Subpass subpass,
                                                                 ShaderSource source, Operation<CompiledRenderPipeline.Pending> original) {
        return LanternShader.compile(pipeline, source, patched -> original.call(builder, pipeline, subpass, patched));
    }
}
*///?} elif >=26.3 && fabric {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import io.github.profetgit.travelerslantern.client.LanternShader;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Compiles Sodium's terrain pipelines with the lantern light patched in. */
@Mixin(PipelineCache.class)
public abstract class PipelineCacheMixin {
    @WrapOperation(method = "get", require = 0, at = @At(value = "INVOKE",
        target = "Lcom/mojang/renderpearl/api/device/GpuDevice;compilePipeline(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/ShaderSource;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<CompiledRenderPipeline.Pending> travelerslantern$patch(GpuDevice device, RenderPipeline pipeline, ShaderSource source,
                                                                                    Executor executor, Operation<CompletableFuture<CompiledRenderPipeline.Pending>> original) {
        return LanternShader.compile(device, pipeline, source, executor, original);
    }
}
//?} else {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 26.3 Fabric only (see LanternShader): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class PipelineCacheMixin {
}
*///?}
