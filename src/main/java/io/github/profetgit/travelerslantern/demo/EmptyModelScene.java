package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.client.LanternModels;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Scene "emptymodel" (addon emptylantern: a resource pack whose lantern block models have no quads, GitHub #69): the worn
 * lantern must still be drawn, from the item model. Where the game draws it from the block model alone ({@link LanternModels#FALLBACK}
 * is false) the scene only passes.
 */
final class EmptyModelScene {
    static final int LENGTH = 110;

    private EmptyModelScene() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern");
    }

    static void tick(Minecraft mc, int t) {
        if (!LanternModels.FALLBACK) {
            if (t == 0) Director.check("emptymodel", true, "this version draws the lantern from the block model alone: skipped");
            return;
        }
        if (t == 20 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 80) {
            Director.still(mc, Boolean.getBoolean("travelers_lantern.test.noFallback") ? "before" : "after");
            Director.check("lantern_drawn", LanternModels.fallbacks > 0, LanternModels.fallbacks + " frames drew the worn lantern from its item model because the block model has no quads");
        }
    }

    static void end(Minecraft mc) {
    }
}
