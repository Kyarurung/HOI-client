package dev.hoi.client.mixin.atlas;

import dev.hoi.client.map.MapNight;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class AtlasNight {
    @Shadow private boolean needsUpdate;
    @Inject(method = "extract", at = @At("HEAD"))
    private void hoi$night(LightmapRenderState state, float partial, CallbackInfo info) {
        if (MapNight.advance()) needsUpdate = true;
    }
}
