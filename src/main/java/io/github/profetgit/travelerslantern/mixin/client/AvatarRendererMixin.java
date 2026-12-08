package io.github.profetgit.travelerslantern.mixin.client;

//? if >=1.21.2 {
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import io.github.profetgit.travelerslantern.client.BeltState;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    @SuppressWarnings("unchecked")
    private void travelerslantern$layer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        AvatarRenderer<?> self = (AvatarRenderer<?>) (Object) this;
        ((LivingEntityRendererAccessor<AvatarRenderState, PlayerModel>) self).travelerslantern$addLayer(new BeltLayer(self));
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
        at = @At("TAIL"))
    private void travelerslantern$extract(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        ItemStack belt = BeltClient.lookOf(entity);
        ((BeltState) state).travelerslantern$setLantern(belt.isEmpty() ? null : Lanterns.hanging(belt));
        ((BeltState) state).travelerslantern$setUnlit(!belt.isEmpty() && BeltClient.unlit(entity));
    }
}
//?} else {
/*import io.github.profetgit.travelerslantern.client.BeltLayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    @SuppressWarnings("unchecked")
    private void travelerslantern$layer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
        PlayerRenderer self = (PlayerRenderer) (Object) this;
        ((LivingEntityRendererAccessor<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) self).travelerslantern$addLayer(new BeltLayer(self));
    }
}
*///?}
