package io.github.profetgit.travelerslantern.client;

import me.jellysquid.mods.sodium.client.model.light.data.QuadLightData;
import me.jellysquid.mods.sodium.client.model.quad.ModelQuadView;
import net.minecraft.core.BlockPos;

/** Sodium 0.5 and its older forks (Embeddium 0.3 on 1.20.1): the lanterns' light on its quads ({@link QuadLight}). Only loaded when that mod is. */
public final class SodiumLegacyLight {
    private SodiumLegacyLight() {
    }

    public static void apply(ModelQuadView q, BlockPos pos, QuadLightData out) {
        if (!DynamicLight.active()) return;
        QuadLight.apply(out.lm, pos,
            q.getX(0), q.getY(0), q.getZ(0), q.getX(1), q.getY(1), q.getZ(1),
            q.getX(2), q.getY(2), q.getZ(2), q.getX(3), q.getY(3), q.getZ(3));
    }
}
