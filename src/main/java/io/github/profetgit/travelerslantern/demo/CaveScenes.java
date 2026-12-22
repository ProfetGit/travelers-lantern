package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.server.Lights;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;

/**
 * Smooth light off in a sealed stone room: the server shows this client a light block, and the game's own light must
 * reach the walls and the floor: standing, after walking, and after the world's own light changes nearby.
 *
 * <p>Scene "body": the same room with smooth light on; the wearer (body, and the hand in first person) must be lit.
 * Addon "rival" with var rival=early or late adds another mod's hook on the entity light.
 */
final class CaveScenes {
    private static final int G = Director.G;
    private static boolean smoothWas;

    private CaveScenes() {
    }

    static void start(Minecraft mc) {
        smoothWas = Config.get().smoothLight;
        Config.get().smoothLight = false;
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern");
        Director.cmd(mc, "fill -6 " + G + " -6 12 " + (G + 6) + " 6 minecraft:stone hollow");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (mc.gui.screen() != null) mc.gui.setScreen(null);
        if (t == 20) mc.player.getInventory().setSelectedSlot(8);
        if (t == 60) {
            check(mc, "standing");
            Director.still(mc, "lit");
        }
        Director.hold(mc.options.keyUp, t >= 70 && t < 90);
        if (t == 130) check(mc, "walked");
        // a torch far from the lantern: the server sends its own light for the sections around it
        if (t == 140) Director.cmd(mc, "setblock -5 " + (G + 1) + " 5 minecraft:torch");
        if (t == 180) check(mc, "torch_placed");
        if (t == 190) Director.cmd(mc, "setblock -5 " + (G + 1) + " 5 minecraft:air");
        if (t == 240) {
            check(mc, "torch_removed");
            Director.still(mc, "after_torch");
        }
        if (t == 250) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 290) {
            Director.still(mc, "unlit");
            float most = 0;
            for (BlockPos p : spots(mc)) most = Math.max(most, mc.level.getBrightness(LightLayer.BLOCK, p));
            Director.check("dark_after", most == 0, "block light at the walls and floor with the lantern off: at most " + most);
        }
    }

    static void end(Minecraft mc) {
        Config.get().smoothLight = smoothWas;
        Config.save();
        clear(mc);
    }

    static void startBody(Minecraft mc) {
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern");
        Director.cmd(mc, "fill -6 " + G + " -6 12 " + (G + 6) + " 6 minecraft:stone hollow");
    }

    static void tickBody(Minecraft mc, int t) {
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (mc.gui.screen() != null) mc.gui.setScreen(null);
        if (t == 20) mc.player.getInventory().setSelectedSlot(8);
        if (t == 60) {
            float partial = io.github.profetgit.travelerslantern.Compat.partialTick(mc);
            float self = (mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, partial) & 0xFFFF) / 16F;
            int world = mc.level.getBrightness(LightLayer.BLOCK, mc.player.blockPosition());
            Director.check("body_lit", self >= 13 && world == 0, String.format(Locale.ROOT,
                "player lit %.2f (sixteenths of block light), the world's own block light there %d, rival hook '%s'",
                self, world, System.getProperty("travelers_lantern.test.rival", "")));
            Director.still(mc, "third");
        }
        if (t == 70) {
            Director.hud(mc, false);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (t == 100) Director.still(mc, "first");
    }

    static void endBody(Minecraft mc) {
        Director.hud(mc, true);
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        clear(mc);
    }

    private static void clear(Minecraft mc) {
        Director.cmd(mc, "fill -6 " + (G + 1) + " -6 12 " + (G + 6) + " 6 minecraft:air",
            "fill -6 " + G + " -6 12 " + G + " 6 minecraft:grass_block");
    }

    /** Air cells against the floor and three walls, a few blocks from the player: their light is what those faces show. */
    private static BlockPos[] spots(Minecraft mc) {
        BlockPos at = mc.player.blockPosition();
        return new BlockPos[] {new BlockPos(at.getX(), G + 1, -3), new BlockPos(at.getX(), G + 2, -5), new BlockPos(at.getX(), G + 2, 5),
            new BlockPos(at.getX() - 3, G + 1, 0), new BlockPos(at.getX() + 3, G + 1, 0)};
    }

    private static void check(Minecraft mc, String name) {
        StringBuilder seen = new StringBuilder();
        boolean ok = true;
        for (BlockPos p : spots(mc)) {
            int block = mc.level.getBrightness(LightLayer.BLOCK, p);
            int dist = p.distManhattan(mc.player.blockPosition());
            ok &= block >= 15 - dist - 3;
            seen.append(String.format(Locale.ROOT, " (%d %d %d) %d at %d blocks;", p.getX(), p.getY(), p.getZ(), block, dist));
        }
        BlockPos cell = Director.serverCell(mc);
        Director.check(name, ok, "player " + mc.player.blockPosition().toShortString() + ", server lights "
            + (cell == null ? "nothing" : cell.toShortString() + " (client has " + mc.level.getBlockState(cell) + ")") + ", " + Lights.status()
            + "; block light on this client:" + seen);
    }
}
