package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.Keys;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Scene "create" (needs the create add-on): Create's cogs and shafts, drawn by Flywheel, which keeps each one's light.
 * Row A is placed while the wearer is far and then walked up to; row B is placed beside the wearer and then left behind.
 * The light each instance holds is compared with what the game's light lookup says at that block.
 */
final class CreateScene {
    static final int LENGTH = 220;
    private static final int NEAR = 70, ROW_B = 100, AWAY = 150, WAIT = 10;
    private static final int FAR_X = -28;

    private CreateScene() {
    }

    static void start(Minecraft mc) {
        int g = Director.G;
        Director.cmd(mc, "fill -32 " + g + " -8 12 " + g + " 8 minecraft:grass_block");
    }

    static double[] camera() {
        double x = -1.5, y = Director.G + 6, z = 8, dx = 3.2 - x, dy = Director.G + 1 - y, dz = -0.5 - z;
        return new double[] {x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)))};
    }

    private static void row(Minecraft mc, int z) {
        for (int x = 1; x <= 5; x++) {
            String block = x % 2 == 1 ? "create:cogwheel[axis=y]" : "create:shaft[axis=x]";
            Director.cmd(mc, "setblock " + x + " " + (Director.G + 1) + " " + z + " " + block);
        }
    }

    private static void stand(Minecraft mc, double x) {
        Director.cmd(mc, "tp " + Director.name(mc) + " " + x + " " + (Director.G + 1) + " 0.5 -90 0");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 15 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 22) stand(mc, FAR_X + 0.5);
        if (t == 35) row(mc, -2);
        if (t == NEAR - 5) {
            Director.still(mc, "a_far");
            read(mc, -2, "a_far", null);
        }
        if (t == NEAR) stand(mc, 3.5);
        if (t == NEAR + WAIT) read(mc, -2, "lit_near", true);
        if (t == NEAR + 25) Director.still(mc, "a_near");
        if (t == ROW_B) row(mc, 2);
        if (t == AWAY - 5) {
            Director.still(mc, "b_near");
            read(mc, 2, "b_near", null);
        }
        if (t == AWAY) stand(mc, FAR_X + 0.5);
        if (t == AWAY + WAIT) read(mc, 2, "dark_after", false);
        if (t == AWAY + 40) Director.still(mc, "left");
    }

    /** near: true = the row must hold the lantern's light, false = only the world's, null = just report. */
    private static void read(Minecraft mc, int z, String name, Boolean near) {
        int visuals = 0;
        boolean ok = true;
        StringBuilder seen = new StringBuilder();
        for (int x = 1; x <= 5; x++) {
            BlockPos pos = new BlockPos(x, Director.G + 1, z);
            float now = (net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, pos) & 0xFFFF) / 16F;
            float held = held(mc, pos);
            if (held >= 0) visuals++;
            seen.append(String.format(Locale.ROOT, " %.1f/%.1f", held, now));
            if (near != null) ok &= held >= 0 && Math.abs(held - now) <= 1.5F && (near ? now >= 4 : now <= 1);
        }
        String detail = "block light held by Flywheel / looked up now:" + seen;
        if (near == null) System.out.println("[bldemo] " + name + "  " + detail);
        else {
            Director.check(near ? "visuals_a" : "visuals_b", visuals == 5, visuals + " of 5 cogs and shafts drawn by Flywheel");
            Director.check(name, ok, detail);
        }
    }

    /** The block light a kinetic block's Flywheel instance holds, or -1 without a visual. */
    private static float held(Minecraft mc, BlockPos pos) {
        try {
            Class<?> impl = Class.forName("dev.engine_room.flywheel.impl.visualization.VisualizationManagerImpl");
            Object manager = impl.getMethod("get", net.minecraft.world.level.LevelAccessor.class).invoke(null, mc.level);
            if (manager == null) return -1;
            Object blockEntities = impl.getMethod("blockEntities").invoke(manager);
            Object storage = blockEntities.getClass().getMethod("getStorage").invoke(blockEntities);
            Object visual = storage.getClass().getMethod("visualAtPos", long.class).invoke(storage, pos.asLong());
            if (visual == null) return -1;
            for (Class<?> c = visual.getClass(); c != null; c = c.getSuperclass()) {
                for (var f : c.getDeclaredFields()) {
                    if (!f.getName().equals("rotatingModel")) continue;
                    f.setAccessible(true);
                    Object instance = f.get(visual);
                    return (instance.getClass().getField("light").getInt(instance) & 0xFFFF) / 16F;
                }
            }
            return -1;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
