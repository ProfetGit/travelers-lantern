package io.github.profetgit.travelerslantern.demo;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.client.Swing;
import io.github.profetgit.travelerslantern.compat.Iris;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Scene "extra": a SIMULATION of a mod that draws the player's own body too (no such mod is installed). The belt layer
 * is drawn again with the body shifted, turned and leaned: as a second draw in the world pass, as a second draw outside
 * it, and as the only draw, outside it (what first person looks like with such a mod, seen from the third-person
 * camera). Every draw's rod is read back in the wearer's body frame.
 */
public final class ExtraDraw {
    private enum Mode {
        OFF, TWICE_WORLD, TWICE_OUTSIDE, ONLY_OUTSIDE
    }

    private static final float TURN = 35, LEAN = (float) Math.toRadians(18);
    private static Mode mode = Mode.OFF;
    private static boolean watching, drawing, extra;
    /** Degrees added to the body yaw of the draw in progress. */
    public static float turn;

    private static Vector3f main, other, last;
    private static double lastT, onlyFrom, onlyTo, held;
    private static double maxApart, maxStep, maxOmega;
    private static int pairs, frames, snaps, onlyFrames, maxStepTick, drawnBefore, clinksBefore;
    private static Vector3f onlyFirst;
    private static double onlyMoved;

    private ExtraDraw() {
    }

    public static boolean wraps(int id) {
        Minecraft mc = Minecraft.getInstance();
        // a shadow pass keeps drawing the real body: the simulated mod is not part of it
        return watching && !drawing && !Iris.renderingShadows() && mc.player != null && id == mc.player.getId();
    }

    public static void run(PoseStack ps, Matrix4fc root, Runnable layer) {
        drawing = true;
        try {
            if (mode != Mode.ONLY_OUTSIDE) layer.run();
            if (mode == Mode.OFF) return;
            ps.pushPose();
            // in entity space (the camera taken out): turned about the feet, leaned at the hip, shifted back and aside
            Matrix4f moved = new Matrix4f().translate(-0.3F, 0, 0.25F).rotateY((float) -Math.toRadians(TURN))
                .translate(0, 0.75F, 0).rotateZ(LEAN).translate(0, -0.75F, 0);
            Matrix4f pose = new Matrix4f(root).mul(moved).mul(new Matrix4f(root).invert()).mul(ps.last().pose());
            ps.last().pose().set(pose);
            extra = true;
            turn = TURN;
            layer.run();
            ps.popPose();
        } finally {
            extra = false;
            turn = 0;
            drawing = false;
        }
    }

    public static boolean world(boolean pass) {
        return extra ? pass && mode == Mode.TWICE_WORLD : pass;
    }

    public static void drawn(Matrix4fc hook, Quaternionf q, float bodyRot) {
        if (!drawing) return;
        Vector3f d = q.transform(new Vector3f(0, 1, 0));
        hook.transformDirection(d).normalize().rotateY((float) Math.toRadians(bodyRot));
        if (extra) other = d;
        else main = d;
    }

    static void start() {
        mode = Mode.OFF;
        watching = true;
        main = other = last = onlyFirst = null;
        maxApart = maxStep = maxOmega = onlyMoved = 0;
        pairs = frames = snaps = onlyFrames = maxStepTick = 0;
        lastT = onlyFrom = onlyTo = held = Double.NaN;
    }

    static void tick(Minecraft mc, int t) {
        if (t == 2 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 30) mode = Mode.TWICE_WORLD;
        if (t == 70) mode = Mode.TWICE_OUTSIDE;
        if (t == 110) mode = Mode.ONLY_OUTSIDE;
        if (t == 150) mode = Mode.OFF;
        if (t == 50) Director.still(mc, "second_in_world_pass");
        if (t == 90) Director.still(mc, "second_outside");
        if (t == 133) Director.still(mc, "only_outside_a");
        if (t == 145) Director.still(mc, "only_outside_b");
        // the inventory in plain first person: its preview is the only draw, and it must not move the swing
        if (t == 175) {
            watching = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (t == 178) mc.gui.setScreen(new InventoryScreen(mc.player));
        if (t == 184) held = simTime(mc);
        if (t == 192) Director.still(mc, "inventory_first_person");
        if (t == 196) {
            double now = simTime(mc);
            Director.check("inventory_never_steps", now == held, String.format(Locale.ROOT, "swing time %.3f, %.3f twelve ticks later", held, now));
            mc.gui.setScreen(null);
        }
        // walking on in plain first person: nothing but a shader pack's shadow pass draws the player
        Director.hold(mc.options.keyUp, t >= 20 && t < 170 && !(t >= 122 && t < 130) || t >= 198 && t < 222);
        if (t == 202) {
            held = simTime(mc);
            drawnBefore = BeltLayer.drawnLocal;
            clinksBefore = Swing.clinksPlayed;
        }
        if (t == 222) {
            double now = simTime(mc);
            Director.check("first_person_never_steps", now == held && Swing.clinksPlayed == clinksBefore, String.format(Locale.ROOT,
                "walking in plain first person: swing time %.3f then %.3f, %d clinks, %d lantern draws (shadow pass)",
                held, now, Swing.clinksPlayed - clinksBefore, BeltLayer.drawnLocal - drawnBefore));
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    private static double simTime(Minecraft mc) {
        double[] sw = Swing.debug(mc.player.getId());
        return sw == null ? Double.NaN : sw[9];
    }

    static void onFrame(Minecraft mc, int t) {
        if (!watching) return;
        Vector3f d = main != null ? main : other;
        if (d == null || t < 25) {
            main = other = null;
            return;
        }
        double now = simTime(mc);
        if (main != null && other != null) {
            pairs++;
            maxApart = Math.max(maxApart, Math.toDegrees(main.angle(other)));
        }
        if (last != null) {
            double step = Math.toDegrees(last.angle(d)), dt = now - lastT;
            frames++;
            if (step > maxStep) {
                maxStep = step;
                maxStepTick = t;
            }
            if (dt > 1e-4 && dt < 0.2) maxOmega = Math.max(maxOmega, step / dt);
            if (step > Director.SNAP_DEG) snaps++;
        }
        if (mode == Mode.ONLY_OUTSIDE && t >= 112) {
            if (onlyFirst == null) {
                onlyFirst = d;
                onlyFrom = now;
            }
            onlyTo = now;
            onlyFrames++;
            onlyMoved = Math.max(onlyMoved, Math.toDegrees(onlyFirst.angle(d)));
        }
        last = d;
        lastT = now;
        main = other = null;
    }

    static void end() {
        watching = false;
        mode = Mode.OFF;
        Director.check("sim_same_rod", pairs > 50 && maxApart < 1, String.format(Locale.ROOT,
            "simulated second draw: %d frames with both, rods at most %.1f deg apart", pairs, maxApart));
        Director.check("sim_smooth", frames > 100 && snaps == 0 && maxOmega < Director.MAX_OMEGA, String.format(Locale.ROOT,
            "%d frames, biggest rod move in one frame %.1f deg (tick %d), fastest %.0f deg/s, %d frames over %.0f deg",
            frames, maxStep, maxStepTick, maxOmega, snaps, Director.SNAP_DEG));
        Director.check("sim_only_swings", onlyFrames > 20 && onlyTo - onlyFrom > 1 && onlyMoved > 5, String.format(Locale.ROOT,
            "simulated only draw: %d frames, swing time advanced %.2f s, rod moved up to %.1f deg", onlyFrames, onlyTo - onlyFrom, onlyMoved));
    }
}
