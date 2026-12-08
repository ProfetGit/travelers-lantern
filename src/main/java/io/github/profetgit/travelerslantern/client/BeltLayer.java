package io.github.profetgit.travelerslantern.client;

//? if >=1.21.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.compat.Emf;
import io.github.profetgit.travelerslantern.demo.ExtraDraw;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Draws the belt lantern on players (and mannequins), hanging at the side of the hip. It follows the body part as the
 * game (or a resource pack's animation, through Entity Model Features) posed it this frame.
 */
public final class BeltLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** The lantern at this fraction of block size: about a sixth of the player's height. */
    static final float BASE_SCALE = 0.42F;
    /**
     * Hook on the body part, in model pixels: x to the hip's side (+x is the player's left), y down, z forward (-). It
     * hangs just outside the hip, below the hand, so the thigh swings past it and the arm swings above it.
     */
    static final float HOOK_X = 4.5F, HOOK_Y = 12.4F, HOOK_Z = -0.3F;
    /** From the hook (the top of the hanging model's handle) to the middle of the lantern's body, in blocks. */
    static float scale() {
        return BASE_SCALE * Config.get().size / 100F;
    }
    /** Half the lantern body's width, in blocks. */
    static float length() {
        return 11.5F / 16 * scale();
    }

    static float radius() {
        return 3F / 16 * scale();
    }

    /** Test hooks: lanterns drawn on the local player and on other players so far. */
    public static int drawnLocal, drawnOthers;
    // Test hook: the local player's hook height above the feet at its last draw, in blocks.
    public static float hookY, hookX;

    public BeltLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack ps, SubmitNodeCollector c, int light, AvatarRenderState st, float yRot, float xRot) {
        BlockState lantern = ((BeltState) st).travelerslantern$lantern();
        if (lantern == null || st.isSpectator) return;
        if (ExtraDraw.wraps(st.id)) {
            ExtraDraw.run(ps, ((BeltState) st).travelerslantern$root(), () -> submit(ps, c, light, st, yRot, xRot));
            return;
        }
        PlayerModel m = getParentModel();
        boolean left = Config.get().leftSide;
        float side = left ? 1 : -1;

        Matrix4f toWorld = new Matrix4f(((BeltState) st).travelerslantern$root()).invert().mul(ps.last().pose());
        ps.pushPose();
        m.root().translateAndRotate(ps);
        m.body.translateAndRotate(ps);
        ps.translate(side * HOOK_X / 16, HOOK_Y / 16, HOOK_Z / 16);
        Matrix4f hook = new Matrix4f(((BeltState) st).travelerslantern$root()).invert().mul(ps.last().pose());

        Swing.Box[] boxes = {
            box(m, m.body, 0, 6, 0, 4, 6, 2, 0),
            box(m, left ? m.leftLeg : m.rightLeg, 0, 6, 0, 2, 6, 2, left ? 1 : -1)
        };
        float bodyRot = st.bodyRot + ExtraDraw.turn;
        Quaternionf q = Swing.orient(st.id, ExtraDraw.world(BeltClient.worldPass()), Swing.inBlocks(((BeltState) st).travelerslantern$root()), st.ageInTicks, bodyRot, st.x, st.y, st.z,
            hook, toWorld, boxes, length() * st.scale, radius(), st.walkAnimationPos, st.walkAnimationSpeed, Emf.animated(m) ? 0.25F : 1F, side);
        ExtraDraw.drawn(hook, q, bodyRot);
        if (net.minecraft.client.Minecraft.getInstance().player != null && st.id == net.minecraft.client.Minecraft.getInstance().player.getId()) { hookY = hook.m31(); hookX = hook.m30(); }
        ps.rotateAround(q, 0, 0, 0);
        // block space has +y up; the model's +y points down
        ps.rotateAround(Axis.XP.rotationDegrees(180), 0, 0, 0);
        float size = scale();
        ps.scale(size, size, size);
        ps.translate(-0.5F, -1.0F, -0.5F);
        boolean out = ((BeltState) st).travelerslantern$unlit();
        int lit = out ? light : DynamicLight.colored(light) ? DynamicLight.glow(light, lantern.getLightEmission(), io.github.profetgit.travelerslantern.Lanterns.flame(lantern))
            : LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), lantern.getLightEmission()), LightCoordsUtil.sky(light));
        //? if >=26.3 {
        if (out) UnlitModels.submit(lantern, ps, c, lit);
        else LanternModels.submit(lantern, ps, c, lit, st.outlineColor);
        //?} else {
        /*LanternModels.submit(lantern, ps, c, lit, st.outlineColor);
        *///?}
        if (net.minecraft.client.Minecraft.getInstance().player != null && st.id == net.minecraft.client.Minecraft.getInstance().player.getId()) drawnLocal++;
        else drawnOthers++;
        ps.popPose();
    }

    /** A body box in model space: centre and half size in pixels, in the part's own frame. */
    private static Swing.Box box(PlayerModel m, ModelPart part, float cx, float cy, float cz, float hx, float hy, float hz, int out) {
        PoseStack p = new PoseStack();
        m.root().translateAndRotate(p);
        part.translateAndRotate(p);
        return new Swing.Box(new Matrix4f(p.last().pose()), cx / 16, cy / 16, cz / 16, hx / 16, hy / 16, hz / 16, out);
    }
}
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.demo.ExtraDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

// Draws the belt lantern on players, hanging at the side of the hip (1.21.1: no render states, the entity is passed to
// the layer and the root pose is kept by LivingEntityRendererMixin).
public final class BeltLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static final float BASE_SCALE = 0.42F;
    static final float HOOK_X = 4.5F, HOOK_Y = 12.4F, HOOK_Z = -0.3F;
    static float scale() {
        return BASE_SCALE * Config.get().size / 100F;
    }
    static float length() {
        return 11.5F / 16 * scale();
    }

    static float radius() {
        return 3F / 16 * scale();
    }

    public static int drawnLocal, drawnOthers;
    // Test hook: the local player's hook height above the feet at its last draw, in blocks.
    public static float hookY, hookX;

    // The pose the entity's render started from, set at LivingEntityRenderer.render HEAD.
    public static final Matrix4f ROOT = new Matrix4f();

    public BeltLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource c, int light, AbstractClientPlayer p, float limbSwing,
                       float limbSwingAmount, float partial, float age, float yaw, float pitch) {
        ItemStack belt = BeltClient.lookOf(p);
        if (belt.isEmpty() || p.isSpectator()) return;
        if (ExtraDraw.wraps(p.getId())) {
            ExtraDraw.run(ps, ROOT, () -> render(ps, c, light, p, limbSwing, limbSwingAmount, partial, age, yaw, pitch));
            return;
        }
        BlockState lantern = Lanterns.hanging(belt);
        PlayerModel<AbstractClientPlayer> m = getParentModel();
        boolean left = Config.get().leftSide;
        float side = left ? 1 : -1;

        Matrix4f toWorld = new Matrix4f(ROOT).invert().mul(ps.last().pose());
        ps.pushPose();
        m.body.translateAndRotate(ps);
        ps.translate(side * HOOK_X / 16, HOOK_Y / 16, HOOK_Z / 16);
        Matrix4f hook = new Matrix4f(ROOT).invert().mul(ps.last().pose());

        Swing.Box[] boxes = {
            box(m.body, 0, 6, 0, 4, 6, 2, 0),
            box(left ? m.leftLeg : m.rightLeg, 0, 6, 0, 2, 6, 2, left ? 1 : -1)
        };
        double x = Mth.lerp(partial, p.xOld, p.getX()), y = Mth.lerp(partial, p.yOld, p.getY()), z = Mth.lerp(partial, p.zOld, p.getZ());
        float bodyRot = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) + ExtraDraw.turn;
        Quaternionf q = Swing.orient(p.getId(), ExtraDraw.world(BeltClient.worldPass()), Swing.inBlocks(ROOT), age, bodyRot, x, y, z,
            hook, toWorld, boxes, length() * p.getScale(), radius(), limbSwing, limbSwingAmount, 1F, side);
        ExtraDraw.drawn(hook, q, bodyRot);
        if (p == Minecraft.getInstance().player) { hookY = hook.m31(); hookX = hook.m30(); }
        ps.rotateAround(q, 0, 0, 0);
        ps.rotateAround(Axis.XP.rotationDegrees(180), 0, 0, 0);
        float size = scale();
        ps.scale(size, size, size);
        ps.translate(-0.5F, -1.0F, -0.5F);
        boolean out = BeltClient.unlit(p);
        int lit = out ? light : DynamicLight.colored(light) ? DynamicLight.glow(light, lantern.getLightEmission(), Lanterns.flame(lantern))
            : LightTexture.pack(Math.max(LightTexture.block(light), lantern.getLightEmission()), LightTexture.sky(light));
        if (out) UnlitModels.submit(lantern, ps, c, lit);
        else LanternModels.submit(lantern, ps, c, lit, 0);
        if (Minecraft.getInstance().player != null && p.getId() == Minecraft.getInstance().player.getId()) drawnLocal++;
        else drawnOthers++;
        ps.popPose();
    }

    private static Swing.Box box(ModelPart part, float cx, float cy, float cz, float hx, float hy, float hz, int out) {
        PoseStack p = new PoseStack();
        part.translateAndRotate(p);
        return new Swing.Box(new Matrix4f(p.last().pose()), cx / 16, cy / 16, cz / 16, hx / 16, hy / 16, hz / 16, out);
    }
}
*///?}
