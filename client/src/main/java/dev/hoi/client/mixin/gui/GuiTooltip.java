package dev.hoi.client.mixin.gui;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.TooltipWrap;
import dev.hoi.client.ui.tooltip.Tooltips;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Tooltip.class)
public abstract class GuiTooltip {
    @Redirect(method = "splitTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;split(Lnet/minecraft/network/chat/FormattedText;I)Ljava/util/List;"))
    private static List<FormattedCharSequence> hoiSplit(Font font, FormattedText text, int width) {
        return HudVisibility.text() ? TooltipWrap.split(UiNativeFont.TOOLTIP.font(), text, Tooltips.width(Minecraft.getInstance().getWindow().getGuiScaledWidth())) : font.split(text, width);
    }
}
