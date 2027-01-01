package dev.hoi.client.ui.industry;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiImageButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiPanelButton;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public record IndustryDivisionList(UiMenuStyle.Frame frame, int count, int height, int rowHeight, int rowWidth, int nameX) {
    private static final int WIDTH = 230, MARGIN = 7, ROW_X = 8, ICON_X = 4, ICON_WIDTH = 52, NAME_END = 2, BAR_RIGHT = 225, BAR_WIDTH = 9;
    public static IndustryDivisionList templates(UiMenuStyle.Frame frame, int count) { return new IndustryDivisionList(frame, count, 325, 50, 198, 58); }
    public static IndustryDivisionList names(UiMenuStyle.Frame frame, int count) { return new IndustryDivisionList(frame, count, 260, 30, 196, 5); }
    private int top() { return frame.iy(MARGIN); }
    private int bottom() { return frame.iy(height - MARGIN); }
    public int step() { return frame.len(rowHeight); }
    public UiScrollBar bar() { return new UiScrollBar(frame.ix(BAR_RIGHT) - BAR_WIDTH, top(), bottom(), bottom() - top(), count * step()); }
    public boolean contains(double x, double y) { return x >= frame.x(0) && x < frame.x(WIDTH) && y >= frame.y(0) && y < frame.y(height); }
    public void draw(GuiGraphicsExtractor g, int scroll) {
        g.nextStratum();
        frame.tile(g, "officer/hq/list_background", 0, 0, WIDTH, height, 64, UiMenuStyle.TILE);
        bar().draw(g, scroll);
    }
    public UiPanelButton row(String name, String icon, int index, int scroll, Runnable action) {
        int left = frame.ix(ROW_X), rowTop = top() + index * step() - scroll, right = Math.min(frame.ix(ROW_X + rowWidth), bar().x());
        var row = new UiPanelButton(name, left, rowTop, right - left, step(), action) {
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
                var font = dev.hoi.client.ui.UiNativeFont.VCR02_14.font();
                var art = new UiMenuStyle.Frame(left, rowTop, frame.scale());
                g.enableScissor(frame.ix(0), top(), right, bottom());
                UiAssets.nineSlice(g, "commander/commands/mini_tooltip/frame_0", left, rowTop, right - left, step(), 12, frame.scale());
                float middle = rowTop + step() / 2f, nameLeft = art.x(nameX), textScale = UiText.scale(font);
                if (!icon.isEmpty()) {
                    int[] size = UiAssets.imageSize(icon);
                    float fit = art.size(ICON_WIDTH) / size[0];
                    UiAssets.drawExact(g, icon, art.x(ICON_X), UiText.pixelY(middle - UiAssets.visibleCenter(icon) * fit), size[0] * fit, size[1] * fit);
                }
                UiText.marquee(g, font, Tooltips.officerText(name), nameLeft, UiText.middleY(middle, textScale), right - art.size(NAME_END) - nameLeft, textScale, UiMenuStyle.BUTTON, true, -1);
                g.disableScissor();
            }
        };
        row.setTooltip(Tooltips.createExact(name));
        return UiImageButton.clip(row, top(), bottom());
    }
    public boolean shows(UiPanelButton row) { return row.getHeight() > 0; }
}
