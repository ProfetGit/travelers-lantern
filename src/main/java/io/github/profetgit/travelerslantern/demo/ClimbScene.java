package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.server.Lights;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * Scene "climb": a sealed dark room, a ladder and a two-high column of vines on the north wall. The wearer stands on the
 * floor, stands in the ladder, climbs it, and stands in the vines: the cells round the wearer must stay lit as on the
 * floor, and the server must still have a cell for the lantern. First with this client lighting the lantern itself
 * (smooth), then as a client that is shown the server's light block.
 */
final class ClimbScene {
    private static final int G = Director.G;
    private static final int LADDER_X = 3, VINE_X = 8, WALL = -6;
    private static final int PHASE = 200;
    static final int LENGTH = PHASE * 2 + 10;
    private static boolean smoothWas;
    private static float reference;

    private ClimbScene() {
    }

    static void start(Minecraft mc) {
        smoothWas = Config.get().smoothLight;
        Config.get().smoothLight = true;
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern",
            "fill -6 " + G + " -6 12 " + (G + 6) + " 6 minecraft:stone hollow");
        for (int y = 1; y <= 4; y++) Director.cmd(mc, "setblock " + LADDER_X + " " + (G + y) + " " + (WALL + 1) + " minecraft:ladder[facing=south]");
        for (int y = 1; y <= 2; y++) Director.cmd(mc, "setblock " + VINE_X + " " + (G + y) + " " + (WALL + 1) + " minecraft:vine[north=true]");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == PHASE) Config.get().smoothLight = false;
        int at = t % PHASE;
        String side = t < PHASE ? "smooth_" : "blocks_";
        String name = Director.name(mc);
        if (at == 0) Director.cmd(mc, "tp " + name + " 0.5 " + (G + 1) + " " + (WALL + 1.5) + " -90 0");
        Director.hold(mc.options.keyUp, (at >= 50 && at < 68) || (at >= 80 && at < 100) || (at >= 142 && at < 165));
        if (at == 40) check(mc, side + "floor", true);
        if (at == 70) Director.cmd(mc, "tp " + name + " " + (LADDER_X + 0.5) + " " + mc.player.getY() + " " + (WALL + 1.5) + " 180 0");
        if (at == 78) {
            check(mc, side + "ladder", false);
            Director.still(mc, side + "ladder");
        }
        if (at == 98) check(mc, side + "climbing", false);
        if (at == 130) Director.cmd(mc, "tp " + name + " ~ ~ ~ -90 0");
        if (at == 190) {
            check(mc, side + "vines", false);
            Director.still(mc, side + "vines");
        }
    }

    /** Light the game itself finds in the cells round the wearer, away from the wall, and the server's cell for the lantern. */
    private static void check(Minecraft mc, String name, boolean ref) {
        BlockPos p = mc.player.blockPosition();
        float sum = 0;
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) for (int dz = 0; dz <= 3; dz++) for (int dy = -1; dy <= 1; dy++) {
            BlockPos q = p.offset(dx, dy, dz);
            if (!mc.level.getBlockState(q).isAir()) continue;
            sum += (net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, q) & 0xFFFF) / 16F;
            n++;
        }
        float mean = n == 0 ? 0 : sum / n;
        if (ref) reference = mean;
        BlockPos cell = Director.serverCell(mc);
        boolean shown = cell != null && mc.level.getBlockState(cell).is(Blocks.LIGHT);
        boolean blocks = !Config.get().smoothLight;
        Director.check(name, mean >= reference * 0.7 && reference > 4 && cell != null && (!blocks || shown), String.format(Locale.ROOT,
            "wearer at %s, mean light of %d air cells round it %.2f (floor %.2f), server cell %s%s, %s", p.toShortString(), n, mean, reference,
            cell == null ? "none" : cell.toShortString(), blocks ? (shown ? " shown as a light block" : " NOT shown to this client") : "", Lights.status()));
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyUp, false);
        Config.get().smoothLight = smoothWas;
        Config.save();
        Director.cmd(mc, "fill -6 " + (G + 1) + " -6 12 " + (G + 6) + " 6 minecraft:air",
            "fill -6 " + G + " -6 12 " + G + " 6 minecraft:grass_block");
    }
}
