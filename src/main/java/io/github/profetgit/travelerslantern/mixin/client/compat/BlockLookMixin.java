package io.github.profetgit.travelerslantern.mixin.client.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.travelerslantern.Compat;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * BlockLook, the library Snappy Blocks, Timber and Veinminer draw moving blocks with, fades a copy's light into the world's
 * stored light as it moves, which the lantern is not in: a breaking block went nearly black in its last moments. Its mesh at
 * rest gets the lantern through Compat.worldView; this is every vertex after that step. MixinPlugin checks the fields.
 */
@Pseudo
@Mixin(targets = "io.github.profetgit.blocklook.Copy", remap = false)
public abstract class BlockLookMixin {
    @Shadow(remap = false) @Final private double camX;
    @Shadow(remap = false) @Final private double camY;
    @Shadow(remap = false) @Final private double camZ;
    @Shadow(remap = false) @Final private Quaternionf viewToWorld;

    /** Colour in the high half, packed light in the low one; the place is camera-relative (before 1.20.5 also turned with the view). */
    @ModifyReturnValue(method = "paint", at = @At("RETURN"), require = 0, remap = false)
    private long travelerslantern$dynamic(long painted, boolean ao, boolean follow, float x, float y, float z) {
        if (!DynamicLight.active() || Compat.NO_LOOK) return painted;
        double wx = x, wy = y, wz = z;
        if (viewToWorld != null) {
            Vector3f v = viewToWorld.transform(x, y, z, new Vector3f());
            wx = v.x;
            wy = v.y;
            wz = v.z;
        }
        return painted & 0xFFFFFFFF00000000L | DynamicLight.apply((int) painted, wx + camX, wy + camY, wz + camZ) & 0xFFFFFFFFL;
    }
}
