package io.github.profetgit.travelerslantern.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Particles are lit by the lantern where they are. Vanilla asks for the light of the block they are in, which is 0 inside
 * a solid block (LightCoordsUtilMixin leaves those alone), so break particles pushed into a wall were black next to lit ones.
 */
@Mixin(Particle.class)
public abstract class ParticleMixin {
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;

    //? if >=26.1 {
    @ModifyReturnValue(method = "getLightCoords", at = @At("RETURN"))
    //?} else
    /*@ModifyReturnValue(method = "getLightColor", at = @At("RETURN"))*/
    private int travelerslantern$dynamic(int packed) {
        return DynamicLight.active() ? DynamicLight.apply(packed, x, y, z) : packed;
    }
}
