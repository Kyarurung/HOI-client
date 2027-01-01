package dev.hoi.client.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.hoi.client.ui.UiPanelSlide;
import dev.hoi.client.ui.hud.HudVisibility;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class GuiMenuBackground {
    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void hoi$clearMenuBackground(GuiGraphicsExtractor graphics, int x, int y, float delta, CallbackInfo callback) {
        if (getClass().getPackageName().startsWith("dev.hoi.client.")) callback.cancel();
    }
    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void hoiOwnText(GuiGraphicsExtractor graphics, int x, int y, float delta, Operation<Void> original) {
        var screen = (Screen)(Object)this;
        if (HudVisibility.own(screen)) HudVisibility.draw(() -> {
            UiPanelSlide.departing(graphics);
            var pointer = UiPanelSlide.pointer(x, y);
            int mx = pointer.blocked() ? -1 : (int)pointer.x(), my = pointer.blocked() ? -1 : (int)pointer.y();
            UiPanelSlide.hover(pointer, x, y, () -> UiPanelSlide.render(screen, graphics, () -> original.call(graphics, mx, my, delta)));
        });
        else original.call(graphics, x, y, delta);
    }
}
