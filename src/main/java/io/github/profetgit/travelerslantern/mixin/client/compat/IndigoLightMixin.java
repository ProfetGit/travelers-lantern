package io.github.profetgit.travelerslantern.mixin.client.compat;

//? if >=26.2 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// Fabric API's Indigo renderer builds chunk meshes with its own light lookup (it never calls the game's, which the
// LightCoordsUtilMixin hooks), so with Fabric API and no Sodium only entities and foliage-like flat models took the
// belt-lantern light. Every Indigo mesh light goes through this one method.
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.aocalc.AoCalculator", remap = false, priority = 800)
public abstract class IndigoLightMixin {
    @ModifyReturnValue(method = "getLightmapCoordinates", at = @At("RETURN"), require = 0, remap = false)
    private static int travelerslantern$dynamic(int packed, BlockAndLightGetter level, BlockState state, BlockPos pos) {
        if (!DynamicLight.active() || !(level instanceof ClientLevel || level instanceof RenderSectionRegion || io.github.profetgit.travelerslantern.Compat.worldView(level))) return packed;
        if (!(level instanceof RenderSectionRegion ? DynamicLight.sectionHook() : DynamicLight.meshHook())) return packed;
        return DynamicLight.apply(packed, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// Fabric API's Indigo renderer builds chunk meshes with its own light lookup (it never calls the game's, which the
// LightCoordsUtilMixin hooks), so with Fabric API and no Sodium only entities and foliage-like flat models took the
// belt-lantern light. Every Indigo mesh light goes through this one method.
@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.aocalc.AoCalculator", remap = false, priority = 800)
public abstract class IndigoLightMixin {
    @ModifyReturnValue(method = "getLightmapCoordinates", at = @At("RETURN"), require = 0, remap = false)
    private static int travelerslantern$dynamic(int packed, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        if (!DynamicLight.active() || !(level instanceof ClientLevel || level instanceof RenderSectionRegion || io.github.profetgit.travelerslantern.Compat.worldView(level))) return packed;
        if (!(level instanceof RenderSectionRegion ? DynamicLight.sectionHook() : DynamicLight.meshHook())) return packed;
        return DynamicLight.apply(packed, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
*///?}
