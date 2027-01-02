package dev.hoi.client.screen.occupation;

import dev.hoi.client.ui.*;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.occupation.OccupationPayloads.Option;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import java.util.List;

final class OccupationOptionButton extends UiPanelButton {
    private record Column(String icon, double iconY, double scale, double gap, double textX) {}
    static final int PITCH = 38;
    private static final double MIDDLE = 22.5;
    private static final int SELECTED = 0xFFFFBD00;
    private static final List<Column> LAW = List.of(new Column("map_detail/resistance", 10, .8, 25, 293), new Column("map_detail/compliance", 10, .8, 25, 358), new Column("hud/manpower", 8, .9, 25, 448));
    private static final List<Column> TEMPLATE = List.of(new Column("occupation/manpower_cost", 12, 1, 25, 310), new Column("occupation/production_cost", 13, 1, 25, 385), new Column("stats/hardness", 15, 1, 37, 465));
    private final Option option;
    private final UiMenuStyle.Frame row;
    private final UiScrollBar list;
    private final boolean templates, selected;
    private final double[] starts;
    private final float textScale;
    OccupationOptionButton(String label, Option option, UiMenuStyle.Frame row, UiScrollBar list, boolean templates, boolean selected, double[] starts, float textScale, Runnable action) {
        super(label, row.ix(6), row.iy(2), row.ix(500) - row.ix(6), row.len(PITCH), action);
        this.option = option; this.row = row; this.list = list; this.templates = templates; this.selected = selected; this.starts = starts; this.textScale = textScale;
    }
    static double[] starts(List<Option> options, boolean templates, float unit, float textScale) {
        var font = UiNativeFont.HOI_18MBS.font();
        var columns = templates ? TEMPLATE : LAW;
        var result = new double[columns.size()];
        double limit = 490;
        for (int i = columns.size() - 1; i >= 0; i--) {
            int column = i;
            int width = options.stream().filter(option -> option.columns().size() > column).mapToInt(option -> font.width(Tooltips.officerText(option.columns().get(column)))).max().orElse(0);
            result[i] = Math.min(columns.get(i).textX(), limit - width * textScale / unit);
            limit = result[i] - columns.get(i).gap() - 4;
        }
        return result;
    }
    Option option() { return option; }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var columns = templates ? TEMPLATE : LAW;
        g.enableScissor(row.ix(0), list.top(), getX() + getWidth(), list.bottom());
        row.art(g, "occupation/select_entry" + (!option.enabled() ? "_disabled" : selected ? "_selected" : ""), 0, 0);
        if (getMessage().getString().equals(option.name())) {
            if (templates) row.art(g, option.icon(), 0, MIDDLE - UiAssets.visibleCenter(option.icon()));
            else row.art(g, option.icon(), 11, 8, 30, 30);
        }
        double nameX = templates ? 70 : 43;
        text(g, Component.literal(getMessage().getString()), nameX, starts[0] - columns.getFirst().gap() - 6 - nameX, selected ? SELECTED : UiMenuStyle.TEXT);
        for (int i = 0; i < Math.min(columns.size(), option.columns().size()); i++) {
            var column = columns.get(i);
            int[] size = UiAssets.imageSize(column.icon());
            row.art(g, column.icon(), starts[i] - column.gap(), column.iconY(), size[0] * column.scale(), size[1] * column.scale());
            text(g, Tooltips.officerText(option.columns().get(i)), starts[i], 495 - starts[i], UiMenuStyle.TEXT);
        }
        g.disableScissor();
    }
    private void text(GuiGraphicsExtractor g, Component value, double x, double width, int color) {
        var font = UiNativeFont.HOI_18MBS.font();
        var line = value.getVisualOrderText();
        float height = font.lineHeight * textScale;
        UiText.marquee(g, font, line, row.x(x), UiText.centeredY(font, line, row.y(MIDDLE) - height / 2, height, textScale), row.size(width), textScale, color, true, -1);
    }
}
