package dev.hoi.client.mixin.lobby;

import dev.hoi.client.screen.lobby.LobbySession;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class LobbyPlayers {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void hoi$hidePlayers(Entity entity, Frustum frustum, double x, double y, double z, float partial, CallbackInfoReturnable<Boolean> info) {
        if (entity instanceof Player && LobbySession.state().active()) info.setReturnValue(false);
    }
}
