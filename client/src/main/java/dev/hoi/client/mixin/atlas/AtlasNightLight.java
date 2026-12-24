package dev.hoi.client.mixin.atlas;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.hoi.client.map.MapNightLight;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Lightmap.class)
public abstract class AtlasNightLight {
    @Shadow @Final private GpuTextureView textureView;
    @Inject(method = "render", at = @At("TAIL"))
    private void hoi$night(LightmapRenderState state, CallbackInfo info) { MapNightLight.draw(textureView); }
}
