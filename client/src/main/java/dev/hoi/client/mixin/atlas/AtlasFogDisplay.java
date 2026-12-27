package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.hoi.client.map.MapFogRender;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(DisplayRenderer.class)
public abstract class AtlasFogDisplay {
    @WrapMethod(method = "submit(Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V")
    private void hoi$aboveFog(DisplayEntityRenderState state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera, Operation<Void> original) {
        if (state.renderState == null || state.renderState.billboardConstraints() == Display.BillboardConstraints.FIXED) original.call(state, pose, nodes, camera);
        else MapFogRender.above(() -> original.call(state, pose, nodes, camera));
    }
}
