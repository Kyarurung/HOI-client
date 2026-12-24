package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hoi.client.map.MapFogRender;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public abstract class AtlasFogFrame {
    @WrapOperation(method = "executeSolid", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;solid:Lnet/minecraft/client/renderer/feature/phase/SimpleFeatureRenderPhase;"))
    private SimpleFeatureRenderPhase hoi$chooseLayer(SubmitNodeCollection nodes, Operation<SimpleFeatureRenderPhase> original) {
        return MapFogRender.above() ? ((MapFogRender.Layer) nodes).hoi$aboveFog() : original.call(nodes);
    }
}
