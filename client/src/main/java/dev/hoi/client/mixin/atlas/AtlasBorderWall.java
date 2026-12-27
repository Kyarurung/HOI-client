package dev.hoi.client.mixin.atlas;

import dev.hoi.client.map.MapSkyRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.WorldBorderRenderer;
import net.minecraft.client.renderer.state.level.WorldBorderRenderState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldBorderRenderer.class)
public abstract class AtlasBorderWall {
    @Inject(method = "extract", at = @At("RETURN"))
    private void hoi$noWall(WorldBorder border, float partial, Vec3 camera, double distance, WorldBorderRenderState state, CallbackInfo info) {
        if (MapSkyRender.shown(Minecraft.getInstance().level)) state.alpha = 0;
    }
}
