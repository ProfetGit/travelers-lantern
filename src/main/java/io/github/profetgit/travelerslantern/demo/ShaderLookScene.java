package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Scene "shaderlook": a night set (wall, step, water, leaves, grass) seen from fixed cameras, to compare the terrain
 * shader's light with the chunk meshes' (var noshader=true), then a walk past it. Checks real pixels with the lantern
 * on and off, and that the mode in use is the one expected.
 */
final class ShaderLookScene {
    static final int LENGTH = 400;
    private static final String[] VIEWS = {"front", "far", "water", "leaves", "top"};
    /** Camera position and the point it looks at, y from the ground block. */
    private static final double[][] CAMS = {
        {-5, 5.5, 1.5, 3, 0.5, 0}, {9.5, 4.5, -6, 4, 1.5, -2}, {-4, 4, -7.5, 1, 0.5, -3}, {2, 3.5, 7.5, -1.5, 1, 2.5}, {0.5, 12, 0.6, 0.5, 0, 0.5},
    };
    private static final int FIRST = 70, EACH = 30, OFF = FIRST + VIEWS.length * EACH, WALK = OFF + 60;
    private static final boolean OLD = Boolean.getBoolean("travelers_lantern.test.noShaderLight")
        || Boolean.getBoolean("travelers_lantern.test.noBlockHook");
    //? if >=26.4 || (>=26.3 && fabric) || <1.21.2 {
    private static final boolean SUPPORTED = true;
    //?} else {
    /*private static final boolean SUPPORTED = false;
    *///?}
    //? if >=26.4 || <1.21.2 {
    /*private static final boolean ANY_RENDERER = true;
    *///?} else {
    private static final boolean ANY_RENDERER = false;
    //?}
    private static int view;
    private static long walkSections, walkDraws;

    private ShaderLookScene() {
    }

    static void start(Minecraft mc) {
        view = 0;
        int g = Director.G;
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern",
            "fill -8 " + g + " -8 9 " + g + " 8 minecraft:grass_block",
            "fill -8 " + g + " -1 9 " + g + " 1 minecraft:smooth_stone",
            "fill 4 " + (g + 1) + " -4 4 " + (g + 3) + " -1 minecraft:stone_bricks",
            "fill 3 " + (g + 1) + " 2 6 " + (g + 1) + " 5 minecraft:stone",
            "fill -1 " + g + " -5 2 " + g + " -3 minecraft:water",
            "fill -3 " + (g + 1) + " 3 -2 " + (g + 2) + " 4 minecraft:oak_leaves[persistent=true]",
            "fill -1 " + (g + 1) + " 2 1 " + (g + 1) + " 3 minecraft:short_grass",
            "setblock 2 " + (g + 1) + " -2 minecraft:short_grass", "setblock -3 " + (g + 1) + " -3 minecraft:poppy");
    }

    static double[] camera() {
        double[] c = CAMS[view];
        double dx = c[3] - c[0], dy = c[4] - c[1], dz = c[5] - c[2];
        return new double[] {c[0], Director.G + c[1], c[2], Math.toDegrees(Math.atan2(-dx, dz)), Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    static void tick(Minecraft mc, int t) {
        if (t == 20 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        for (int i = 0; i < VIEWS.length; i++) {
            if (t == FIRST + i * EACH - 29) view = i;
            if (t == FIRST + i * EACH) Director.still(mc, VIEWS[i]);
        }
        if (t == OFF - EACH + 2) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == OFF + 20) Director.still(mc, "top_off");
        if (t == OFF + 24) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == OFF + 30) {
            view = 0;
            Director.cmd(mc, "tp " + Director.name(mc) + " -5.5 " + (Director.G + 1) + " 0.5 -90 0");
        }
        if (t == WALK) {
            walkSections = DynamicLight.rebuilt;
            walkDraws = DynamicLight.shaderDraws;
        }
        Director.hold(mc.options.keyUp, t >= WALK && t < WALK + 40);
        if (t == WALK + 40) {
            long sections = DynamicLight.rebuilt - walkSections, draws = DynamicLight.shaderDraws - walkDraws;
            boolean expected = SUPPORTED && !OLD && !Director.shadersOn() && DynamicLight.enabled()
                && (ANY_RENDERER || Director.present("net.caffeinemc.mods.sodium.client.render.chunk.DefaultChunkRenderer"));
            boolean on = DynamicLight.shaderMode();
            Director.check("mode", on == expected && (on ? draws > 0 && sections == 0 : sections > 0), String.format(Locale.ROOT,
                "terrain shader light %b (expected %b), while walking: %d terrain draws with a lantern, %d sections rebuilt", on, expected, draws, sections));
        }
    }

    /** Called once the stills are written: the middle of the top view, lantern on against off. */
    static void end(Minecraft mc) {
        Path dir = Director.OUT.resolve("shaderlook");
        long until = System.currentTimeMillis() + 5000;
        while (Director.pending.get() > 0 && System.currentTimeMillis() < until) Thread.onSpinWait();
        try {
            double on = middle(dir.resolve("top.png")), off = middle(dir.resolve("top_off.png"));
            Director.check("pixels", on > off + 10 && on > off * 1.5, String.format(Locale.ROOT,
                "mean brightness of the ground round the player %.1f with the lantern, %.1f without (of 255)", on, off));
        } catch (IOException e) {
            Director.check("pixels", false, e.toString());
        }
    }

    private static double middle(Path file) throws IOException {
        if (!Files.exists(file)) throw new IOException("no " + file);
        BufferedImage img = ImageIO.read(file.toFile());
        int w = img.getWidth(), h = img.getHeight(), n = 0;
        double sum = 0;
        for (int x = w / 3; x < w * 2 / 3; x += 2) for (int y = h / 4; y < h * 3 / 4; y += 2) {
            int c = img.getRGB(x, y);
            sum += 0.2126 * (c >> 16 & 255) + 0.7152 * (c >> 8 & 255) + 0.0722 * (c & 255);
            n++;
        }
        return sum / n;
    }
}
