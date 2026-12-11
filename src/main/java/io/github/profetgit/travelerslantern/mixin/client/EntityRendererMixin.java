package io.github.profetgit.travelerslantern.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Entities near a belt lantern are lit by it (at their exact position, so the light slides smoothly over them).
 * A wrap, not an inject: other mods (ETF, dynamic light mods) set this return value too, and one that returns early
 * skips every later injector on RETURN. The wrap runs around all of them and raises whatever comes out.
 */
@Mixin(value = EntityRenderer.class, priority = 1500)
public abstract class EntityRendererMixin {
    @WrapMethod(method = "getPackedLightCoords")
    private int travelerslantern$dynamic(Entity entity, float partial, Operation<Integer> original) {
        int packed = original.call(entity, partial);
        if (!DynamicLight.active()) return packed;
        Vec3 p = entity.getLightProbePosition(partial);
        return DynamicLight.apply(packed, p.x, p.y, p.z);
    }
}
