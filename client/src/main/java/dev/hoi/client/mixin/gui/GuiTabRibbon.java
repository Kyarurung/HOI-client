package dev.hoi.client.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hoi.client.ui.hud.HudTabText;
import dev.hoi.client.ui.hud.HudWarRibbon;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerTabOverlay.class)
public abstract class GuiTabRibbon {
    @Shadow private Component header;
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V"))
    private void hoiScrollRibbon(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence line, int x, int y, int color, Operation<Void> original) {
        if (HudWarRibbon.draw(graphics, line, x, y)) return;
        if (HudTabText.campaign(header)) HudTabText.draw(graphics, font, line, x, y, color);
        else original.call(graphics, font, line, x, y, color);
    }
}
