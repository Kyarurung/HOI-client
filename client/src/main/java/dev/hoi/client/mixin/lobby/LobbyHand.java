package dev.hoi.client.mixin.lobby;

import dev.hoi.client.screen.lobby.LobbySession;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class LobbyHand {
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void hoi$hideHand(CallbackInfo info) { if (LobbySession.state().active()) info.cancel(); }
}
