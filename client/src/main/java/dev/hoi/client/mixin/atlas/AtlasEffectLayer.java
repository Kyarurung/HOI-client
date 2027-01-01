package dev.hoi.client.mixin.atlas;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.hoi.client.map.MapEffectRender;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.ArrayList;
import java.util.List;

@Mixin(SubmitNodeCollection.class)
public abstract class AtlasEffectLayer implements MapEffectRender.Layer {
    @Shadow @Final @Mutable private List<FeatureRenderPhase<?>> allPhases;
    @Unique private final SimpleFeatureRenderPhase hoi$aboveEffects = new SimpleFeatureRenderPhase();
    @Inject(method = "<init>", at = @At("RETURN"))
    private void hoi$addLayer(CallbackInfo info) {
        var phases = new ArrayList<>(allPhases); phases.add(hoi$aboveEffects); allPhases = List.copyOf(phases);
    }
    @ModifyExpressionValue(method = {"submitTextPart", "submitItem", "submitCustomGeometry"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/SubmitNodeCollection;solid:Lnet/minecraft/client/renderer/feature/phase/SimpleFeatureRenderPhase;"))
    private SimpleFeatureRenderPhase hoi$chooseLayer(SimpleFeatureRenderPhase solid) { return MapEffectRender.above() ? hoi$aboveEffects : solid; }
    @Override public SimpleFeatureRenderPhase hoi$aboveEffects() { return hoi$aboveEffects; }
}
