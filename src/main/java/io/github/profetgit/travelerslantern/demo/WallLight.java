package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Scene "wall_light": at night, in third person, the lantern-side hip against something solid, so the lantern hangs or
 * swings inside it. First along a tall wall (standing, walking along it), then a sidestep from two blocks off into a
 * tall wall, a single block and a two-high wall. The lantern's light on the surfaces around, at points that move with
 * the player, must not jump from one tick to the next, and once the player stands the light must stand too.
 */
final class WallLight {
    private static final int G = Director.G;
    private static final String[] KINDS = {"wall", "block", "low_wall"};
    /** When the sidesteps start, how long each takes, and where its obstacle stands (the first uses the tall wall). */
    private static final int FIRST = 120, EACH = 60, X0 = 40, GAP = 12;
    static final int LENGTH = FIRST + EACH * KINDS.length + 5;

    private static float[] prev, prevDelta;
    private static Vec3 prevSrc;
    private static float worst;
    private static int flips, worstTick, inside, ticks;
    private static double deepest, lateMove;
    private static final StringBuilder log = new StringBuilder();

    private WallLight() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "fill -3 " + (G + 1) + " -1 24 " + (G + 4) + " -1 minecraft:stone");
        for (int k = 1; k < KINDS.length; k++) {
            int x = X0 + GAP * k;
            int top = "low_wall".equals(KINDS[k]) ? G + 2 : G + 1;
            Director.cmd(mc, "fill " + (x - 3) + " " + (G + 1) + " -1 " + (x + 3) + " " + top + " -1 minecraft:stone");
        }
        Director.cmd(mc, "tp " + Director.name(mc) + " 0.5 " + (G + 1) + " 0.31 -90 0");
        reset();
    }

    private static void reset() {
        prev = prevDelta = null;
        prevSrc = null;
        worst = 0;
        flips = worstTick = inside = ticks = 0;
        deepest = lateMove = 0;
        log.setLength(0);
    }

    static void tick(Minecraft mc, int t) {
        if (t == 3 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        // into the wall a little while walking, so the hip rubs along it
        boolean walking = t >= 50 && t < 90;
        float yaw = walking ? -97 : -90;
        mc.player.setYRot(yaw);
        mc.player.setYHeadRot(yaw);
        Director.hold(mc.options.keyUp, walking);
        if (t == 40) Director.still(mc, "standing");
        int k = t < FIRST ? -1 : (t - FIRST) / EACH, at = t < FIRST ? t : (t - FIRST) % EACH;
        if (k >= KINDS.length) {
            Director.hold(mc.options.keyLeft, false);
            return;
        }
        if (k >= 0) {
            if (at == 0) {
                if (k == 0) finish("rub", false);
                Director.cmd(mc, "tp " + Director.name(mc) + " " + (k == 0 ? "~" : String.valueOf(X0 + GAP * k + 0.5)) + " " + (G + 1) + " 2.5");
            }
            Director.hold(mc.options.keyLeft, at >= 8 && at < 30);
            if (at == 40) Director.still(mc, KINDS[k]);
        }
        // not while the lantern is hung and settles, nor over a teleport
        boolean measured = k < 0 ? t >= 20 : at >= 8;
        if (measured) measure(mc, t, k < 0 ? t >= 110 : at >= 45);
        if (k >= 0 && at == EACH - 1) finish(KINDS[k], true);
    }

    private static void measure(Minecraft mc, int t, boolean late) {
        Vec3 src = DynamicLight.sourceOf(mc.player.getId());
        if (src == null) return;
        ticks++;
        if (src.z < 0) inside++;
        deepest = Math.max(deepest, -src.z);
        if (late && prevSrc != null) lateMove = Math.max(lateMove, src.distanceTo(prevSrc));
        prevSrc = src;
        double px = mc.player.getX();
        float[] now = new float[13 * (7 * 2 + 5 + 2)];
        int k = 0;
        for (int a = -6; a <= 6; a++) {
            double x = px + a * 0.5;
            for (int b = 0; b <= 6; b++) {
                double y = G + 1 + b * 0.5;
                // the face towards the player (Sodium's per-face path) and the air cell in front of it (the plain path)
                now[k++] = DynamicLight.atFace(x, y, 0, 0, 0, 1);
                now[k++] = DynamicLight.at(x, y, 0.5);
            }
            for (int c = 0; c <= 4; c++) now[k++] = DynamicLight.atFace(x, G + 1, c * 0.5, 0, 1, 0);
            // the top of a single block and of the low wall
            now[k++] = DynamicLight.atFace(x, G + 2, -0.5, 0, 1, 0);
            now[k++] = DynamicLight.atFace(x, G + 3, -0.5, 0, 1, 0);
        }
        if (prev != null) {
            float w = 0;
            for (int i = 0; i < now.length; i++) w = Math.max(w, Math.abs(now[i] - prev[i]));
            if (prevDelta != null) {
                for (int i = 0; i < now.length; i++) {
                    float d = now[i] - prev[i], p = prevDelta[i];
                    if (Math.abs(d) >= 2 && Math.abs(p) >= 2 && d * p < 0) flips++;
                }
            }
            float[] delta = new float[now.length];
            for (int i = 0; i < now.length; i++) delta[i] = now[i] - prev[i];
            prevDelta = delta;
            if (w > worst) {
                worst = w;
                worstTick = t;
            }
            log.append(String.format(Locale.ROOT, "%d:%.1f/%.2f,%.2f ", t, w, src.z, src.y - G - 1));
        }
        prev = now;
    }

    private static void finish(String name, boolean intoIt) {
        Director.check("steady_" + name, worst <= 3 && flips == 0 && lateMove <= 0.02 && (!intoIt || inside > 0), String.format(Locale.ROOT,
            "biggest change of the light around in one tick %.2f (tick %d), %d back-and-forth flips of 2+ levels; standing at the end the "
                + "light's source moved up to %.3f blocks a tick; it was past the face on %d of %d ticks, at most %.2f blocks deep; "
                + "per tick change/source z,height: %s", worst, worstTick, flips, lateMove, inside, ticks, deepest, log.toString().trim()));
        reset();
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyLeft, false);
        Director.cmd(mc, "fill -3 " + (G + 1) + " -1 24 " + (G + 4) + " -1 minecraft:air");
        for (int k = 1; k < KINDS.length; k++) {
            int x = X0 + GAP * k;
            Director.cmd(mc, "fill " + (x - 3) + " " + (G + 1) + " -1 " + (x + 3) + " " + (G + 2) + " -1 minecraft:air");
        }
    }
}
