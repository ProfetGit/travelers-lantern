package io.github.profetgit.travelerslantern.client;

import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.minecraft.core.BlockPos;

/**
 * Sodium (0.6 and newer) builds chunk meshes with its own light pipelines, which keep whole light levels per block; the
 * lanterns' light is added afterwards ({@link QuadLight}). Only loaded when Sodium is.
 */
public final class SodiumLight {
    /** Sodium 0.9.3-beta.2 renamed the quad accessors getX to sodium$getX; a call to the missing one is a NoSuchMethodError. */
    private interface Reader {
        float x(ModelQuadView q, int i);

        float y(ModelQuadView q, int i);

        float z(ModelQuadView q, int i);
    }

    private static final Reader READER = prefixed() ? new Reader() {
        public float x(ModelQuadView q, int i) { return q.sodium$getX(i); }
        public float y(ModelQuadView q, int i) { return q.sodium$getY(i); }
        public float z(ModelQuadView q, int i) { return q.sodium$getZ(i); }
    } : new Reader() {
        public float x(ModelQuadView q, int i) { return q.getX(i); }
        public float y(ModelQuadView q, int i) { return q.getY(i); }
        public float z(ModelQuadView q, int i) { return q.getZ(i); }
    };

    private static boolean prefixed() {
        try {
            ModelQuadView.class.getMethod("sodium$getX", int.class);
            return true;
        } catch (Throwable absent) {
            return false;
        }
    }

    private SodiumLight() {
    }

    public static void apply(ModelQuadView quad, BlockPos pos, QuadLightData out) {
        if (!DynamicLight.active()) return;
        Reader r = READER;
        QuadLight.apply(out.lm, pos,
            r.x(quad, 0), r.y(quad, 0), r.z(quad, 0), r.x(quad, 1), r.y(quad, 1), r.z(quad, 1),
            r.x(quad, 2), r.y(quad, 2), r.z(quad, 2), r.x(quad, 3), r.y(quad, 3), r.z(quad, 3));
    }
}
