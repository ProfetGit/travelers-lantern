package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.4 {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.PipelineBuilder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import io.github.profetgit.travelerslantern.client.TerrainLight;
import org.spongepowered.asm.mixin.Mixin;

// Every pipeline compile ends here: vanilla's terrain from the resource reload, Sodium's when it is first drawn.
@Mixin(PipelineBuilder.class)
public abstract class PipelineBuilderMixin {
    @WrapMethod(require = 0, method = "compilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;Lcom/mojang/blaze3d/pipeline/ShaderSource;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline$Pending;")
    private CompiledRenderPipeline.Pending travelerslantern$patch(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, ShaderSource source,
                                                                 Operation<CompiledRenderPipeline.Pending> original) {
        return TerrainLight.compile(pipeline, source, s -> original.call(pipeline, subpass, s));
    }
}
*///?} else {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 26.4 only (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class PipelineBuilderMixin {
}
//?}
