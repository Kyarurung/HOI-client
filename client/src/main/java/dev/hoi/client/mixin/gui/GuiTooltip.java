package dev.hoi.client.mixin.gui;

import dev.hoi.client.ClientCampaignHud;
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
        var client = Minecraft.getInstance();
        var screen = client.gui.screen();
        boolean campaign = screen == null ? ClientCampaignHud.visible() : screen.getClass().getPackageName().startsWith("dev.hoi.client.");
        return campaign ? TooltipWrap.split(font, text, Tooltips.width(client.getWindow().getGuiScaledWidth())) : font.split(text, width);
    }
}
