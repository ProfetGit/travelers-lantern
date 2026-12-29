package io.github.profetgit.travelerslantern;

/** Vanilla API differences between the Minecraft versions this mod supports. */
public final class Compat {
    private Compat() {
    }

    /** Real-time ticks since the last frame (20 a second). */
    public static float realtimeDeltaTicks(net.minecraft.client.Minecraft mc) {
        //? if >=1.21.2 {
        return mc.getDeltaTracker().getRealtimeDeltaTicks();
        //?} else if >=1.21 {
        /*return mc.getTimer().getRealtimeDeltaTicks();
        *///?} else {
        /*return mc.getDeltaFrameTime();
        *///?}
    }

    /** The partial tick of the game time (the frame's position between two ticks). */
    public static float partialTick(net.minecraft.client.Minecraft mc) {
        //? if >=1.21.2 {
        return mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        //?} else if >=1.21 {
        /*return mc.getTimer().getGameTimeDeltaPartialTick(false);
        *///?} else {
        /*return mc.getFrameTime();
        *///?}
    }

    /** Test switch: BlockLook's copies get no lantern light, as before 0.4.37. */
    public static final boolean NO_LOOK = Boolean.getBoolean("travelers_lantern.test.noLook");

    /** A full opaque cube: its light cell is dark in vanilla and stays so. */
    private static final ClassValue<Boolean> WORLD_VIEWS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return type.getName().startsWith("io.github.profetgit.snappyblocks.") || !NO_LOOK && type.getName().startsWith("io.github.profetgit.blocklook.");
        }
    };

    /** Another mod's view of the real world around a block it draws itself (Snappy Blocks' mined, shaking copy, BlockLook's moving ones). */
    public static boolean worldView(Object level) {
        return level != null && WORLD_VIEWS.get(level.getClass());
    }

    /**
     * A cell that stays dark: a full opaque block, unless Snappy Blocks has left it out of this chunk mesh to draw it as
     * a moving copy. Then it is lit like the air it looks like, or the faces round it lose the lantern's light.
     */
    public static boolean solid(net.minecraft.world.level.block.state.BlockState state, Object level, net.minecraft.core.BlockPos pos) {
        return opaque(state, level, pos) && !leftOut(level, pos);
    }

    private static final ClassValue<java.util.Optional<java.lang.reflect.Method>> HIDES = new ClassValue<>() {
        @Override
        protected java.util.Optional<java.lang.reflect.Method> computeValue(Class<?> type) {
            for (Class<?> i : type.getInterfaces()) {
                if (!i.getName().equals("io.github.profetgit.snappyblocks.pop.HiddenRegion")) continue;
                try {
                    return java.util.Optional.of(i.getMethod("snappy_blocks$hides", long.class));
                } catch (NoSuchMethodException changed) {
                    break;
                }
            }
            return java.util.Optional.empty();
        }
    };

    private static boolean leftOut(Object level, net.minecraft.core.BlockPos pos) {
        var hides = HIDES.get(level.getClass());
        if (hides.isEmpty()) return false;
        try {
            return (Boolean) hides.get().invoke(level, pos.asLong());
        } catch (ReflectiveOperationException changed) {
            return false;
        }
    }

    private static boolean opaque(net.minecraft.world.level.block.state.BlockState state, Object level, net.minecraft.core.BlockPos pos) {
        //? if >=1.21.2 {
        return state.isSolidRender();
        //?} else {
        /*return state.isSolidRender((net.minecraft.world.level.BlockGetter) level, pos);
        *///?}
    }

    public static void screenshot(com.mojang.blaze3d.pipeline.RenderTarget target, java.util.function.Consumer<com.mojang.blaze3d.platform.NativeImage> then) {
        //? if >=1.21.5 {
        net.minecraft.client.Screenshot.takeScreenshot(target, then);
        //?} else {
        /*then.accept(net.minecraft.client.Screenshot.takeScreenshot(target));
        *///?}
    }
}
