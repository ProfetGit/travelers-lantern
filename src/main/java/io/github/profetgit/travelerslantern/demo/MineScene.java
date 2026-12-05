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
    static final int LENGTH = 90;

    private MineScene() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "fill -6 " + G + " -6 12 " + (G + 6) + " 6 minecraft:stone hollow",
            "fill 2 " + (G + 1) + " -1 2 " + (G + 3) + " 1 minecraft:stone");
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        snappyStyle(System.getProperty("travelers_lantern.demo.snappy", "shake"));
        grab(mc, true);
    }

    static void tick(Minecraft mc, int t) {
        if (t == 3 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 6) mc.player.getInventory().setSelectedSlot(4);
        mc.player.setYRot(-90);
        mc.player.setYHeadRot(-90);
        mc.player.setXRot(18);
        if (t == 30) Director.still(mc, "before_mining");
        Director.hold(mc.options.keyAttack, t >= 35 && t < 85);
        if (t == 60) Director.still(mc, "mining_a");
        if (t == 66) Director.still(mc, "mining_b");
        if (t == 72) Director.still(mc, "mining_c");
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyAttack, false);
        grab(mc, false);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        Director.cmd(mc, "fill -6 " + (G + 1) + " -6 12 " + (G + 6) + " 6 minecraft:air",
            "fill -6 " + G + " -6 12 " + G + " 6 minecraft:grass_block");
    }

    // Snappy Blocks re-reads its config while the game runs; the player's picture shows a tilting copy (shake)
    private static void snappyStyle(String style) {
        try {
            java.nio.file.Path f = java.nio.file.Path.of("config", "snappy_blocks.json");
            if (!java.nio.file.Files.exists(f)) return;
            String s = java.nio.file.Files.readString(f).replaceAll("\"pulseStyle\": \"[a-z]+\"", "\"pulseStyle\": \"" + style + "\"");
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
