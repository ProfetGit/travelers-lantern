package io.github.profetgit.travelerslantern.client;

import org.embeddedt.embeddium.impl.model.light.data.QuadLightData;
import org.embeddedt.embeddium.impl.model.quad.ModelQuadView;
import net.minecraft.core.BlockPos;

/** Embeddium 1.x: the lanterns' light on its quads ({@link QuadLight}). Only loaded when that mod is. */
public final class EmbeddiumLight {
    private EmbeddiumLight() {
    }

    public static void apply(ModelQuadView q, BlockPos pos, QuadLightData out) {
        if (!DynamicLight.active()) return;
        QuadLight.apply(out.lm, pos,
            q.getX(0), q.getY(0), q.getZ(0), q.getX(1), q.getY(1), q.getZ(1),
            q.getX(2), q.getY(2), q.getZ(2), q.getX(3), q.getY(3), q.getZ(3));
    }
}
