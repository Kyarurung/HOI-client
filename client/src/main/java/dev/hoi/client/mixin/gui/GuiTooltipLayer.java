package dev.hoi.client.mixin.gui;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiTooltipLayer {
    @Inject(method="extractRenderState",at=@At("HEAD"))
    private void hoiPanelSlide(DeltaTracker delta,boolean renderLevel,boolean renderHud,CallbackInfo callback) {
        dev.hoi.client.ui.UiPanelSlide.frame();
    }
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void hoiTooltipLayer(DeltaTracker delta,boolean renderLevel,boolean renderHud,CallbackInfo callback,@Local GuiGraphicsExtractor graphics) {
        dev.hoi.client.ui.UiWindowFade.leaving(graphics);
        dev.hoi.client.ui.tooltip.TooltipLayer.flush();
    }
}
