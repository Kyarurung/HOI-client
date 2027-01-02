package dev.hoi.client.screen.politics;

import dev.hoi.client.ui.*;
import dev.hoi.protocol.dialog.DialogView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class PoliticsSpiritButton extends UiPanelButton {
    private static final int CHOSEN_SHIFT = 7, NAME = 76, NAME_WIDTH = 152, COST_GAP = 7;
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
        var font = UiNativeFont.VCR02_14.font();
        boolean current = PoliticsChoice.current(tile);
        g.enableScissor(row.ix(0), list.top(), row.ix(241), list.bottom());
        row.art(g, "officer/spirit/ui/entry/frame_" + (current ? 1 : 0), current ? CHOSEN_SHIFT : 0, 0);
        row.art(g, tile.icon(), ICON - UiAssets.imageSize(tile.icon())[0] / 2.0, ICON_CENTER - UiAssets.visibleCenter(tile.icon()), !PoliticsChoice.grayscale(tile));
        UiMenuStyle.text(g, UiNativeFont.VCR02_16.font(), row, Component.literal(tile.name()), NAME, NAME_CENTER, NAME_WIDTH, -1, 0xFFFFFFFF);
        if (!current) PoliticsChoice.price(g, font, row, tile, currency, COST_CENTER, COST_GAP);
        g.disableScissor();
    }
}
