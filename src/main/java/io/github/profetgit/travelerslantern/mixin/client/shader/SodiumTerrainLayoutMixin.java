package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if >=26.3 && fabric {
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sodium's lightmap bind group also declares the lanterns' uniform block. */
@Pseudo
//? if >=26.4 {
/*@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.shader.SodiumTerrainPipelines", remap = false)
*///?} else {
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.ShaderChunkRenderer", remap = false)
//?}
public abstract class SodiumTerrainLayoutMixin {
    @Shadow(remap = false)
    @Final
    @Mutable
    public static BindGroupLayout LIGHT_GROUP;

    @Inject(method = "<clinit>", at = @At("TAIL"), require = 0, remap = false)
    private static void travelerslantern$layout(CallbackInfo ci) {
        var uniforms = new ArrayList<>(LIGHT_GROUP.uniforms());
        uniforms.add(new BindGroupLayout.UniformDescription("u_Lanterns", UniformType.UNIFORM_BUFFER));
        LIGHT_GROUP = new BindGroupLayout(uniforms);
    }
}
//?} else {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 26.3 Fabric only (see LanternShader): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class SodiumTerrainLayoutMixin {
}
*///?}
