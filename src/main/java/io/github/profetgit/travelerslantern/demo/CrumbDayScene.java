package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Scene "crumbday": at noon the same blocks are broken with the real attack key, first without and then with the lantern.
 * The light every break crumb is drawn with is read each tick; the lantern must not leave more crumbs dark than the game does.
 */
final class CrumbDayScene {
    private static final int G = Director.G;
    private static final String[] NAMES = {"floor", "floor_next", "wall", "wall_low", "dirt", "slow_dirt"};
    private static final int[][] BLOCKS = {{15, 0, 0}, {15, 0, -1}, {16, 2, 0}, {16, 1, 0}, {15, 0, 1}, {16, 1, 1}};
    private static final int FIRST = 40, WINDOW = 70, CLICK = 12, HALF = FIRST + NAMES.length * WINDOW;
    static final int LENGTH = HALF * 2 + 10;
    /** Open air at noon is 15; the bottom of the holes made here stays above this. */
    private static final int DARK = 9;

    /** Var place=night: the same at night, for pictures (every crumb is dark there without the lantern). */
    private static final boolean NIGHT = "night".equals(System.getProperty("travelers_lantern.demo.place", ""));

    /** Var place=tree: at night a small oak is felled instead, for the mods that let it fall (Timber); pictures only. */
    private static final boolean TREE = "tree".equals(System.getProperty("travelers_lantern.demo.place", ""));

    private static final double[] CAM = TREE ? new double[] {9.5, G + 3.5, 6.5, -130, 0} : new double[] {13.9, G + 3.4, 0.5, -90, 48};
    private static final int[][] seen = new int[2][NAMES.length], dark = new int[2][NAMES.length], lowest = new int[2][NAMES.length];
    private static int printed, fov;
    private static float yaw, pitch;

    private CrumbDayScene() {
    }

    static double[] camera() {
        return CAM;
    }

    private static void build(Minecraft mc) {
        Director.cmd(mc, "fill 8 " + (G - 2) + " -6 22 " + G + " 6 minecraft:stone",
            "fill 8 " + G + " 1 22 " + G + " 6 minecraft:dirt",
            "fill 16 " + (G + 1) + " -3 16 " + (G + 2) + " 0 minecraft:stone",
            "fill 16 " + (G + 1) + " 1 16 " + (G + 2) + " 3 minecraft:dirt");
    }

    static void start(Minecraft mc) {
        for (int i = 0; i < 2; i++) {
            java.util.Arrays.fill(seen[i], 0);
            java.util.Arrays.fill(dark[i], 0);
            java.util.Arrays.fill(lowest[i], 99);
        }
        printed = 0;
        yaw = -90;
        pitch = 0;
        String p = Director.name(mc);
        Director.cmd(mc, "gamerule doDaylightCycle false", "gamerule doTileDrops false", "gamerule block_drops false",
            "time set " + (NIGHT || TREE ? 18000 : 6000), "weather clear", "kill @e[type=!player]",
            "item replace entity " + p + " hotbar.1 with minecraft:iron_pickaxe",
            "item replace entity " + p + " hotbar.8 with minecraft:air",
            "effect give " + p + " minecraft:haste 1000 100 true",
            "tp " + p + " 13.5 " + (G + 1) + " 0.5 -90 0");
        build(mc);
        fov = mc.options.fov().get();
        mc.options.fov().set(60);
        LeftoverScene.hideHud(mc, true);
        MineScene.grab(mc, true);
    }

    private static void tree(Minecraft mc, int t) {
        if (t == 3 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 5) {
            Director.cmd(mc, "fill 8 " + G + " -8 26 " + (G + 12) + " 8 minecraft:air", "fill 8 " + G + " -8 26 " + G + " 8 minecraft:grass_block",
                "fill 14 " + (G + 4) + " -1 16 " + (G + 5) + " 1 minecraft:oak_leaves", "setblock 15 " + (G + 6) + " 0 minecraft:oak_leaves",
                "fill 15 " + (G + 1) + " 0 15 " + (G + 5) + " 0 minecraft:oak_log",
                "item replace entity " + Director.name(mc) + " hotbar.1 with minecraft:iron_axe");
        }
        if (t == 30) mc.player.getInventory().setSelectedSlot(1);
        MineScene.grab(mc, true);
        aim(mc, new int[] {15, 1, 0});
        if (t == 60) KeyMapping.click(mc.options.keyAttack.getDefaultKey());
        Director.hold(mc.options.keyAttack, t >= 60 && t < 64);
        if (t >= 56 && t <= 150 && t % 2 == 0) Director.still(mc, String.format(Locale.ROOT, "tree_%03d", t - 60));
        mc.player.setYRot(yaw);
        mc.player.setYHeadRot(yaw);
        mc.player.setXRot(pitch);
    }

    static void tick(Minecraft mc, int t) {
        if (TREE) {
            if (t < 200) tree(mc, t);
            return;
        }
        int half = t / HALF, at = t % HALF;
        if (half > 1) return;
        if (at == 3 && BeltClient.beltOf(mc.player).isEmpty() == (half == 1)) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (at == 5) build(mc);
        MineScene.grab(mc, true);
        int i = (at - FIRST) / WINDOW, w = (at - FIRST) % WINDOW;
        if (at >= FIRST) {
            int[] b = BLOCKS[i];
            boolean slow = NAMES[i].startsWith("slow");
            if (w == 0 && i == 0) {
                System.out.println("[bldemo] crumbday: lantern " + !BeltClient.beltOf(mc.player).isEmpty() + ", light active " + DynamicLight.active() + ", terrain shader light " + DynamicLight.shaderMode());
                Director.check("lantern_" + (half == 0 ? "off" : "on"), BeltClient.beltOf(mc.player).isEmpty() == (half == 0), "for this half");
            }
            if (w == 0) {
                mc.player.getInventory().setSelectedSlot(slow ? 8 : 1);
                Director.cmd(mc, slow ? "effect clear " + Director.name(mc) : "effect give " + Director.name(mc) + " minecraft:haste 1000 100 true");
            }
            aim(mc, b);
            if (w == CLICK) KeyMapping.click(mc.options.keyAttack.getDefaultKey());
            Director.hold(mc.options.keyAttack, w >= CLICK && w < CLICK + (slow ? 30 : 1));
            if (w > CLICK) crumbs(mc, half, i, w);
            if (NIGHT ? half == 1 && w >= CLICK - 2 && w <= CLICK + 46 : w == CLICK + 2 || w == CLICK + 6 || w == CLICK + 12 || w == CLICK + 20 || w == CLICK + 34)
                Director.still(mc, String.format(Locale.ROOT, "%s_%s_%02d", half == 0 ? "off" : "on", NAMES[i], w - CLICK));
            if (w == WINDOW - 1) {
                BlockPos pos = new BlockPos(b[0], G + b[1], b[2]);
                Director.check("broke_" + NAMES[i] + (half == 0 ? "_off" : "_on"), mc.level.getBlockState(pos).isAir(), pos.toShortString());
            }
        }
        mc.player.setYRot(yaw);
        mc.player.setYHeadRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yBodyRot = -90;
    }

    private static void aim(Minecraft mc, int[] b) {
        boolean floor = b[1] == 0;
        double x = b[0] + (floor ? 0.5 : 0), y = G + b[1] + (floor ? 1 : 0.5), z = b[2] + 0.5;
        double dx = x - mc.player.getX(), dy = y - mc.player.getEyeY(), dz = z - mc.player.getZ();
        yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
    }

    private static void crumbs(Minecraft mc, int half, int i, int w) {
        for (Particle p : living(mc)) {
            if (!(p instanceof TerrainParticle)) continue;
            int packed = MineScene.light(p), block = packed >> 4 & 15, sky = packed >> 20 & 15, level = Math.max(block, sky);
            seen[half][i]++;
            lowest[half][i] = Math.min(lowest[half][i], level);
            if (level >= DARK) continue;
            dark[half][i]++;
            if (printed++ < 60) {
                AABB box = p.getBoundingBox();
                Vec3 c = box.getCenter();
                BlockPos at = BlockPos.containing(c.x, box.minY, c.z);
                System.out.println(String.format(Locale.ROOT, "[bldemo] crumbday dark: lantern %s %s +%d block %d sky %d at %.4f %.4f %.4f in %s", half == 1, NAMES[i], w - CLICK, block, sky, c.x, box.minY - G, c.z, mc.level.getBlockState(at)));
            }
        }
    }

    // the engine keeps them in a map of queues, or of groups that hold a queue; found by shape, the names differ by version
    private static List<Particle> living(Minecraft mc) {
        List<Particle> out = new ArrayList<>();
        try {
            for (Field f : mc.particleEngine.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !Map.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                for (Object v : ((Map<?, ?>) f.get(mc.particleEngine)).values()) collect(v, out);
            }
        } catch (ReflectiveOperationException e) {
            System.out.println("[bldemo] crumbday: " + e);
        }
        return out;
    }

    private static void collect(Object holder, List<Particle> out) throws ReflectiveOperationException {
        if (holder instanceof Collection<?> c) {
            for (Object o : c) if (o instanceof Particle p) out.add(p);
            return;
        }
        for (Class<?> k = holder.getClass(); k != null && k != Object.class; k = k.getSuperclass())
            for (Field f : k.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !Collection.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                if (f.get(holder) instanceof Collection<?> c) collect(c, out);
            }
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyAttack, false);
        MineScene.grab(mc, false);
        LeftoverScene.hideHud(mc, false);
        mc.options.fov().set(fov);
        for (int i = 0; i < NAMES.length; i++) {
            double off = share(0, i), on = share(1, i);
            if (!NIGHT && !TREE) Director.check("crumbs_" + NAMES[i], seen[0][i] > 0 && seen[1][i] > 0 && on <= off + 0.01, String.format(Locale.ROOT,
                "crumbs darker than %d: without the lantern %.1f%% of %d (lowest %d), with it %.1f%% of %d (lowest %d)",
                DARK, off * 100, seen[0][i], lowest[0][i], on * 100, seen[1][i], lowest[1][i]));
        }
        Director.cmd(mc, "effect clear @a", "fill 8 " + (G + 1) + " -8 26 " + (G + 12) + " 8 minecraft:air",
            "fill 8 " + G + " -6 22 " + G + " 6 minecraft:grass_block");
    }

    private static double share(int half, int i) {
        return seen[half][i] == 0 ? 0 : (double) dark[half][i] / seen[half][i];
    }
}
