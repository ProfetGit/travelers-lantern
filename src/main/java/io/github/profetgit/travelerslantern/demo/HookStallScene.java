package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.server.Lights;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * Scene "hookstall": the block-light hooks go quiet for a while, as when chunk building stalls (a minimised window), and
 * then work again. The safety net must switch to light blocks, and back to smooth light once a lookup arrives: no light
 * block left, the server told "client smooth", the lantern's sections rebuilt.
 */
final class HookStallScene {
    static final int LENGTH = 340;
    private static boolean skip;
    private static long rebuiltAtReturn;

    private HookStallScene() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 20) {
            skip = DynamicLight.shaderMode();
            if (skip) Director.check("stall", true, "the terrain shader draws the light, the safety net does not watch: skipped");
            else DynamicLight.silentHooks = true;
        }
        if (skip) return;
        Director.hold(mc.options.keyUp, t >= 30 && t < 110 || t >= 190 && t < 230);
        if (t == 170) {
            BlockPos cell = Director.serverCell(mc);
            boolean shown = cell != null && mc.level.getBlockState(cell).is(Blocks.LIGHT);
            boolean smooth = serverSmooth(mc);
            Director.still(mc, "stalled");
            Director.check("tripped", DynamicLight.hookFailed() && !DynamicLight.enabled() && !smooth && shown, String.format(Locale.ROOT,
                "safety net tripped %b, server told smooth %b, light block shown %b", DynamicLight.hookFailed(), smooth, shown));
        }
        if (t == 180) {
            rebuiltAtReturn = DynamicLight.rebuilt;
            DynamicLight.silentHooks = false;
        }
        if (t == 330) {
            boolean smooth = serverSmooth(mc);
            int blocks = Director.lightBlocks(mc);
            long rebuilt = DynamicLight.rebuilt - rebuiltAtReturn;
            Director.still(mc, "hooks_back");
            Director.check("recovered", !DynamicLight.hookFailed() && DynamicLight.enabled() && DynamicLight.active() && smooth && blocks == 0 && rebuilt > 0,
                String.format(Locale.ROOT, "safety net still tripped %b, smooth light drawing %b, server told smooth %b, %d light blocks on this client, %d sections rebuilt since the hooks came back",
                    DynamicLight.hookFailed(), DynamicLight.active(), smooth, blocks, rebuilt));
        }
    }

    private static boolean serverSmooth(Minecraft mc) {
        UUID id = mc.player.getUUID();
        try {
            return mc.getSingleplayerServer().submit(() -> Lights.smooth(id)).get(2, TimeUnit.SECONDS);
        } catch (Exception e) {
            return false;
        }
    }

    static void end(Minecraft mc) {
        DynamicLight.silentHooks = false;
        Director.hold(mc.options.keyUp, false);
    }
}
