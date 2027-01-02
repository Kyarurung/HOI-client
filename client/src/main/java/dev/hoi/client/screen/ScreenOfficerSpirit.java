package dev.hoi.client.screen;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.protocol.menu.MenuView;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

record ScreenOfficerSpirit(int x, int y, int emblem, int emblemY, int pictureX, int pictureY) {
    static final Map<String, List<ScreenOfficerSpirit>> CELLS = Map.of(
            "army", List.of(new ScreenOfficerSpirit(29, 123, 0, -8, 0, 2), new ScreenOfficerSpirit(195, 123, 9, -8, 1, 3), new ScreenOfficerSpirit(361, 123, 3, -10, 0, 0)),
            "navy", List.of(new ScreenOfficerSpirit(29, 124, 0, -8, 0, 2), new ScreenOfficerSpirit(195, 124, 12, -10, 0, 2), new ScreenOfficerSpirit(361, 124, 3, -10, 0, 0)),
            "air", List.of(new ScreenOfficerSpirit(92, 123, 6, -8, 0, 0), new ScreenOfficerSpirit(278, 123, 3, -10, 0, 2)));
    void draw(GuiGraphicsExtractor g, MenuView.Entry entry, float left, float top, float scale, boolean open, boolean over) {
        boolean adopted = entry.progress() > 0;
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale * .9f);
        UiAssets.drawSmooth(g, "officer/spirit/ui/background_" + (adopted ? open ? "clicked" : "enabled" : open ? "disabled_clicked" : "disabled"), 0, 0, 168, 70,
                UiDiplomacyAssets.Effect.BUTTON_STATE, over ? UiDiplomacyAssets.State.OVER : UiDiplomacyAssets.State.UP);
        if (entry.alert()) UiGlow.drawSmooth(g, "officer/" + entry.name(), "officer/spirit/ui/glow", 4.5f, -22.5f, 159, 115);
        picture(g, "officer/spirit/ui/category/frame_" + (adopted ? emblem : emblem + 1), 42.4f, emblemY - 11, 87.2f, 92);
        if (adopted) {
            int[] size = UiAssets.imageSize(entry.icon());
            picture(g, entry.icon(), 84 + pictureX - size[0] / 2f, 35 + pictureY - size[1] / 2f, size[0], size[1]);
        }
        g.pose().popMatrix();
    }
    private static void picture(GuiGraphicsExtractor g, String path, float x, float y, float w, float h) { UiAssets.drawSmooth(g, path, x, y, w, h, UiDiplomacyAssets.Effect.NONE, UiDiplomacyAssets.State.UP); }
}
