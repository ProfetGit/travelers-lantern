package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.client.Swing;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Scene "leftover": at night on a flat stone and dirt strip with a low wall. A: blocks are broken with the real attack key
 * in front of a fixed camera and every frame is checked for patches darker than both before and after. B: the player
 * leaves and the view of the broken blocks is compared with the same view with the lantern off. C: a top camera compares
 * the lit centre on the ground with the lantern while walking. Var blocking=true: vanilla's "Fully Blocking" chunk builder.
 */
final class LeftoverScene {
    private static final int G = Director.G;
    private static final boolean BLOCKING = Boolean.parseBoolean(System.getProperty("travelers_lantern.demo.blocking", "false"));

    private static final int BREAKS = 180, WINDOW = 80, CLICK = 32, FIRST_FRAME = 28, LAST_FRAME = 54, SLOW_LAST = 76;
    /** Block and face aimed at (dx from the block's corner, dy, dz); null: nothing is broken. */
    private static final String[] WINDOWS = {"idle", "floor_a", "floor_b", "wall_a", "wall_b", "wall_top", "floor_dirt", "slow_wall", "control"};
    private static final int[][] BLOCKS = {null, {15, 0, -1}, {15, 0, 0}, {16, 1, -1}, {16, 1, 0}, {16, 2, -1}, {15, 0, 1}, {16, 1, 1}, null};
    private static final int WALK = BREAKS + WINDOWS.length * WINDOW, TP = WALK + 400, AWAY = TP + 110, LAG = AWAY + 160, END = LAG + 290;
    static final int LENGTH = END;

    /** A patch this much (of 255) darker than both its before and its settled value is a dip; this many patches fail a frame. */
    private static final double DIP = 12;
    private static final int DIP_CELLS = 2, CELL = 16;
    /** Two views match: no patch median off by more than SAME_CELL, and at most SAME_PIXELS of the pixels off by more than 8. */
    private static final double SAME_CELL = 4, SAME_PIXELS = 0.001;
    /** Blocks the lit centre may trail the lantern while walking, on average and at worst, over what it does standing. */
    private static final double LAG_MEAN = 0.5, LAG_MAX = 1.0;
    private static final double TOP = 24;

    private static double[] cam;
    private static final double[] NEAR = {14.7, G + 1 + 4, 0, -90, 55};
    private static final double[] LONG = {-4, G + 1 + 10, 0, -90, 28};
    private static final double[] SKY = {14.7, G + 1 + 4, 0, 90, -70};
    private static final double[] ABOVE = {0, G + 1 + TOP, 0, -90, 90};

    private static String frames;
    private static int frameNo, offset;
    private static final Map<String, double[]> META = new HashMap<>();
    private static final List<String> CAPTURED = new ArrayList<>();
    private static float yaw, pitch;
    private static int fov;

    private LeftoverScene() {
    }

    static double[] camera() {
        return cam;
    }

    static void start(Minecraft mc) {
        cam = NEAR;
        frames = null;
        META.clear();
        CAPTURED.clear();
        yaw = -90;
        pitch = 0;
        String p = Director.name(mc);
        Director.cmd(mc, "gamerule doDaylightCycle false", "gamerule doTileDrops false", "gamerule block_drops false",
            "time set 18000", "kill @e[type=!player]",
            "fill -40 " + G + " -6 30 " + G + " -1 minecraft:stone",
            "fill -40 " + G + " 0 30 " + G + " 6 minecraft:dirt",
            "fill 16 " + (G + 1) + " -3 16 " + (G + 2) + " 2 minecraft:stone",
            "fill 16 " + (G + 1) + " 0 16 " + (G + 2) + " 1 minecraft:dirt",
            "item replace entity " + p + " hotbar.1 with minecraft:iron_pickaxe",
            "item replace entity " + p + " hotbar.8 with minecraft:air",
            "effect give " + p + " minecraft:haste 1000 100 true",
            "tp " + p + " 13.5 " + (G + 1) + " 0.5 -90 0");
        fov = mc.options.fov().get();
        mc.options.fov().set(70);
        mc.options.fovEffectScale().set(0.0);
        if (BLOCKING) mc.options.prioritizeChunkUpdates().set(net.minecraft.client.PrioritizeChunkUpdates.NEARBY);
        System.out.println("[bldemo] leftover: chunk builder " + mc.options.prioritizeChunkUpdates().get());
        hideHud(mc, true);
        MineScene.grab(mc, true);
    }

    // Director's way of hiding the HUD is the newer versions'; its action bar and hotbar would sit in the compared views
    static void hideHud(Minecraft mc, boolean hidden) {
        //? if <1.22 {
        /*mc.options.hideGui = hidden;
        *///?}
    }

    // block break particles are vanilla's, darker than the block, and not the light being measured
    private static void clearParticles(Minecraft mc) {
        //? if <1.22 {
        /*mc.particleEngine.setLevel(mc.level);
        *///?} else {
        mc.particleEngine.clearParticles();
        //?}
    }

    private static void toggle() {
        KeyMapping.click(Keys.TOGGLE.getDefaultKey());
    }

    private static void still(Minecraft mc, String name) {
        note(mc, name);
        Director.still(mc, name);
    }

    private static void note(Minecraft mc, String name) {
        Vec3 bob = Swing.bobOf(mc.player.getId()), src = DynamicLight.sourceOf(mc.player.getId());
        float partial = io.github.profetgit.travelerslantern.Compat.partialTick(mc);
        META.put(name, new double[] {offset, partial, mc.player.getPosition(partial).x, bob == null ? Double.NaN : bob.x, src == null ? Double.NaN : src.x});
    }

    static void onFrame(Minecraft mc) {
        if (frames == null) return;
        String name = String.format(Locale.ROOT, "%s_%03d_%04d", frames, offset, frameNo++);
        CAPTURED.add(name);
        still(mc, name);
    }

    private static void tp(Minecraft mc, double x, float toYaw) {
        yaw = toYaw;
        pitch = 0;
        Director.cmd(mc, "tp " + Director.name(mc) + " " + x + " " + (G + 1) + " 0.5 " + toYaw + " 0");
    }

    private static void aim(Minecraft mc, int i) {
        int[] b = BLOCKS[i];
        if (b == null) return;
        boolean floor = b[1] == 0;
        double x = b[0] + (floor ? 0.5 : 0), y = G + b[1] + (floor ? 1 : 0.5), z = b[2] + 0.5;
        double dx = x - mc.player.getX(), dy = y - mc.player.getEyeY(), dz = z - mc.player.getZ();
        yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
    }

    static void tick(Minecraft mc, int t) {
        offset = t;
        var attack = mc.options.keyAttack;
        if (t == 3 && BeltClient.beltOf(mc.player).isEmpty()) toggle();
        if (t == 8) mc.player.getInventory().setSelectedSlot(1);
        // the lantern next to the place, on and off: the control the leftover comparison has to fail on
        if (t == 90) {
            System.out.println("[bldemo] leftover: terrain shader light " + DynamicLight.shaderMode() + ", sections rebuilt so far " + DynamicLight.rebuilt);
            still(mc, "near_on");
        }
        if (t == 92) cam = LONG;
        if (t == 104) still(mc, "long_on");
        if (t == 106) toggle();
        if (t == 140) still(mc, "long_off");
        if (t == 142) cam = NEAR;
        if (t == 154) still(mc, "near_off");
        if (t == 156) toggle();
        if (t >= BREAKS && t < WALK) {
            breaking(mc, t);
            // after the game's own key handling this tick, so no frame shows them
            clearParticles(mc);
        }
        if (t >= WALK && t < TP) walking(mc, t - WALK);
        if (t >= TP && t < AWAY) teleport(mc, t - TP);
        if (t >= AWAY && t < LAG) away(mc, t - AWAY);
        if (t >= LAG && t < END) lag(mc, t - LAG);
        if (t < WALK) MineScene.grab(mc, true);
        if (t > 2) {
            mc.player.setYRot(yaw);
            mc.player.setYHeadRot(yaw);
            mc.player.setXRot(pitch);
        }
        if (t < WALK) mc.player.yBodyRot = -90;
        if (t == END - 1) Director.hold(attack, false);
    }

    private static void breaking(Minecraft mc, int t) {
        int i = (t - BREAKS) / WINDOW, at = (t - BREAKS) % WINDOW;
        offset = at;
        String name = WINDOWS[i];
        boolean slow = "slow_wall".equals(name), control = "control".equals(name);
        if (at == 0) {
            if (slow) {
                Director.cmd(mc, "effect clear " + Director.name(mc));
                mc.player.getInventory().setSelectedSlot(8);
            }
            if (control) {
                yaw = -90;
                pitch = 30;
            }
        }
        aim(mc, i);
        if (at == FIRST_FRAME) frames = "w" + i;
        if (BLOCKS[i] != null) {
            if (at == CLICK) KeyMapping.click(mc.options.keyAttack.getDefaultKey());
            Director.hold(mc.options.keyAttack, at >= CLICK && at < (slow ? CLICK + 30 : CLICK + 1));
        }
        if (control && (at == CLICK || at == CLICK + 8)) toggle();
        if (at == (slow ? SLOW_LAST : LAST_FRAME)) {
            frames = null;
            if (BLOCKS[i] != null) {
                BlockPos pos = new BlockPos(BLOCKS[i][0], G + BLOCKS[i][1], BLOCKS[i][2]);
                Director.check("broke_" + name, mc.level.getBlockState(pos).isAir(), pos.toShortString() + " is " + mc.level.getBlockState(pos));
            }
        }
    }

    private static void walking(Minecraft mc, int t) {
        if (t == 0) {
            Director.hold(mc.options.keyAttack, false);
            yaw = 90;
            pitch = 0;
        }
        if (t == 40) still(mc, "walk_start");
        boolean walk = t >= 40 && t < 290 && mc.player.getX() > -30;
        Director.hold(mc.options.keyUp, walk);
        if (t >= 40 && t < 300) {
            still(mc, String.format(Locale.ROOT, "walk_%03d", t - 40));
        }
        if (t == 320) still(mc, "walked_near");
        if (t == 322) cam = LONG;
        if (t == 336) still(mc, "walked_long");
        if (t == 338) toggle();
        if (t == 372) still(mc, "ref_long");
        if (t == 374) cam = NEAR;
        if (t == 386) still(mc, "ref_near");
        if (t == 388) toggle();
    }

    private static void teleport(Minecraft mc, int t) {
        if (t == 0) tp(mc, 13.5, -90);
        if (t == 60) still(mc, "tp_lit");
        if (t == 61) tp(mc, -30, -90);
        if (t > 61 && t <= 100) still(mc, String.format(Locale.ROOT, "tp_%03d", t - 61));
    }

    private static void away(Minecraft mc, int t) {
        if (t == 0) tp(mc, 13.5, -90);
        if (t == 60) still(mc, "away_lit");
        if (t == 62) cam = SKY;
        if (t == 72) tp(mc, -30, -90);
        if (t == 120) {
            cam = NEAR;
            frames = "back";
        }
        if (t == 130) frames = null;
        if (t == 150) still(mc, "back_settled");
    }

    private static void lag(Minecraft mc, int t) {
        if (t == 0) {
            tp(mc, -30, -90);
            cam = ABOVE;
        }
        if (t == 40) still(mc, "top_off");
        if (t == 41) tp(mc, -6, -90);
        if (t == 90) still(mc, "top_stand");
        if (t == 92) frames = "east";
        Director.hold(mc.options.keyUp, t >= 92 && t < 180 && mc.player.getX() < 6 || t >= 190 && t < 280 && mc.player.getX() > -6);
        Director.hold(mc.options.keySprint, t >= 190 && t < 280);
        if (t == 160) frames = null;
        if (t == 188) {
            yaw = 90;
            frames = "west";
        }
        if (t == 250) frames = null;
        if (t >= 188 && t < 280) yaw = 90;
    }

    static void end(Minecraft mc) {
        frames = null;
        Director.hold(mc.options.keyUp, false);
        Director.hold(mc.options.keySprint, false);
        Director.hold(mc.options.keyAttack, false);
        MineScene.grab(mc, false);
        hideHud(mc, false);
        mc.options.fov().set(fov);
        mc.options.fovEffectScale().set(1.0);
        Director.cmd(mc, "effect clear @a", "fill -40 " + (G + 1) + " -6 30 " + (G + 3) + " 6 minecraft:air",
            "fill -40 " + G + " -6 30 " + G + " 6 minecraft:grass_block");
        cam = null;
        long until = System.currentTimeMillis() + 60_000;
        while (Director.pending.get() > 0 && System.currentTimeMillis() < until) Thread.onSpinWait();
        try {
            dips();
            leftover();
            lagCheck();
        } catch (IOException | RuntimeException e) {
            e.printStackTrace();
            Director.check("analysis", false, e.toString());
        }
    }

    private record Picture(int w, int h, float[] lum, float[] cells) {
    }

    private static Picture read(String name) throws IOException {
        Path file = Director.OUT.resolve("leftover").resolve(name + ".png");
        BufferedImage img = ImageIO.read(file.toFile());
        if (img == null) throw new IOException("no " + file);
        int w = img.getWidth(), h = img.getHeight();
        int[] rgb = img.getRGB(0, 0, w, h, null, 0, w);
        float[] lum = new float[w * h];
        for (int i = 0; i < lum.length; i++) lum[i] = 0.2126F * (rgb[i] >> 16 & 255) + 0.7152F * (rgb[i] >> 8 & 255) + 0.0722F * (rgb[i] & 255);
        int cw = w / CELL, ch = h / CELL;
        float[] cells = new float[cw * ch], cell = new float[CELL * CELL];
        for (int cy = 0; cy < ch; cy++) for (int cx = 0; cx < cw; cx++) {
            for (int y = 0; y < CELL; y++) System.arraycopy(lum, (cy * CELL + y) * w + cx * CELL, cell, y * CELL, CELL);
            Arrays.sort(cell);
            cells[cy * cw + cx] = cell[cell.length / 2];
        }
        return new Picture(w, h, lum, cells);
    }

    private static void dips() throws IOException {
        for (int i = 0; i < WINDOWS.length; i++) {
            String prefix = "w" + i + "_";
            List<String> names = CAPTURED.stream().filter(n -> n.startsWith(prefix)).toList();
            String beforeName = null;
            for (String n : names) if (META.get(n)[0] < CLICK) beforeName = n;
            if (beforeName == null) {
                Director.check("dip_" + WINDOWS[i], false, "no frames");
                continue;
            }
            Picture before = read(beforeName), settled = read(names.get(names.size() - 1));
            double worst = 0;
            int worstCells = 0, bad = 0;
            String worstName = beforeName;
            for (String n : names) {
                Picture f = read(n);
                int count = 0;
                double deepest = 0;
                for (int c = 0; c < f.cells().length; c++) {
                    double d = Math.min(before.cells()[c], settled.cells()[c]) - f.cells()[c];
                    deepest = Math.max(deepest, d);
                    if (d > DIP) count++;
                }
                if (count >= DIP_CELLS) bad++;
                if (deepest > worst) {
                    worst = deepest;
                    worstName = n;
                }
                worstCells = Math.max(worstCells, count);
            }
            double brightness = 0;
            for (float c : before.cells()) brightness += c;
            String detail = String.format(Locale.ROOT, "%d frames, darkest dip %.1f (in %s), most patches over %.0f in one frame %d, failing frames %d; before %s settled %s; mean patch %.1f",
                names.size(), worst, worstName, DIP, worstCells, bad, beforeName, names.get(names.size() - 1), brightness / before.cells().length);
            if ("control".equals(WINDOWS[i])) Director.check("dip_control", bad > 0, "lantern off for 8 ticks, must be seen: " + detail);
            else Director.check("dip_" + WINDOWS[i], bad == 0, detail);
        }
    }

    /** {worst patch median difference, share of pixels more than 8 apart, mean absolute difference} */
    private static double[] compare(Picture a, Picture b) {
        double cell = 0, sum = 0;
        int over = 0;
        for (int c = 0; c < a.cells().length; c++) cell = Math.max(cell, Math.abs(a.cells()[c] - b.cells()[c]));
        for (int i = 0; i < a.lum().length; i++) {
            float d = Math.abs(a.lum()[i] - b.lum()[i]);
            sum += d;
            if (d > 8) over++;
        }
        return new double[] {cell, (double) over / a.lum().length, sum / a.lum().length};
    }

    private static boolean same(double[] d) {
        return d[0] <= SAME_CELL && d[1] <= SAME_PIXELS;
    }

    private static String text(double[] d) {
        return String.format(Locale.ROOT, "worst patch %.1f, %.3f%% pixels over 8, mean %.2f", d[0], d[1] * 100, d[2]);
    }

    private static void pair(String check, String a, String b, boolean expectSame) throws IOException {
        double[] d = compare(read(a), read(b));
        Director.check(check, same(d) == expectSame, a + " against " + b + (expectSame ? "" : " (must differ)") + ": " + text(d));
    }

    /** The first picture from which every later one matches: how long the place takes to go dark. */
    private static void darkAfter(String check, List<String> names, String reference) throws IOException {
        Picture ref = read(reference);
        int dark = -1;
        double[] last = null;
        for (int i = 0; i < names.size(); i++) {
            last = compare(read(names.get(i)), ref);
            if (!same(last)) dark = -1;
            else if (dark < 0) dark = i;
        }
        String at = dark < 0 ? "never dark; last " + text(last) : String.format(Locale.ROOT,
            "dark from picture %d (%s): player x %.2f, light source x %.2f", dark, names.get(dark), META.get(names.get(dark))[2], META.get(names.get(dark))[4]);
        Director.check(check, dark >= 0, names.size() + " pictures, " + at);
    }

    private static List<String> series(String prefix) {
        return META.keySet().stream().filter(n -> n.matches(prefix + "_\\d{3}")).sorted().toList();
    }

    private static void leftover() throws IOException {
        pair("control_near", "near_on", "near_off", false);
        pair("control_long", "long_on", "long_off", false);
        pair("walked_near", "walked_near", "ref_near", true);
        pair("walked_long", "walked_long", "ref_long", true);
        List<String> walk = series("walk");
        darkAfter("walk_dark", walk, "ref_near");
        // where the lantern is when the view first matches, against its reach (8.6 blocks at night) from the nearest ground seen
        System.out.println("[bldemo] leftover walk: picture playerX sourceX worstPatch mean");
        Picture ref = read("ref_near");
        for (int i = 0; i < walk.size(); i += 4) {
            double[] d = compare(read(walk.get(i)), ref), m = META.get(walk.get(i));
            System.out.println(String.format(Locale.ROOT, "[bldemo] leftover walk %s %.2f %.2f %.1f %.2f", walk.get(i), m[2], m[4], d[0], d[2]));
        }
        darkAfter("teleport_dark", series("tp"), "ref_near");
        List<String> back = CAPTURED.stream().filter(n -> n.startsWith("back_")).toList();
        pair("back_first_frame", back.get(0), "ref_near", true);
        darkAfter("back_dark", back, "ref_near");
        pair("back_settled", "back_settled", "ref_near", true);
    }

    /** The x (blocks) of the middle of the lit ground in a top view: halfway between where the light falls to half. */
    private static double centre(Picture f, Picture off) {
        double half = TOP * Math.tan(Math.toRadians(35)), perPixel = 2 * half / f.h();
        double[] profile = new double[f.h()];
        for (int y = 0; y < f.h(); y++) {
            int n = 0;
            double sum = 0;
            for (int x = 0; x < f.w(); x++) {
                double z = Math.abs((x + 0.5 - f.w() / 2.0) * perPixel);
                if (z < 2 || z > 5) continue;
                sum += f.lum()[y * f.w() + x] - off.lum()[y * f.w() + x];
                n++;
            }
            profile[y] = sum / n;
        }
        // a block of rows, so the textures' grain doesn't move the edges
        double[] smooth = new double[f.h()];
        int r = (int) Math.round(0.5 / perPixel);
        double max = 0;
        for (int y = 0; y < f.h(); y++) {
            int n = 0;
            for (int k = Math.max(0, y - r); k <= Math.min(f.h() - 1, y + r); k++, n++) smooth[y] += profile[k];
            smooth[y] /= n;
            max = Math.max(max, smooth[y]);
        }
        int first = 0, last = f.h() - 1;
        while (first < last && smooth[first] < max / 2) first++;
        while (last > first && smooth[last] < max / 2) last--;
        if (max < 5 || first == 0 || last == f.h() - 1) return Double.NaN;
        // the top of the picture is east
        return (f.h() / 2.0 - (first + last + 1) / 2.0) * perPixel;
    }

    private static void lagCheck() throws IOException {
        Picture off = read("top_off");
        double[] stand = META.get("top_stand");
        double standing = centre(read("top_stand"), off) - stand[3];
        System.out.println(String.format(Locale.ROOT, "[bldemo] leftover lag: standing, lit centre - lantern %.3f blocks", standing));
        for (String way : new String[] {"east", "west"}) {
            double dir = "east".equals(way) ? 1 : -1;
            List<String> names = CAPTURED.stream().filter(n -> n.startsWith(way + "_")).toList();
            double sum = 0, worst = -99, least = 99, srcSum = 0, srcWorst = -99, speed = 0;
            int count = 0;
            double[] prev = null;
            String worstName = "";
            for (String n : names) {
                double[] m = META.get(n);
                boolean moving = prev != null && dir * (m[2] - prev[2]) > 0;
                if (moving && m[0] + m[1] > prev[0] + prev[1]) speed = Math.max(speed, Math.min(0.4, dir * (m[2] - prev[2]) / (m[0] + m[1] - prev[0] - prev[1])));
                prev = m;
                if (!moving || Math.abs(m[2]) > 4 || Double.isNaN(m[3])) continue;
                double c = centre(read(n), off);
                if (Double.isNaN(c)) continue;
                double lag = -dir * (c - m[3] - standing), source = -dir * (m[4] - m[3]);
                sum += lag;
                srcSum += source;
                if (lag > worst) {
                    worst = lag;
                    worstName = n;
                }
                least = Math.min(least, lag);
                srcWorst = Math.max(srcWorst, source);
                count++;
                System.out.println(String.format(Locale.ROOT, "[bldemo] leftover lag %s player %.3f lantern %.3f source %.3f centre %.3f lag %.3f", n, m[2], m[3], m[4], c, lag));
            }
            double mean = count == 0 ? 99 : sum / count;
            Director.check("lag_" + way, count > 10 && mean <= LAG_MEAN && worst <= LAG_MAX, String.format(Locale.ROOT,
                "%d frames: lit centre behind the lantern by %.2f blocks on average, %.2f at worst (%s), %.2f at least; light source behind %.2f average, %.2f worst; speed %.3f blocks a tick",
                count, mean, worst, worstName, least, count == 0 ? 0 : srcSum / count, srcWorst, speed));
        }
    }
}
