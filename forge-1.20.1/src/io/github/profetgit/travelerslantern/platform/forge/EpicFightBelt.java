package io.github.profetgit.travelerslantern.platform.forge;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EntityType;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

// Epic Fight draws players with its own skinned body and hangs every other mod's layer on its root joint, with the
// vanilla model still in the vanilla pose. Crouching, the vanilla body tilts forward and the lantern swung out behind
// the kneeling body (half a block, scene sneak/ef_hip; same as platform/neoforge/EpicFightBelt, keep in step). This layer hangs it on Epic Fight's torso instead, with the
// vanilla body and legs in their rest pose. Loaded only when Epic Fight is installed (ForgeEntry): nothing
// else may name this class.
final class EpicFightBelt extends PatchedLayer<AbstractClientPlayer, AbstractClientPlayerPatch<AbstractClientPlayer>, PlayerModel<AbstractClientPlayer>, BeltLayer> {
    // Epic Fight's own height for vanilla layers on a humanoid's root joint (PHumanoidRenderer.getDefaultLayerHeightCorrection)
    private static final float LAYER_HEIGHT = 0.75F;

    static void install(IEventBus modBus) {
        modBus.addListener((PatchedRenderersEvent.Modify event) -> {
            if (event.get(EntityType.PLAYER) instanceof PPlayerRenderer r) r.addPatchedLayerAlways(BeltLayer.class, new EpicFightBelt());
        });
        TravelersLantern.LOG.info("Traveler's Lantern: following Epic Fight's body");
    }

    @Override
    protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch, AbstractClientPlayer p, BeltLayer layer, PoseStack ps,
                               MultiBufferSource buffer, int light, OpenMatrix4f[] poses, float bob, float yRot, float xRot, float partial) {
        if (layer == null) return;
        Joint torso = patch.getArmature().searchJointByName("Torso");
        Joint root = patch.getArmature().searchJointByName("Root");
        PlayerModel<AbstractClientPlayer> m = layer.getParentModel();
        PartPose body = m.body.storePose(), leftLeg = m.leftLeg.storePose(), rightLeg = m.rightLeg.storePose();
        m.body.resetPose();
        m.leftLeg.resetPose();
        m.rightLeg.resetPose();
        ps.pushPose();
        if (torso != null) {
            // the root's frame turned and moved the way the torso is animated: unchanged at rest, so the lantern hangs
            // where Epic Fight's default put it, and from there it follows the torso
            MathUtils.mulStack(ps, poses[torso.getId()]);
            MathUtils.mulStack(ps, OpenMatrix4f.invert(torso.getLocalTransform(), null));
        } else if (root != null) {
            MathUtils.mulStack(ps, poses[root.getId()]);
        }
        ps.translate(0, LAYER_HEIGHT, 0);
        ps.scale(-1, -1, 1);
        layer.render(ps, buffer, light, p, p.walkAnimation.position(), p.walkAnimation.speed(), partial, bob, yRot, xRot);
        ps.popPose();
        m.body.loadPose(body);
        m.leftLeg.loadPose(leftLeg);
        m.rightLeg.loadPose(rightLeg);
    }
}
