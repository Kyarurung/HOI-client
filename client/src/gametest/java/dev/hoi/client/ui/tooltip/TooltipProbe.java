package dev.hoi.client.ui.tooltip;

import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

public final class TooltipProbe {
    private TooltipProbe() {}
    public static List<String> at(Minecraft client, int x, int y) {
        var shown = new ArrayList<String>();
        var graphics = new GuiGraphicsExtractor(client, new GuiRenderState(), x, y) {
            @Override public void setTooltipForNextFrame(Font font, List<? extends FormattedCharSequence> lines, int mouseX, int mouseY) { add(shown, lines, false); }
            @Override public void setTooltipForNextFrame(Font font, List<FormattedCharSequence> lines, ClientTooltipPositioner positioner, int mouseX, int mouseY, boolean replace) { add(shown, lines, replace); }
            @Override public void setTooltipForNextFrame(Font font, List<FormattedCharSequence> lines, Optional<TooltipComponent> component, ClientTooltipPositioner positioner, int mouseX, int mouseY, boolean replace, Identifier style) { add(shown, lines, replace); }
        };
        client.gui.screen().extractRenderState(graphics, x, y, 0);
        return shown;
    }
    public static List<String> hovered(Minecraft client, int x, int y) {
        at(client, x, y);
        long started = Util.getMillis();
        while (Util.getMillis() == started) Thread.onSpinWait();
        return at(client, x, y);
    }
    private static void add(List<String> shown, List<? extends FormattedCharSequence> lines, boolean replace) {
        if (lines.isEmpty()) return;
        var text = new StringBuilder();
        for (var line : lines) {
            if (!text.isEmpty()) text.append('\n');
            line.accept((index, style, code) -> { text.appendCodePoint(code); return true; });
        }
        if (replace) shown.addFirst(text.toString()); else shown.add(text.toString());
    }
}
