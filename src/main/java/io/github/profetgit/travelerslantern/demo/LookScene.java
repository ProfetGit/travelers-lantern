package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.client.Swing;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Scene "look": standing still at night, only the camera turns (yaw and head, like the mouse; the body is left to the
 * game). Three turns, each followed by a hold: a pan of 60 degrees over one second (the body hardly follows), a long
 * pan of 150 degrees over 1.5 seconds (the body trails the head), and a 90 degree flick in two ticks. Measures the
 * rod's angle from straight down, and how long it stays above its rest angle after each turn.
 */
final class LookScene {
    /** start tick, ticks it takes, degrees turned */
    private static final int[][] TURNS = {{10, 20, 60}, {50, 30, 150}, {110, 2, 90}};
    static final int LENGTH = 170;
    private static final String[] NAMES = {"pan", "long pan", "flick"};
    private static int simulated;
    private static double rest, bodyLag;
    private static final double[] MAX = new double[3], SETTLE = new double[3];

    private LookScene() {
    }

    private static float yawAt(int t) {
        float yaw = -90;
        for (int[] turn : TURNS) yaw += turn[2] * Mth.clamp((t - turn[0]) / (float) turn[1], 0, 1);
        return yaw;
    }

    static void start() {
        rest = bodyLag = 0;
        simulated = 0;
        java.util.Arrays.fill(MAX, 0);
        java.util.Arrays.fill(SETTLE, -1);
    }

    static void tick(Minecraft mc, int t) {
        if (t == 2 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        float yaw = yawAt(t);
        mc.player.setYRot(yaw);
        mc.player.setYHeadRot(yaw);
        if (Swing.debug(mc.player.getId()) != null) simulated++;
        double a = Director.lastAngle;
        if (t == TURNS[0][0] - 1) rest = a;
        for (int i = 0; i < TURNS.length; i++) {
            int end = TURNS[i][0] + TURNS[i][1], next = i + 1 < TURNS.length ? TURNS[i + 1][0] : LENGTH;
            if (t < TURNS[i][0] || t >= next) continue;
            MAX[i] = Math.max(MAX[i], a);
            if (t > end && a > rest + 3) SETTLE[i] = t - end;
            if (t == end) bodyLag = Math.max(bodyLag, Math.abs(Mth.wrapDegrees(yaw - mc.player.yBodyRot)));
        }
        if (t % 4 == 0) System.out.println(String.format(Locale.ROOT, "[bldemo] look t=%d yaw %.1f body %.1f rod %.2f", t, yaw, mc.player.yBodyRot, a));
    }

    static void finish() {
        StringBuilder sb = new StringBuilder();
        boolean ok = simulated > 100;
        for (int i = 0; i < TURNS.length; i++) {
            sb.append(String.format(Locale.ROOT, "%s max %.1f (over +3 deg for %.0f ticks after it), ", NAMES[i], MAX[i], SETTLE[i]));
            ok &= MAX[i] < rest + (i == 2 ? 14 : 10) && SETTLE[i] < 20;
        }
        Director.check("look_sway", ok, String.format(Locale.ROOT, "rod from straight down: rest %.1f, %sbody up to %.0f deg behind the camera when a turn ended, %d ticks simulated",
            rest, sb, bodyLag, simulated));
    }
}
