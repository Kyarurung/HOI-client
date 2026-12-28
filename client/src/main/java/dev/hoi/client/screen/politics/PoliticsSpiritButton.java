package dev.hoi.client.screen.politics;

import dev.hoi.client.ui.*;
import dev.hoi.protocol.dialog.DialogView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class PoliticsSpiritButton extends UiPanelButton {
    static final int WIDTH = 231, PITCH = 74;
    private static final int CHOSEN_SHIFT = 7, NAME = 76, NAME_WIDTH = 152, COST_RIGHT = 221, COST_GAP = 7;
    private static final double ICON = 42, ICON_CENTER = 40, NAME_CENTER = 18, COST_CENTER = 53.5;
    private final DialogView.Tile tile;
    private final UiMenuStyle.Frame row;
    private final UiScrollBar list;
    private final String currency;
    PoliticsSpiritButton(DialogView.Tile tile, UiMenuStyle.Frame row, UiScrollBar list, String currency, Runnable action) {
        super(tile.name(), row.ix(10), row.iy(7), row.ix(235) - row.ix(10), row.iy(75) - row.iy(7), action);
        this.tile = tile; this.row = row; this.list = list; this.currency = currency;
    }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var font = Minecraft.getInstance().font;
        boolean current = PoliticsChoice.current(tile);
        g.enableScissor(row.ix(0), list.top(), row.ix(241), list.bottom());
        row.art(g, "officer/spirit/ui/entry/frame_" + (current ? 1 : 0), current ? CHOSEN_SHIFT : 0, 0);
        row.art(g, tile.icon(), ICON - UiAssets.imageSize(tile.icon())[0] / 2.0, ICON_CENTER - UiAssets.visibleCenter(tile.icon()), !PoliticsChoice.grayscale(tile));
        UiMenuStyle.text(g, font, row, Component.literal(tile.name()), NAME, NAME_CENTER, NAME_WIDTH, -1, 0xFFFFFFFF);
        if (!current) {
            double x = UiMenuStyle.number(g, font, row, PoliticsChoice.number(tile), COST_RIGHT, COST_CENTER, PoliticsChoice.costColor(tile)) - COST_GAP - UiAssets.imageSize(currency)[0];
            row.art(g, currency, x, COST_CENTER - UiAssets.visibleCenter(currency));
            if (PoliticsChoice.blocked(tile)) {
                String cross = "keywords/agency_trigger_no";
                row.art(g, cross, x - UiAssets.imageSize(cross)[0], COST_CENTER - UiAssets.visibleCenter(cross));
            }
        }
        g.disableScissor();
    }
}
