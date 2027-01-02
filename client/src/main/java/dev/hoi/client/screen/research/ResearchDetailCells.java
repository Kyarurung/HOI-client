package dev.hoi.client.screen.research;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.research.ResearchView;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

record ResearchDetailCells(GuiGraphicsExtractor g, Font font, UiMenuStyle.Frame frame, int mouseX, int mouseY) {
    private static final int TEXT = 0xFFE0E6E8, UNITS = 7, TERRAINS = 5;
    static boolean category(List<ResearchView.Upgrade> group) { return group.getFirst().scopeId().startsWith("category_"); }
    static int upgradeHeight(int units, int stats, int terrains) {
        int rows = 56 + unitRows(units) + 20 * stats;
        return terrains > 0 ? rows + 12 + 70 * ((terrains + TERRAINS - 1) / TERRAINS) : Math.max(92 + units * 30 / 7, rows);
    }
    static int unlockHeight(int stats, int battalions, int terrains) {
        return 136 + 15 * stats + 30 * battalions + (terrains > 0 ? 20 + 14 * terrains : 0);
    }
    private static int unitRows(int units) { return 30 * (Math.max(0, units - 1) / UNITS); }
    static int cardsHeight(List<ResearchDetails.ResearchCard> cards) {
        int height = 0;
        for (int i = 0; i < cards.size(); i++) height += cardHeight(cards, i);
        return height;
    }
    private static int cardHeight(List<ResearchDetails.ResearchCard> cards, int index) {
        boolean last = index + 1 == cards.size() || cards.get(index + 1).equipment() != cards.get(index).equipment();
        return 135 + 15 * cards.get(index).stats().size() + (last ? 50 : 0);
    }
    String cards(List<ResearchDetails.ResearchCard> cards) {
        String tooltip = "";
        for (int i = 0, top = 0; i < cards.size(); top += cardHeight(cards, i++)) {
            String hovered = card(cards.get(i), top);
            if (!hovered.isEmpty()) tooltip = hovered;
        }
        return tooltip;
    }
    private String card(ResearchDetails.ResearchCard card, int top) {
        String tooltip = "";
        int[] size = UiAssets.imageSize(card.texture());
        double left = Math.floor(273.5 - size[0] / 2.0), upper = top + Math.floor(34.5 - size[1] / 2.0);
        if (frame.art(g, card.texture(), left, upper) && over(left, upper, size[0], size[1]))
            tooltip = ProtocolTooltip.delayed("§H" + card.name() + "§!" + (card.note() == null ? "" : "\n" + card.note()), "\n\n", card.description());
        double x = 38;
        for (var resource : card.resources()) {
            var amount = Component.literal(resource.get(1));
            UiMenuStyle.text(g, UiNativeFont.HOI_18MBS.font(), frame, amount, x, top + 17.5, 60, -1, TEXT);
            x += UiNativeFont.HOI_18MBS.font().width(amount) / frame.scale();
            frame.art(g, "production/resources/" + resource.get(0), x, top + 4);
            x += 28;
        }
        if (over(38, top + 4, x - 38, 27)) tooltip = ResearchDetails.resourceTooltip();
        if (card.carrier()) frame.art(g, "commander/commands/airwing_carrier_icon/frame_0", 190, top);
        for (int i = 0; i < card.missions().size(); i++) {
            String mission = card.missions().get(i);
            frame.art(g, IndustryEquipmentDesigns.missionIcon(mission), 53 + 45 * i, top + 56);
            if (over(53 + 45 * i, top + 56, 42, 29)) tooltip = IndustryEquipmentDesigns.moduleMissionTooltip(card.id(), mission);
        }
        for (int i = 0; i < card.stats().size(); i++) {
            var line = card.stats().get(i);
            int cell = 58 + 224 * (i % 2), y = top + 89 + 30 * (i / 2);
            frame.art(g, "research/source/gfx_stats_entry_bg/frame_0", cell, y + 2);
            row(line.get(0), line.get(1), cell, cell + 210, y + 21);
            if (line.size() > 2 && over(cell, y + 2, 210, 28)) tooltip = line.get(2);
        }
        return tooltip;
    }
    ResearchView.TerrainValue upgrade(List<ResearchView.Upgrade> group) {
        var first = group.getFirst();
        for (int i = 0; i < group.size(); i++) frame.art(g, ResearchScreen.upgradeArt(group.get(i).scopeId()), 33 + 70 * (i % UNITS), 15 + 30 * (i / UNITS));
        if (category(group)) UiMenuStyle.text(g, font, frame, Tooltips.officerText(first.scope()), 88, 32, 365, -1, TEXT);
        int top = 50 + unitRows(group.size());
        for (var line : first.lines()) { wideRow(line, top); top += 20; }
        return terrains(first.terrain(), top + 12);
    }
    ResearchView.TerrainValue unlock(ResearchView.UnitCard unit) {
        frame.art(g, "research/detail/gfx_unit_" + unit.id() + "_icon_medium/frame_0", 113, 12);
        UiMenuStyle.text(g, font, frame, Tooltips.officerText(unit.name()), 193, 32, 300, -1, TEXT);
        for (int i = 0; i < unit.stats().size(); i++) {
            int x = 58 + 224 * (i % 2), y = 65 + 30 * (i / 2);
            frame.art(g, "research/source/gfx_stats_entry_bg/frame_0", x, y + 2);
            row(unit.stats().get(i).name(), unit.stats().get(i).value(), x - 5, x + 210, y + 21);
        }
        int top = 77 + 30 * ((unit.stats().size() + 1) / 2);
        for (int i = 0; i < unit.battalions().size(); i++, top += 30) {
            if (i == 0) UiMenuStyle.text(g, font, frame, Tooltips.officerText(unit.battalions().getFirst().name()), 68, top + 12.5, 385, -1, TEXT);
            else wideRow(unit.battalions().get(i), top);
        }
        return terrains(unit.terrain(), top);
    }
    private void wideRow(ResearchView.StatLine line, int top) {
        frame.art(g, "research/source/gfx_stats_entry_long_bg/frame_0", 103, top + 2);
        row(line.name(), line.value(), 103, 453, top + 10.5);
    }
    private void row(String name, String number, double left, double right, double center) {
        var value = Tooltips.officerText(number);
        double width = width(value);
        UiMenuStyle.text(g, font, frame, TooltipKeywordIcons.decorateLines(Tooltips.officerText(name), false), left, center, right - left - (width > 0 ? width + 8 : 0), -1, TEXT);
        UiMenuStyle.text(g, font, frame, value, left, center, right - left, 1, TEXT);
    }
    private double width(Component text) { return font.width(text) * UiText.scale(font) / frame.scale(); }
    private boolean over(double x, double y, double width, double height) {
        return mouseX >= frame.x(x) && mouseX < frame.x(x + width) && mouseY >= frame.y(y) && mouseY < frame.y(y + height);
    }
    private ResearchView.TerrainValue terrains(List<ResearchView.TerrainValue> terrains, int top) {
        ResearchView.TerrainValue hovered = null;
        for (int i = 0; i < terrains.size(); i++) {
            var terrain = terrains.get(i);
            int x = 68 + 82 * (i % TERRAINS), y = top + 70 * (i / TERRAINS);
            frame.art(g, "production/design/adjusters/" + terrain.id(), x + 18, y + 11);
            frame.art(g, "production/design/controls/adjuster_frame", x + 7, y + 5);
            boolean navy = terrain.id().startsWith("water_");
            String[] types = navy ? new String[]{"ship_movement", "attack_defense", "other"} : new String[]{"movement", "attack", "defense"};
            Double[] values = {terrain.movement(), terrain.attack(), terrain.defence()};
            if (navy) {
                values[1] = values[1] == null ? values[2] : values[2] == null ? values[1] : Math.min(values[1], values[2]) < 0 ? Math.min(values[1], values[2]) : Math.max(values[1], values[2]);
                values[2] = null;
            }
            int[] offsets = {11, 34, 56};
            for (int j = 0; j < 3; j++)
                frame.art(g, "production/design/controls/" + types[j] + "_" + (values[j] == null || Math.abs(values[j]) <= 1e-8 ? "neutral" : values[j] > 0 ? "positive" : "negative"), x + offsets[j], y + 42);
            if (over(x + 7, y + 5, 70, 62)) hovered = terrain;
        }
        return hovered;
    }
}
