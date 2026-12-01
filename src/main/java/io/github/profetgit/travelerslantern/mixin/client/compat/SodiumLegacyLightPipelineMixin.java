package io.github.profetgit.travelerslantern.mixin.client.compat;

import io.github.profetgit.travelerslantern.client.SodiumLegacyLight;
import me.jellysquid.mods.sodium.client.model.light.data.QuadLightData;
import me.jellysquid.mods.sodium.client.model.quad.ModelQuadView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light pipelines of Sodium 0.5 and its older forks (Embeddium 0.3 on 1.20.1, with its optional Forge pipeline): belt-lantern light per vertex. */
@Pseudo
@Mixin(targets = {
    "me.jellysquid.mods.sodium.client.model.light.smooth.SmoothLightPipeline",
    "me.jellysquid.mods.sodium.client.model.light.flat.FlatLightPipeline",
    "org.embeddedt.embeddium.render.chunk.light.ForgeLightPipeline"
}, remap = false)
public abstract class SodiumLegacyLightPipelineMixin {
    @Inject(method = "calculate", at = @At("RETURN"), require = 0, remap = false)
    private void travelerslantern$dynamic(ModelQuadView quad, BlockPos pos, QuadLightData out, Direction cullFace, Direction lightFace, boolean shade,
                                      CallbackInfo ci) {
        SodiumLegacyLight.apply(quad, pos, out);
    }
}
