package dev.hoi.client.mixin.atlas;

import dev.hoi.client.map.MapSkyRender;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AtmosphericFogEnvironment.class)
public abstract class AtlasFogColor {
    @Inject(method = "getBaseColor", at = @At("HEAD"), cancellable = true)
    private void hoi$horizon(ClientLevel level, Camera camera, int distance, float partial, CallbackInfoReturnable<Vector3fc> result) {
        var color = MapSkyRender.fog(level, camera.position().y, distance);
        if (color != null) result.setReturnValue(color);
    }
}
