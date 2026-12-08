package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Scene "colorlight" (needs Colorful Lighting, Sodium/Embeddium edition): at night a torch burns 6 blocks east of the
 * wearer. The packed light the game hands the mesh builders is read in the cell beside the torch (before the lantern is on
 * and after), in the cell at the wearer's hip and 8 blocks behind. Colorful Lighting packs red | green << 8 | sky << 16 |
 * blue << 20 with 15 on top: the lantern must come out warm (all three channels, not red only) and the torch's own colour
 * must stay where the lantern doesn't reach past it.
 */
final class ColorScene {
    static final int LENGTH = 130;
    private static final int G = Director.G;
    private static final boolean SWITCH = Boolean.getBoolean("travelers_lantern.test.noColor");
    private static int torchBefore, torchAfter, hip, far, behind, hipNoLantern;

    private ColorScene() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern",
            "fill 5 " + G + " -1 7 " + G + " 1 minecraft:stone", "setblock 6 " + (G + 1) + " 0 minecraft:torch");
    }

    static void tick(Minecraft mc, int t) {
        if (!Director.present("me.erykczy.colorfullighting.ColorfulLighting")) {
            if (t == 0) Director.check("colorlight", true, "Colorful Lighting not loaded: skipped");
            return;
        }
        if (t == 30) {
            torchBefore = at(mc, 6, 1);
            hipNoLantern = at(mc, 0, 0);
        }
        if (t == 40 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 100) {
            torchAfter = at(mc, 6, 1);
            hip = at(mc, 0, 0);
            far = at(mc, -8, 0);
            behind = at(mc, -1, 0);
            Director.still(mc, SWITCH ? "before" : "after");
            boolean torchLit = rgb(torchBefore)[0] > 0;
            Director.check("torch_coloured", torchLit && colored(torchBefore), "torch cell before the lantern: " + show(torchBefore) + ", no lantern at the hip: " + show(hipNoLantern));
            int[] h = rgb(hip), tb = rgb(torchBefore), ta = rgb(torchAfter);
            boolean warm = colored(hip) && h[0] > rgb(hipNoLantern)[0] + 40 && h[1] >= h[0] * 0.55 && h[2] > 0;
            Director.check("lantern_warm", warm, "at the hip: " + show(hip) + " (needs red, green and some blue: warm, not red only; packed " + hex(hip) + ")");
            int[] bh = rgb(behind);
            boolean warmBehind = colored(behind) && bh[0] > 150 && bh[1] >= bh[0] * 0.55 && bh[2] > 0;
            Director.check("lantern_warm_dark_side", warmBehind, "1 block behind the wearer, away from the torch: " + show(behind) + " (packed " + hex(behind) + ")");
            int body = mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, io.github.profetgit.travelerslantern.Compat.partialTick(mc));
            Director.check("wearer_lit", colored(body) && rgb(body)[0] > rgb(hipNoLantern)[0] + 40 && rgb(body)[1] >= rgb(body)[0] * 0.55, "the wearer's body light: " + show(body));
            boolean kept = colored(torchAfter) && ta[0] >= tb[0] && ta[1] >= tb[1] && ta[2] >= tb[2];
            Director.check("torch_kept", kept, "beside the torch with the lantern on: " + show(torchAfter) + " (was " + show(torchBefore) + ")");
            int[] f = rgb(far);
            Director.check("far_not_red", f[0] == 0 || f[1] >= f[0] * 0.55, "8 blocks behind, at the edge of the lantern: " + show(far));
            Director.check("hook_ran", DynamicLight.coloredMerges > 0, DynamicLight.coloredMerges + " colored lights merged, " + io.github.profetgit.travelerslantern.client.QuadLight.quads + " mesh quads lit");
        }
    }

    /** What the mesh builders get for the cell's centre: the world's colored light with the lantern's added the way the pipelines do. */
    private static int at(Minecraft mc, int dx, int dz) {
        int world = net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, new BlockPos(dx, G + 1, dz));
        return DynamicLight.apply(world, dx + 0.5, G + 1.5, dz + 0.5);
    }

    private static boolean colored(int p) {
        return p >>> 28 == 15;
    }

    private static int[] rgb(int p) {
        return colored(p) ? new int[] {p & 255, p >>> 8 & 255, p >>> 20 & 255} : new int[] {p & 0xFF, 0, 0};
    }

    private static String hex(int p) {
        return String.format(Locale.ROOT, "%08x", p);
    }

    private static String show(int p) {
        int[] c = rgb(p);
        return String.format(Locale.ROOT, "%s rgb %d %d %d", colored(p) ? "colored" : "plain", c[0], c[1], c[2]);
    }

    static void end(Minecraft mc) {
    }
}
