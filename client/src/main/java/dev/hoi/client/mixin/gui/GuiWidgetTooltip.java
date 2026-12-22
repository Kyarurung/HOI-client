package dev.hoi.client.mixin.gui;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(WidgetTooltipHolder.class)
public abstract class GuiWidgetTooltip {
    @Shadow private Tooltip tooltip;
    @Unique private Tooltip hoiSummary, hoiFull;
    @ModifyVariable(method = "refreshTooltipForNextRenderPass", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean hoiDelayedTooltip(boolean hovered, GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean over, boolean focused, ScreenRectangle area) {
        if (hoiFull == null || tooltip != hoiFull) hoiSummary = tooltip;
        hoiFull = TooltipDelay.full(hoiSummary);
        if (hoiFull != null) tooltip = hovered ? TooltipDelay.visible(hoiSummary, area.left() + "," + area.top() + " ") : hoiSummary;
        return hovered;
    }
    @ModifyVariable(method = "refreshTooltipForNextRenderPass", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean hoiHoverOnly(boolean focused) {
        var screen = Minecraft.getInstance().gui.screen();
        boolean campaign = screen == null ? ClientCampaignHud.visible() : screen.getClass().getPackageName().startsWith("dev.hoi.client.");
        return focused && !campaign;
    }
}
