package io.github.profetgit.travelerslantern.mixin.client;

import io.github.profetgit.travelerslantern.client.DynamicLight;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Colorful Lighting returns an entity's colored light from the first line of EntityRenderer.getPackedLightCoords, which
 * skips the return hook in EntityRendererMixin; here, one call up, the lantern's colour joins that light. Plain light is
 * left to EntityRendererMixin.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void travelerslantern$colored(E entity, float partial, CallbackInfoReturnable<Integer> cir) {
        int packed = cir.getReturnValueI();
        if (!DynamicLight.active() || !DynamicLight.colored(packed)) return;
        Vec3 p = entity.getLightProbePosition(partial);
        int lit = DynamicLight.apply(packed, p.x, p.y, p.z);
        if (lit != packed) cir.setReturnValue(lit);
    }
}
