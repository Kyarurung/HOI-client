package dev.hoi.client.mixin.atlas;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.hoi.client.map.MapSkyRender;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class AtlasSky {
    @Shadow @Final private GpuBuffer endSkyBuffer;
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void hoi$onePicture(ClientLevel level, float partial, Camera camera, SkyRenderState state, CallbackInfo info) {
        if (!MapSkyRender.shown(level)) return;
        state.skybox = DimensionType.Skybox.END; state.endFlashIntensity = 0;
    }
    @Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
    private void hoi$mapSky(RenderPass pass, CallbackInfo info) {
        if (MapSkyRender.draw(pass, endSkyBuffer)) info.cancel();
    }
}
