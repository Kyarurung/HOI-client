package dev.hoi.client.ui.tooltip;

import dev.hoi.client.ui.UiNativeFont;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

public record TooltipBody(List<ClientTooltipComponent> lines) implements ClientTooltipComponent {
    public static List<ClientTooltipComponent> of(List<ClientTooltipComponent> lines) { return lines.isEmpty() ? lines : List.of(new TooltipBody(lines)); }
    @Override public int getHeight(Font font) { return Tooltips.textHeight(lines.size()) + 1; }
    @Override public int getWidth(Font font) { return lines.stream().mapToInt(line -> line.getWidth(font)).max().orElse(0); }
    @Override public void extractText(GuiGraphicsExtractor g, Font font, int x, int y) { each(g, y, (line, top) -> line.extractText(g, font, x, top)); }
    @Override public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) { each(g, y, (line, top) -> line.extractImage(font, x, top, width, height, g)); }
    private void each(GuiGraphicsExtractor g, int y, java.util.function.ObjIntConsumer<ClientTooltipComponent> draw) {
        for (int i = 0; i < lines.size(); i++) {
            g.pose().pushMatrix();
            g.pose().translate(0, UiNativeFont.TOOLTIP.cursor(i * UiNativeFont.TOOLTIP.line()));
            draw.accept(lines.get(i), y);
            g.pose().popMatrix();
        }
    }
}
