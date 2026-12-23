package io.github.profetgit.travelerslantern.compat;

import it.unimi.dsi.fastutil.longs.LongSet;
import java.lang.reflect.Method;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.LevelAccessor;

/**
 * Flywheel (Create's renderer) looks a block's or entity's light up once and keeps it until the world's light changes in
 * its section. This tells it that a section's light changed. Asked by reflection, so Flywheel stays optional and
 * unlinked; without it nothing happens.
 */
public final class Flywheel {
    private static Method get, blockEntities, entities, lightUpdate;
    private static boolean looked;

    private Flywheel() {
    }

    public static boolean present() {
        if (!looked) {
            looked = true;
            try {
                ClassLoader loader = Flywheel.class.getClassLoader();
                Class<?> manager = Class.forName("dev.engine_room.flywheel.impl.visualization.VisualizationManagerImpl", false, loader);
                blockEntities = manager.getMethod("blockEntities");
                entities = manager.getMethod("entities");
                lightUpdate = Class.forName("dev.engine_room.flywheel.impl.visualization.VisualManagerImpl", false, loader).getMethod("onLightUpdate", long.class);
                get = manager.getMethod("get", LevelAccessor.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                get = null;
            }
        }
        return get != null;
    }

    /** Render thread, outside level rendering: Flywheel's worker threads read the set of changed sections during a frame. */
    public static void lightChanged(ClientLevel level, LongSet sections) {
        if (!present()) return;
        try {
            Object manager = get.invoke(null, level);
            if (manager == null) return;
            Object blocks = blockEntities.invoke(manager), mobs = entities.invoke(manager);
            for (var i = sections.iterator(); i.hasNext(); ) {
                long s = i.nextLong();
                lightUpdate.invoke(blocks, s);
                lightUpdate.invoke(mobs, s);
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            get = null;
        }
    }
}
