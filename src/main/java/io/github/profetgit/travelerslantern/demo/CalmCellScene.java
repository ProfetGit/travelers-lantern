package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.GhostLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Scene "calmcell": blocks mode (smooth light off) at night, and how often the light block that lights the world moves.
 * Two paths, each a walk with turns, a turn on the spot in the open and a turn on the spot beside a wall: the server's
 * cell (the mod on the server), then the client's own ghost light (a server without the mod). Counts cell changes and
 * back-and-forth flips (A, B, A within 10 ticks).
 */
final class CalmCellScene {
    private static final int G = Director.G;
    private static final int[] LEN = {140, 90, 90};
    private static final String[] PHASES = {"walk", "spin", "wall"};
    private static final int PATH = LEN[0] + LEN[1] + LEN[2];
    static final int LENGTH = PATH * 2 + 10;
    private static boolean smoothWas, lightWas, beltWas;
    private static BlockPos last, prev;
    private static int sinceChange, changes, flips, samples, missing;

    private CalmCellScene() {
    }

    static void start(Minecraft mc) {
        smoothWas = Config.get().smoothLight;
        lightWas = Config.get().light;
        beltWas = Config.get().clientBelt;
        Config.get().smoothLight = false;
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern",
            "fill -40 " + (G + 1) + " 28 40 " + (G + 3) + " 28 minecraft:air",
            "fill -2 " + (G + 1) + " -30 40 " + (G + 3) + " -30 minecraft:air",
            "fill -40 " + (G + 1) + " -42 40 " + (G + 3) + " -42 minecraft:air",
            "fill 0 " + (G + 1) + " 51 6 " + (G + 3) + " 51 minecraft:stone");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 2 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        int path = t / PATH, at = t % PATH;
        boolean ghost = path == 1;
        if (at == 0) {
            Config.get().light = !ghost;
            BeltClient.forceClientOnly = ghost;
            Config.get().clientBelt = ghost;
            if (ghost) Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern 2");
        }
        int phase = at < LEN[0] ? 0 : at < LEN[0] + LEN[1] ? 1 : 2;
        int p = at - (phase == 0 ? 0 : phase == 1 ? LEN[0] : LEN[0] + LEN[1]);
        String name = Director.name(mc);
        if (p == 0) {
            if (phase == 2) Director.cmd(mc, "tp " + name + " 3.5 " + (G + 1) + " 50.5 -90 0");
            else Director.cmd(mc, "tp " + name + " 0.5 " + (G + 1) + " 0.5 -90 0");
            last = prev = null;
            sinceChange = 99;
            changes = flips = samples = missing = 0;
        }
        float yaw = phase == 0 ? -90 + 70 * (float) Math.sin(p * 0.11) : -90 + p * 4f;
        mc.player.setYRot(yaw);
        mc.player.setYHeadRot(yaw);
        Director.hold(mc.options.keyUp, phase == 0 && p > 5);
        if (p >= 12) {
            BlockPos c = ghost ? GhostLight.cell() : Director.serverCell(mc);
            samples++;
            if (c == null) missing++;
            else {
                if (last != null && !c.equals(last)) {
                    changes++;
                    if (prev != null && c.equals(prev) && sinceChange <= 10) flips++;
                    prev = last;
                    sinceChange = 0;
                }
                last = c;
            }
            sinceChange++;
        }
        if (p == LEN[phase] - 1) {
            double secs = (samples) / 20.0;
            String id = (ghost ? "ghost_" : "server_") + PHASES[phase];
            double rate = changes / secs;
            Director.check(id, missing < samples / 4 && rate <= (phase == 0 ? 3.5 : 2.0) && flips == 0, String.format(Locale.ROOT,
                "%d cell changes in %.1f s = %.1f a second, %d back-and-forth flips, no cell on %d of %d ticks", changes, secs, rate, flips, missing, samples));
        }
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyUp, false);
        BeltClient.forceClientOnly = false;
        Config.get().smoothLight = smoothWas;
        Config.get().light = lightWas;
        Config.get().clientBelt = beltWas;
        Config.save();
        Director.cmd(mc, "fill 0 " + (G + 1) + " 51 6 " + (G + 3) + " 51 minecraft:air");
    }
}
