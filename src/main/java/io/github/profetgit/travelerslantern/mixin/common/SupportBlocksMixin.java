package io.github.profetgit.travelerslantern.mixin.common;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 26.3 only: when a player lands, the server sends them the real blocks below where they were a moment before (26.4 looks
 * after the move, so it sends the floor). That is often the cell of the light block Lights shows them, so show it again.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SupportBlocksMixin {
    //? if >=26.3 <26.4 {
    @org.spongepowered.asm.mixin.Shadow
    public net.minecraft.server.level.ServerPlayer player;

    @org.spongepowered.asm.mixin.injection.Inject(method = "forceSendPlayerSupportBlocks", at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
        target = "Ljava/util/stream/Stream;forEach(Ljava/util/function/Consumer;)V", shift = org.spongepowered.asm.mixin.injection.At.Shift.AFTER))
    private void travelerslantern$light(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        io.github.profetgit.travelerslantern.server.Lights.resend(player);
    }
    //?}
}
