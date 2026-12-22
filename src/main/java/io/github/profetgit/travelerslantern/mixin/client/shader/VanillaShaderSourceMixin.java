package io.github.profetgit.travelerslantern.mixin.client.shader;

//? if <1.21.2 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.Program;
import io.github.profetgit.travelerslantern.client.TerrainLight;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla's shader files on their way to the compiler: the terrain layers' vertex shaders get the lanterns' light.
@Mixin(Program.class)
public abstract class VanillaShaderSourceMixin {
    @WrapOperation(method = "compileShaderInternal", require = 0, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;process(Ljava/lang/String;)Ljava/util/List;"))
    private static List<String> travelerslantern$patch(GlslPreprocessor preprocessor, String text, Operation<List<String>> original) {
        return original.call(preprocessor, TerrainLight.vanillaSource(text));
    }
}
*///?} else {
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

// 1.21.1 and 1.20.1 only (see TerrainLight): a placeholder with no target elsewhere.
@Pseudo
@Mixin(targets = "io.github.profetgit.travelerslantern.NoShaderLight")
public abstract class VanillaShaderSourceMixin {
}
//?}
