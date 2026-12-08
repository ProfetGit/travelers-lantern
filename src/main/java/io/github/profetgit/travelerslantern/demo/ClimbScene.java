package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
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
    private static final int HARD = 330, BX = 24;
    static final int LENGTH = PHASE * 2 + HARD * 2 + 10;
    static boolean hard;
    private static boolean smoothWas;
    private static float reference, hardReference;
    private static int settle, lowTicks, firstLow, ticksSampled;
    private static float lowest, lowestFace;
    private static int lowAt;
    private static String lowCell = "";

    private ClimbScene() {
    }

    static void start(Minecraft mc) {
        smoothWas = Config.get().smoothLight;
        Config.get().smoothLight = true;
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern",
            "fill -6 " + G + " -6 12 " + (G + 6) + " 6 minecraft:stone hollow");
        for (int y = 1; y <= 4; y++) Director.cmd(mc, "setblock " + LADDER_X + " " + (G + y) + " " + (WALL + 1) + " minecraft:ladder[facing=south]");
        for (int y = 1; y <= 2; y++) Director.cmd(mc, "setblock " + VINE_X + " " + (G + y) + " " + (WALL + 1) + " minecraft:vine[north=true]");
        // second room: a 3x3 stone pillar with a 1x1 shaft in it (ladder on the north wall, stone on the other three sides, open at
        // the top) and a ladder up its outside
        Director.cmd(mc, "fill 20 " + G + " -6 32 " + (G + 12) + " 6 minecraft:stone hollow",
            "fill " + (BX - 1) + " " + (G + 1) + " -1 " + (BX + 1) + " " + (G + 6) + " 1 minecraft:stone",
            "fill " + BX + " " + (G + 1) + " 0 " + BX + " " + (G + 6) + " 0 minecraft:air");
        for (int y = 1; y <= 6; y++) {
            Director.cmd(mc, "setblock " + BX + " " + (G + y) + " 0 minecraft:ladder[facing=south]",
                "setblock " + BX + " " + (G + y) + " -2 minecraft:ladder[facing=north]");
        }
    }

    static void tick(Minecraft mc, int t) {
        if (t >= PHASE * 2) {
            hardTick(mc, t - PHASE * 2);
            return;
        }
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

    private static void hardTick(Minecraft mc, int t) {
        boolean blocks = t >= HARD;
        int h = t % HARD;
        String side = blocks ? "blocks_" : "smooth_";
        String name = Director.name(mc);
        hard = true;
        if (t == 0) Config.get().smoothLight = true;
        if (t == HARD) Config.get().smoothLight = false;
        if (h == 0) Director.cmd(mc, "tp " + name + " 28.5 " + (G + 1) + " 3.5 0 0");
        if (h == 40) {
            hardReference = mean(mc);
            Director.check(side + "open_floor", hardReference > 4, String.format(Locale.ROOT, "mean light of the cells round the wearer on open floor %.2f", hardReference));
        }
        if (h == 50) enter(mc, name, BX + 0.5, G + 1, 0.5, 180);
        if (h == 252) {
            report(mc, side + "shaft");
            enter(mc, name, BX + 0.5, G + 1, -1.5, 0);
        }
        if (h == 128) Director.still(mc, side + "shaft_top");
        if (h == 190) Director.still(mc, side + "shaft_down");
        if (h == 300) Director.still(mc, side + "outside");
        Director.hold(mc.options.keyUp, (h >= 60 && h < 130) || (h >= 190 && h < 250) || (h >= 262 && h < 322));
        if (h > 50 && h < 322) sample(mc);
        if (h == 325) report(mc, side + "outside");
    }

    private static void enter(Minecraft mc, String name, double x, int y, double z, int yaw) {
        Director.cmd(mc, "tp " + name + " " + x + " " + y + " " + z + " " + yaw + " 0");
        settle = 14;
        lowTicks = 0;
        ticksSampled = 0;
        lowest = Float.MAX_VALUE;
        lowestFace = Float.MAX_VALUE;
    }

    private static void sample(Minecraft mc) {
        if (settle > 0) {
            settle--;
            return;
        }
        float m = mean(mc);
        if (m < lowest) {
            lowest = m;
            lowAt = mc.player.blockPosition().getY() - G;
            BlockPos c = Director.serverCell(mc);
            lowCell = c == null ? "none" : c.getX() + "," + (c.getY() - G) + "," + c.getZ();
        }
        ticksSampled++;
        if (m < hardReference * 0.7) {
            if (lowTicks++ == 0) firstLow = ticksSampled;
        }
        if (DynamicLight.enabled()) {
            BlockPos p = mc.player.blockPosition();
            float faces = 0;
            int n = 0;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (!mc.level.getBlockState(p.relative(d)).canOcclude()) continue;
                faces += DynamicLight.atFace(p.getX() + 0.5 + d.getStepX() * 0.5, p.getY() + 0.5, p.getZ() + 0.5 + d.getStepZ() * 0.5, -d.getStepX(), 0, -d.getStepZ());
                n++;
            }
            if (n > 0) lowestFace = Math.min(lowestFace, faces / n);
        }
    }

    private static void report(Minecraft mc, String name) {
        boolean smooth = DynamicLight.enabled();
        BlockPos cell = Director.serverCell(mc);
        boolean ok = lowTicks == 0 && ticksSampled > 30 && (!smooth || lowestFace > 4);
        Director.check(name, ok, String.format(Locale.ROOT, "%d ticks sampled while climbing, light round the wearer under 0.7 of the open floor's (%.2f) on %d ticks (first %d), lowest %.2f at y %d (server cell %s), lowest wall-face light %s, server cell now %s",
            ticksSampled, hardReference, lowTicks, firstLow, lowest, lowAt, lowCell, smooth ? String.format(Locale.ROOT, "%.2f", lowestFace) : "n/a", cell == null ? "none" : cell.toShortString()));
    }

    /** Mean light the game finds in the cells that don't block light one cell round the wearer and two up and down. */
    private static float mean(Minecraft mc) {
        BlockPos p = mc.player.blockPosition();
        float sum = 0;
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -2; dy <= 2; dy++) {
            BlockPos q = p.offset(dx, dy, dz);
            if (mc.level.getBlockState(q).canOcclude()) continue;
            sum += (net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, q) & 0xFFFF) / 16F;
            n++;
        }
        return n == 0 ? 0 : sum / n;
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
        hard = false;
        Config.get().smoothLight = smoothWas;
        Config.save();
        Director.cmd(mc, "fill -6 " + (G + 1) + " -6 12 " + (G + 6) + " 6 minecraft:air",
            "fill -6 " + G + " -6 12 " + G + " 6 minecraft:grass_block",
            "fill 20 " + (G + 1) + " -6 32 " + (G + 12) + " 6 minecraft:air", "fill 20 " + G + " -6 32 " + G + " 6 minecraft:grass_block");
    }
}
