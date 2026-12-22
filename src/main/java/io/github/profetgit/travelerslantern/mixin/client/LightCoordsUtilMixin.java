package io.github.profetgit.travelerslantern.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.travelerslantern.client.DynamicLight;
//? if >=26.2 {
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Belt-lantern light wherever vanilla looks up a block's light in the world: chunk meshes (vanilla's renderer), fluids,
 * particles, block entities. Only for the real world and its chunk-building copies, not for GUI renders of blocks.
 */
@Mixin(value = LightCoordsUtil.class, priority = 800)
public abstract class LightCoordsUtilMixin {
    // Sodium Dynamic Lights injects at this method's end and always returns early with its own light added: this mixin has
    // to apply first (priority below its 900) and change the value, so theirs starts from ours and both lights add up
    @ModifyReturnValue(method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
        at = @At("RETURN"))
    private static int travelerslantern$dynamic(int packed, LightCoordsUtil.BrightnessGetter getter, BlockAndLightGetter level, BlockState state, BlockPos pos) {
        if (!DynamicLight.active() || !(level instanceof ClientLevel || level instanceof RenderSectionRegion || io.github.profetgit.travelerslantern.Compat.worldView(level))) return packed;
        // vanilla's smooth-lighting blend treats a corner cell with no light (inside a block) as missing and uses the face's own light; a lantern's light inside solid blocks would flip that at the edge of its reach, popping the dark corners
        if (io.github.profetgit.travelerslantern.Compat.solid(state, level, pos)) return packed;
        if (level instanceof RenderSectionRegion && !DynamicLight.sectionHook()) return packed;
        return DynamicLight.apply(packed, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
//?} else if >=26.1 {
/*import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Belt-lantern light wherever vanilla looks up a block's light in the world (26.1: LevelRenderer.getLightCoords, before 26.2 moved it to LightCoordsUtil).
@Mixin(value = LevelRenderer.class, priority = 800)
public abstract class LightCoordsUtilMixin {
    @ModifyReturnValue(method = "getLightCoords(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
        at = @At("RETURN"))
    private static int travelerslantern$dynamic(int packed, LevelRenderer.BrightnessGetter getter, BlockAndLightGetter level, BlockState state, BlockPos pos) {
        if (!DynamicLight.active() || !(level instanceof ClientLevel || level instanceof RenderSectionRegion || io.github.profetgit.travelerslantern.Compat.worldView(level))) return packed;
        if (io.github.profetgit.travelerslantern.Compat.solid(state, level, pos)) return packed;
        if (level instanceof RenderSectionRegion && !DynamicLight.sectionHook()) return packed;
        return DynamicLight.apply(packed, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
*///?} else {
/*import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Belt-lantern light wherever vanilla looks up a block's light in the world (before 26.2 LevelRenderer.getLightColor).
@Mixin(value = LevelRenderer.class, priority = 800)
public abstract class LightCoordsUtilMixin {
    @ModifyReturnValue(method = "getLightColor(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
        at = @At("RETURN"))
    private static int travelerslantern$dynamic(int packed, LevelRenderer.BrightnessGetter getter, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        if (!DynamicLight.active() || !(level instanceof ClientLevel || level instanceof RenderSectionRegion || io.github.profetgit.travelerslantern.Compat.worldView(level))) return packed;
        // vanilla's smooth-lighting blend treats a corner cell with no light (inside a block) as missing and uses the face's own light; a lantern's light inside solid blocks would flip that at the edge of its reach, popping the dark corners
        if (io.github.profetgit.travelerslantern.Compat.solid(state, level, pos)) return packed;
        if (level instanceof RenderSectionRegion && !DynamicLight.sectionHook()) return packed;
        return DynamicLight.apply(packed, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
*///?}
