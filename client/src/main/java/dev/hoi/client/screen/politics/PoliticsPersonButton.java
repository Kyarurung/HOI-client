package dev.hoi.client.screen.politics;

import dev.hoi.client.ui.*;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.DialogView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class PoliticsPersonButton extends UiPanelButton {
    static final int NAME = 76, MINISTER_NAME = 67;
    private static final int MINISTER_SHIFT = 3, COST_GAP = 1, MINISTER_COST_GAP = 6, TRAIT_PITCH = 16, SPACE = 4;
    private static final double PORTRAIT_Y = 4.5, NAME_CENTER = 17, TRAIT_CENTER = 33, COST_CENTER = 52;
    private final DialogView.Tile tile;
    private final UiMenuStyle.Frame row;
    private final UiScrollBar list;
    private final boolean minister;
    PoliticsPersonButton(DialogView.Tile tile, UiMenuStyle.Frame row, UiScrollBar list, boolean minister, Runnable action) {
        super(tile.name(), row.ix(0), row.iy(0), row.ix(231) - row.ix(0), row.iy(74) - row.iy(0), action);
        this.tile = tile; this.row = row; this.list = list; this.minister = minister;
    }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var font = UiNativeFont.VCR02_14.font();
        var small = UiNativeFont.VCR02_10.font();
        boolean current = PoliticsChoice.current(tile);
        int x = minister ? MINISTER_NAME : NAME;
        g.enableScissor(row.ix(0), list.top(), row.ix(234), list.bottom());
        row.art(g, "politics/choice/grid_entry/frame_" + (current ? 1 : 0), minister ? MINISTER_SHIFT : 0, 0);
        row.art(g, tile.icon(), 11, PORTRAIT_Y, 62, 67, !PoliticsChoice.grayscale(tile));
        double end = current ? PoliticsChoice.COST_RIGHT : PoliticsChoice.price(g, small, row, tile, "politics/choice/political_power/frame_0", COST_CENTER, minister ? MINISTER_COST_GAP : COST_GAP) - SPACE;
        UiMenuStyle.text(g, font, row, Component.literal(tile.name()), x, NAME_CENTER, PoliticsChoice.COST_RIGHT - x, -1, 0xFFFFFFFF);
        var traits = PoliticsChoice.traits(tile);
        for (int i = 0; i < traits.size(); i++)
            UiMenuStyle.text(g, small, row, TooltipKeywordIcons.decorateLines(Tooltips.officerText(traits.get(i)), false), x, TRAIT_CENTER + TRAIT_PITCH * i, (i == 0 ? PoliticsChoice.COST_RIGHT : end) - x, -1, 0xFFFFFFFF);
        g.disableScissor();
    }
}
