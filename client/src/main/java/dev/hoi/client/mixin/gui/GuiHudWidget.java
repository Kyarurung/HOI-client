package dev.hoi.client.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.hoi.client.ui.UiPanelSlide;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractWidget.class)
public abstract class GuiHudWidget {
    @WrapMethod(method = "extractRenderState")
    private void hoiStillBar(GuiGraphicsExtractor graphics, int x, int y, float delta, Operation<Void> original) {
        if (getClass().getPackageName().equals("dev.hoi.client.ui.hud")) UiPanelSlide.still(graphics, () -> original.call(graphics, x, y, delta));
        else original.call(graphics, x, y, delta);
    }
}
