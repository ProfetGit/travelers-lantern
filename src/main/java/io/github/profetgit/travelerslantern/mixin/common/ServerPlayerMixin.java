package io.github.profetgit.travelerslantern.mixin.common;

import io.github.profetgit.travelerslantern.server.FreeLantern;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Older versions don't copy a player's tags on respawn. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void travelerslantern$tags(ServerPlayer old, boolean keepEverything, CallbackInfo ci) {
        FreeLantern.carryOver(old, (ServerPlayer) (Object) this);
    }
}
