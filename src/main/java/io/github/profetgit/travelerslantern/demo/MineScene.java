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

    static void tick(Minecraft mc, int t) {
        if (t == 3 && BeltClient.beltOf(mc.player).isEmpty() && !"off".equals(var("lantern", "on"))) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 6) mc.player.getInventory().setSelectedSlot(4);
        mc.player.setYRot(-90);
        mc.player.setYHeadRot(-90);
        mc.player.setXRot(30);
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
