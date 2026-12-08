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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

/**
 * Scene "nohook" (run with -Dtravelers_lantern.test.noBlockHook=true, var nohook=true): the block-light hooks answer nothing, as
 * if another mod built the chunk meshes itself. Walking on at night, the world's own block light round the wearer stays 0
 * at first; after the safety net's wait the client must say "blocks" to the server and get a light block, and the world's
 * light engine must light the cells round the wearer.
 */
final class NoHookScene {
    static final int LENGTH = 330;
    private static final boolean SWITCH = Boolean.getBoolean("travelers_lantern.test.noBlockHook");

    private NoHookScene() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        Director.hold(mc.options.keyUp, t >= 30 && t < 250);
        if (t == 70) {
            float dark = engine(mc);
            Director.check("dark_before", !SWITCH || !DynamicLight.hookFailed() && dark < 3, String.format(Locale.ROOT,
                "switch %s: world block light round the wearer %.1f, safety net tripped %b", SWITCH, dark, DynamicLight.hookFailed()));
        }
        if (t == 300) {
            float lit = engine(mc);
            BlockPos cell = Director.serverCell(mc);
            boolean shown = cell != null && mc.level.getBlockState(cell).is(Blocks.LIGHT);
            UUID id = mc.player.getUUID();
            boolean smooth;
            try {
                smooth = mc.getSingleplayerServer().submit(() -> Lights.smooth(id)).get(2, TimeUnit.SECONDS);
            } catch (Exception e) {
                smooth = true;
            }
            Director.check("fell_back", !SWITCH || DynamicLight.hookFailed() && !smooth && shown && lit >= 8, String.format(Locale.ROOT,
                "switch %s: safety net tripped %b, server told smooth %b, light block %s, world block light round the wearer %.1f",
                SWITCH, DynamicLight.hookFailed(), smooth, cell == null ? "none" : cell.toShortString() + (shown ? " shown" : " NOT shown"), lit));
        }
    }

    /** The world's block light (not the game's lookup the hooks change) in the cells two blocks round the wearer, mean. */
    private static float engine(Minecraft mc) {
        BlockPos p = mc.player.blockPosition();
        float sum = 0;
        int[][] d = {{2, 0, 0}, {-2, 0, 0}, {0, 0, 2}, {0, 0, -2}};
        for (int[] o : d) sum += mc.level.getBrightness(LightLayer.BLOCK, p.offset(o[0], o[1], o[2]));
        return sum / d.length;
    }

    static void end(Minecraft mc) {
        Director.hold(mc.options.keyUp, false);
    }
}
