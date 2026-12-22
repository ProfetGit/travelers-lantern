package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.profetgit.travelerslantern.client.TerrainLight;
import java.util.Map;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Terrain pipelines, vanilla's and Sodium's, declare the lanterns' uniform block.
@Mixin(RenderPipeline.Builder.class)
public abstract class RenderPipelineBuilderMixin {
    @Shadow @Final private Map<ShaderType, Identifier> shaders;

    @Inject(method = "build", at = @At("HEAD"))
    private void travelerslantern$declare(CallbackInfoReturnable<RenderPipeline> cir) {
        TerrainLight.declare(shaders.get(ShaderType.FRAGMENT), (RenderPipeline.Builder) (Object) this);
    }
}
*///?} else {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 26.4 only (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class RenderPipelineBuilderMixin {
}
//?}
