package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.Keys;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Scene "mine": at night in a sealed stone room lit only by the belt lantern, mine a stone block by hand in first
 * person. A mod that draws the mined block as a moving copy (Snappy Blocks) must get the lantern's light too.
 */
final class MineScene {
    private static final int G = Director.G;
    static final int LENGTH = 110;

    private MineScene() {
    }

    private static String var(String key, String def) {
        String v = System.getProperty("travelers_lantern.demo." + key, "");
        return v.isEmpty() ? def : v;
    }

    static void start(Minecraft mc) {
        String block = "minecraft:" + var("block", "dirt");
        if ("day".equals(var("place", "cave"))) {
            Director.cmd(mc, "time set 6000", "fill 2 " + (G + 1) + " 0 2 " + (G + 1) + " 0 " + block);
        } else {
            Director.cmd(mc, "fill -6 " + G + " -6 12 " + (G + 6) + " 6 minecraft:stone hollow",
                "fill 2 " + (G + 1) + " -3 3 " + (G + 3) + " 2 " + block,
                "fill -1 " + (G + 1) + " 2 1 " + (G + 3) + " 2 " + block);
            if ("torch".equals(var("light", "none"))) Director.cmd(mc, "setblock -5 " + (G + 1) + " -5 minecraft:torch");
        }
        // slow enough that every still is taken while the block is still being mined
        Director.cmd(mc, "tp @a 0.5 " + (G + 1) + " 0.5 -90 30", "effect give @a minecraft:mining_fatigue 100 0 true");
        mc.options.setCameraType("third".equals(var("view", "first")) ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        snappyStyle(var("snappy", "shake"));
        grab(mc, true);
    }

    private static final java.util.List<net.minecraft.client.particle.Particle> CRUMBS = new java.util.ArrayList<>();
    private static final double[][] SPOTS = {{2.04, 1.75, -0.2}, {2.04, 1.75, 0.5}, {2.04, 1.75, 1.2}};

    // crumbs held with their centre just inside the wall, half of each poking out
    // "corner": the same under a ceiling that meets the wall: below it, in the corner cell, deeper in, and in the wall
    private static final double[][] CORNER = {{1.5, 4.04, -0.4}, {2.04, 4.04, 0.3}, {1.5, 4.12, 1.0}, {2.06, 3.5, 0.5}};

    private static void crumbs(Minecraft mc, int t) {
        boolean corner = "corner".equals(var("crumbs", ""));
        double[][] spots = corner ? CORNER : SPOTS;
        if (corner) mc.player.setXRot(-35);
        if (t == 2 && corner) Director.cmd(mc, "fill 1 " + (G + 4) + " -3 3 " + (G + 4) + " 2 minecraft:stone");
        if (t == 10) {
            CRUMBS.clear();
            for (double[] s : spots) {
                var p = crumb(mc, s[0], G + s[1], s[2], net.minecraft.core.BlockPos.containing(1.5, G + 3.5, s[2]));
                p.scale(2.5f);
                p.setLifetime(200);
                CRUMBS.add(p);
                mc.particleEngine.add(p);
            }
        }
        for (int i = 0; i < CRUMBS.size(); i++) {
            CRUMBS.get(i).setParticleSpeed(0, 0, 0);
            CRUMBS.get(i).setPos(spots[i][0], G + spots[i][1], spots[i][2]);
        }
        if (t == 30) {
            StringBuilder levels = new StringBuilder();
            boolean lit = !CRUMBS.isEmpty();
            for (var p : CRUMBS) {
                int level = light(p) >> 4 & 15;
                lit &= level >= 6;
                levels.append(' ').append(level);
            }
            Director.check("crumbs_lit", lit, "block light of crumbs inside the wall by the lantern (at least 6):" + levels);
        }
        if (t == 30 || t == 36 || t == 42) Director.still(mc, t == 30 ? "crumbs" : "crumbs_" + t);
    }

    // the light the particle is drawn with; found by its shape, the name differs by version and loader
    private static int light(net.minecraft.client.particle.Particle p) {
        for (var m : net.minecraft.client.particle.Particle.class.getDeclaredMethods()) {
            if (m.getReturnType() != int.class || m.getParameterCount() != 1 || m.getParameterTypes()[0] != float.class) continue;
            try {
                m.setAccessible(true);
                return (int) m.invoke(p, 1f);
            } catch (ReflectiveOperationException e) {
                return -1;
            }
        }
        return -1;
    }

    // Snappy's own chip when it is there (centred in its box, the kind mining throws), else a vanilla crumb
    private static net.minecraft.client.particle.TerrainParticle crumb(Minecraft mc, double x, double y, double z, net.minecraft.core.BlockPos from) {
        var state = net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState();
        try {
            return (net.minecraft.client.particle.TerrainParticle) Class.forName("io.github.profetgit.snappyblocks.burst.Chip")
                .getConstructors()[0].newInstance(mc.level, x, y, z, 0.0, 0.0, 0.0, state, from);
        } catch (ReflectiveOperationException e) {
            return new net.minecraft.client.particle.TerrainParticle(mc.level, x, y, z, 0, 0, 0, state, from);
        }
    }

    static void tick(Minecraft mc, int t) {
        if (t == 3 && BeltClient.beltOf(mc.player).isEmpty() && !"off".equals(var("lantern", "on"))) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 6) mc.player.getInventory().setSelectedSlot(4);
        mc.player.setYRot(-90);
        mc.player.setYHeadRot(-90);
        mc.player.setXRot(30);
        if (!"false".equals(var("crumbs", "false"))) {
            crumbs(mc, t);
            return;
        }
        if (t == 30) Director.still(mc, "before_mining");
        Director.hold(mc.options.keyAttack, t >= 35 && t < 85);
        if (t >= 42 && t <= 78 && t % 4 == 2) Director.still(mc, "mining_" + t);
        if (t == 105) Director.still(mc, "released");
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyAttack, false);
        grab(mc, false);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        Director.cmd(mc, "effect clear @a", "fill -6 " + (G + 1) + " -6 12 " + (G + 6) + " 6 minecraft:air",
            "fill -6 " + G + " -6 12 " + G + " 6 minecraft:grass_block");
    }

    // Snappy Blocks re-reads its config while the game runs; the player's picture shows a tilting copy (shake)
    private static void snappyStyle(String style) {
        try {
            java.nio.file.Path f = java.nio.file.Path.of("config", "snappy_blocks.json");
            if (!java.nio.file.Files.exists(f)) return;
            String s = java.nio.file.Files.readString(f).replaceAll("\"pulseStyle\": \"[a-z]+\"", "\"pulseStyle\": \"" + style + "\"");
            if (!var("cubes", "").isEmpty()) s = s.replaceAll("\"cubes\": [a-z]+", "\"cubes\": " + var("cubes", ""));
            System.out.println("[bldemo] mine: snappy cubes " + s.contains("\"cubes\": true"));
            if (!var("chips", "on").equals("on")) s = s.replaceAll("\"chips\": true", "\"chips\": false");
            // exaggerated shake: whether the cracks ride on the block can't be missed
            if (var("big", "off").equals("on")) s = s.replaceAll("\"twist.yaw\": [0-9.]+", "\"twist.yaw\": 35.0").replaceAll("\"twist.pitch\": [0-9.]+", "\"twist.pitch\": 25.0")
                .replaceAll("\"twist.reach\": [0-9.]+", "\"twist.reach\": 0.15").replaceAll("\"twist.ticks\": [0-9.]+", "\"twist.ticks\": 8.0");
            java.nio.file.Files.writeString(f, s);
        } catch (java.io.IOException e) {
            System.out.println("[bldemo] mine: snappy config " + e);
        }
    }

    // vanilla only keeps mining while the mouse is grabbed; the headless test window never grabs it
    private static void grab(Minecraft mc, boolean on) {
        if (on) mc.mouseHandler.grabMouse();
        else mc.mouseHandler.releaseMouse();
        if (mc.mouseHandler.isMouseGrabbed() == on) return;
        try {
            var f = mc.mouseHandler.getClass().getDeclaredField("mouseGrabbed");
            f.setAccessible(true);
            f.setBoolean(mc.mouseHandler, on);
        } catch (ReflectiveOperationException e) {
            System.out.println("[bldemo] mine: no mouseGrabbed field " + e);
        }
    }
}
