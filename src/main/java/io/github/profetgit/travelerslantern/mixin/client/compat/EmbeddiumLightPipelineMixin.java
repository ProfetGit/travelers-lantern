package io.github.profetgit.travelerslantern.mixin.client.compat;

import io.github.profetgit.travelerslantern.client.EmbeddiumLight;
import org.embeddedt.embeddium.impl.model.light.data.QuadLightData;
import org.embeddedt.embeddium.impl.model.quad.ModelQuadView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Embeddium 1.x's light pipelines, with its optional Forge one: belt-lantern light per vertex. */
@Pseudo
@Mixin(targets = {
    "org.embeddedt.embeddium.impl.model.light.smooth.SmoothLightPipeline",
    "org.embeddedt.embeddium.impl.model.light.flat.FlatLightPipeline",
    "org.embeddedt.embeddium.impl.render.chunk.light.ForgeLightPipeline"
}, remap = false)
public abstract class EmbeddiumLightPipelineMixin {
    @Inject(method = "calculate", at = @At("RETURN"), require = 0, remap = false)
    private void travelerslantern$dynamic(ModelQuadView quad, BlockPos pos, QuadLightData out, Direction cullFace, Direction lightFace, boolean shade,
                                      CallbackInfo ci) {
        EmbeddiumLight.apply(quad, pos, out);
    }
}
