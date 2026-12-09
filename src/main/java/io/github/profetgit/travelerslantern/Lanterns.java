package io.github.profetgit.travelerslantern;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What counts as a lantern: any item that places a LanternBlock (vanilla, soul, the copper ones, modded ones). */
public final class Lanterns {
    private Lanterns() {
    }

    public static boolean is(ItemStack s) {
        return s != null && !s.isEmpty() && s.getItem() instanceof BlockItem b && b.getBlock() instanceof LanternBlock;
    }

    /** The block the lantern hangs as (hanging=true, so the model has its handle loop up). */
    public static BlockState hanging(ItemStack s) {
        BlockState st = ((BlockItem) s.getItem()).getBlock().defaultBlockState();
        return st.hasProperty(LanternBlock.HANGING) ? st.setValue(LanternBlock.HANGING, true) : st;
    }

    /**
     * The colour of the lantern's light as a shader pack's held-light uniform wants it (red, green, blue, 0 to 1), from
     * the flame in each vanilla texture: amber for a lantern, blue-cyan for a soul lantern, green for every copper
     * lantern (waxed or oxidized, the flame doesn't change). Only Iris's held light carries a colour; the world's block
     * light is a single brightness.
     */
    public static float[] color(ItemStack s) {
        return colourOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath());
    }

    /** The same colour for a placed lantern block (no item needed, so it works before a world has loaded). */
    public static float[] flame(BlockState state) {
        return colourOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
    }

    private static float[] colourOf(String id) {
        if (id.contains("soul")) return new float[] {0.35F, 0.90F, 0.95F};
        if (id.contains("copper")) return new float[] {0.50F, 0.95F, 0.55F};
        return new float[] {1.00F, 0.78F, 0.40F};
    }

    /** How far a block-mode light cell may trail the wearer's hip before it moves: fewer hops while walking, none turning on the spot. */
    private static final double HOLD = 0.55;

    /** Whether a block light already in this cell is close enough to the hip to stay there. */
    public static boolean holdsCell(BlockPos cell, Vec3 hip) {
        double dx = cell.getX() + 0.5 - hip.x, dz = cell.getZ() + 0.5 - hip.z, dy = cell.getY() + 0.5 - hip.y;
        return dx * dx + dz * dz <= HOLD * HOLD && Math.abs(dy) <= 1.3;
    }

    /** Light level the lantern gives (15 for a lantern, 10 for a soul lantern). */
    public static int light(ItemStack s) {
        return Math.max(0, Math.min(15, hanging(s).getLightEmission()));
    }
}
