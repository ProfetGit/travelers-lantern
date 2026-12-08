package io.github.profetgit.travelerslantern.client;

import net.minecraft.core.BlockPos;

/**
 * The lanterns' light on one quad of a chunk mesh built by Sodium or Embeddium: added per vertex, at the vertex's exact
 * position, so it stays smooth. Vertex positions are relative to the block.
 */
public final class QuadLight {
    /** Test hook (dev runs only): quads lit through a Sodium or Embeddium light pipeline within a lantern's reach. */
    public static volatile long quads;

    private QuadLight() {
    }

    public static void apply(int[] lm, BlockPos pos, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        if (!DynamicLight.meshHook() || !DynamicLight.reaches(pos.getX(), pos.getY(), pos.getZ())) return;
        if (DynamicLight.COUNT) quads++;
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0;
        float bx = x2 - x0, by = y2 - y0, bz = z2 - z0;
        // the face normal from the winding (counter-clockwise seen from outside)
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        boolean faced = len > 1e-6F;
        if (faced) {
            nx /= len;
            ny /= len;
            nz /= len;
        }
        lm[0] = lit(lm[0], faced, pos.getX() + (double) x0, pos.getY() + (double) y0, pos.getZ() + (double) z0, nx, ny, nz);
        lm[1] = lit(lm[1], faced, pos.getX() + (double) x1, pos.getY() + (double) y1, pos.getZ() + (double) z1, nx, ny, nz);
        lm[2] = lit(lm[2], faced, pos.getX() + (double) x2, pos.getY() + (double) y2, pos.getZ() + (double) z2, nx, ny, nz);
        lm[3] = lit(lm[3], faced, pos.getX() + (double) x3, pos.getY() + (double) y3, pos.getZ() + (double) z3, nx, ny, nz);
    }

    private static int lit(int packed, boolean faced, double x, double y, double z, float nx, float ny, float nz) {
        return faced ? DynamicLight.applyFace(packed, x, y, z, nx, ny, nz) : DynamicLight.apply(packed, x, y, z);
    }
}
