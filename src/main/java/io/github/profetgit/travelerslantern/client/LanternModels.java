package io.github.profetgit.travelerslantern.client;

//? if >=26.1 {
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The lantern's block model, resolved once per block state (and again after a resource reload), drawn through
 * vanilla's own block-model submit, which Sodium's renderer also handles.
 */
public final class LanternModels {
    public static final boolean FALLBACK = false;
    public static volatile long fallbacks;
    private static final Map<BlockState, BlockModelRenderState> MODELS = new IdentityHashMap<>();
    private static BlockModelResolver resolver;
    private static Object modelSet;

    private LanternModels() {
    }

    public static void submit(BlockState state, PoseStack ps, SubmitNodeCollector c, int light, int outline) {
        Minecraft mc = Minecraft.getInstance();
        Object set = mc.getModelManager().getBlockModelSet();
        if (set != modelSet) {
            modelSet = set;
            MODELS.clear();
            resolver = null;
        }
        BlockModelRenderState rs = MODELS.get(state);
        if (rs == null) {
            if (resolver == null) resolver = new BlockModelResolver(mc.getModelManager());
            rs = new BlockModelRenderState();
            resolver.update(rs, state, BlockDisplayContext.create());
            MODELS.put(state, rs);
        }
        rs.submit(ps, c, light, OverlayTexture.NO_OVERLAY, outline);
    }
}
//?}
//? if >=1.21.9 <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;

// The lantern's block model, drawn through vanilla's own block submit (before 26.2 the game has no separate model resolver).
public final class LanternModels {
    public static final boolean FALLBACK = false;
    public static volatile long fallbacks;

    private LanternModels() {
    }

    public static void submit(BlockState state, PoseStack ps, SubmitNodeCollector c, int light, int outline) {
        c.submitBlock(ps, state, light, OverlayTexture.NO_OVERLAY, outline);
    }
}
*///?}
//? if >=1.21.5 <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;

// The lantern's block model, drawn straight into the entity's buffers.
public final class LanternModels {
    public static final boolean FALLBACK = false;
    public static volatile long fallbacks;

    private LanternModels() {
    }

    public static void submit(BlockState state, PoseStack ps, MultiBufferSource c, int light, int outline) {
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, ps, c, light, OverlayTexture.NO_OVERLAY);
    }
}
*///?}
//? if <1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

// The lantern's block model, drawn straight into the entity's buffers (before 1.21.5; 1.21.9 added the submit collector).
// A resource pack's model with no quads for the hanging state (empty, or built by a loader only chunk meshing runs)
// would draw nothing: then the lantern's item model is drawn instead.
public final class LanternModels {
    public static final boolean FALLBACK = true;
    public static volatile long fallbacks;
    private static final boolean NO_FALLBACK = Boolean.getBoolean("travelers_lantern.test.noFallback");
    private static final Map<BakedModel, Boolean> EMPTY = new IdentityHashMap<>();

    private LanternModels() {
    }

    public static void submit(BlockState state, PoseStack ps, MultiBufferSource c, int light, int outline) {
        Minecraft mc = Minecraft.getInstance();
        if (!NO_FALLBACK && hasNoQuads(mc, state)) {
            fallbacks++;
            // the flat sprite faces the wearer's side, where the lantern hangs
            ps.pushPose();
            ps.translate(0.5F, 0.5F, 0.5F);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
            // the item renderer centres its model on the origin itself
            mc.getItemRenderer().renderStatic(new ItemStack(state.getBlock()), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, ps, c, mc.level, 0);
            ps.popPose();
            return;
        }
        mc.getBlockRenderer().renderSingleBlock(state, ps, c, light, OverlayTexture.NO_OVERLAY);
    }

    // Test hook: the block model has nothing to draw for this state.
    public static boolean hasNoQuads(Minecraft mc, BlockState state) {
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        if (EMPTY.size() > 32) EMPTY.clear();
        return EMPTY.computeIfAbsent(model, m -> {
            RandomSource r = RandomSource.create(42);
            for (Direction d : Direction.values()) if (!m.getQuads(state, d, r).isEmpty()) return false;
            return m.getQuads(state, null, r).isEmpty();
        });
    }
}
*///?}
