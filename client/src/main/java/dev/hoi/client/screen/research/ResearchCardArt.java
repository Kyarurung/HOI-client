package dev.hoi.client.screen.research;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.protocol.research.ResearchView.Status;
import dev.hoi.protocol.research.ResearchView.Tech;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

enum ResearchCardArt {
    SMALL("electronics_folder_", 92, 92, 46, 46, 63, 0, 52),
    WIDE("", 203, 104, 101.5, 43.5, 57, 10, 153),
    NAVAL("naval_folder_", 266, 104, 133, 43.5, 57, 10, 216);
    private static final String PULSE = "research/card/border";
    private static final float UNIT = 0.3125f;
    private static final int FLASK = 20, FLASK_X = 8, SLOT_Y = 10, SLOT_WIDTH = 40, SLOT_HEIGHT = 27, FALLBACK = 64, BAND_X = 10, BAND_CENTER = 86, PLATE_BAND_CENTER = 73, FPS = 15, BORDER = 11, STRIPE = 20, END = 16, CORNER = 9, RIM = 6;
    final int width, height;
    final double pictureX, pictureY;
    private final String folder;
    private final int flaskY, plate, slotX;
    ResearchCardArt(String folder, int width, int height, double pictureX, double pictureY, int flaskY, int plate, int slotX) {
        this.folder = folder; this.width = width; this.height = height; this.pictureX = pictureX; this.pictureY = pictureY;
        this.flaskY = flaskY; this.plate = plate; this.slotX = slotX;
    }
    static ResearchCardArt of(Tech tech) {
        return ResearchSourceLayout.iconOnly(tech) ? SMALL : tech.category().equals("NAVY") ? NAVAL : WIDE;
    }
    UiMenuStyle.Frame frame(ResearchLayout.ResearchNode node, float x, float y) {
        float unit = ResearchSourceLayout.position(node.tech()) == null ? Math.min(node.width() / (float)width, node.height() / (float)height) : (float)node.scale() * UNIT;
        return new UiMenuStyle.Frame(x + (node.width() - width * unit) / 2, y + (node.height() - height * unit) / 2, unit);
    }
    static String state(Status status) {
        return switch (status) { case COMPLETED -> "researched"; case AVAILABLE -> "available"; case ACTIVE -> "currently_researching"; case LOCKED -> "unavailable"; };
    }
    String background(Status status) { return "research/source/gfx_technology_" + (this == NAVAL && status == Status.ACTIVE ? "" : folder) + state(status) + "_item_bg"; }
    int bandCenter(Status status) { return this != SMALL && status == Status.ACTIVE ? plate + PLATE_BAND_CENTER : BAND_CENTER; }
    String name(Tech tech) { return this == SMALL || tech.source() == null ? "" : tech.source().cardName(); }
    void draw(GuiGraphicsExtractor g, Font font, UiMenuStyle.Frame frame, String country, Tech tech) {
        String background = background(tech.status());
        if (tech.status() == Status.ACTIVE) {
            int plateWidth = width - 2 * plate, plateHeight = height - 2 * plate;
            if (this == NAVAL) background = UiGlow.widened(background, plateWidth, STRIPE, END, CORNER, RIM);
            UiGlow.draw(g, this == SMALL ? PULSE : "research/card/" + tech.id(), background, FPS, frame.x(plate), frame.y(plate), frame.size(plateWidth), frame.size(plateHeight), 0xFFFFFFFF);
            if (this != SMALL) UiGlow.border(g, PULSE, SMALL.background(tech.status()), FPS, frame.x(plate - BORDER), frame.y(plate - BORDER), plateWidth + 2 * BORDER, plateHeight + 2 * BORDER, BORDER, frame.scale());
        } else frame.art(g, background + "/frame_0", 0, 0);
        String picture = UiAssets.technologyPath(country, tech);
        int[] size = UiAssets.imageSize(picture);
        if (size[0] > 0) frame.art(g, picture, pictureX - size[0] / 2.0, pictureY - size[1] / 2.0);
        else UiAssets.technology(g, country, tech, frame.ix(pictureX - FALLBACK / 2.0), frame.iy(pictureY - FALLBACK / 2.0), frame.len(FALLBACK), frame.len(FALLBACK), 0xFFFFFFFF);
        String name = name(tech);
        if (name.isEmpty()) return;
        float scale = UiText.scale(font);
        UiText.marquee(g, font, Component.literal(name).getVisualOrderText(), frame.x(BAND_X), UiText.middleY(frame.y(bandCenter(tech.status())), scale),
                frame.size(width - 2 * BAND_X), scale, 0xFFFFFFFF, false, 0);
    }
    void flask(GuiGraphicsExtractor g, UiMenuStyle.Frame frame) { frame.art(g, "mio/ui/gfx_design_team_icon/frame_0", FLASK_X, flaskY); }
    boolean overFlask(UiMenuStyle.Frame frame, double mouseX, double mouseY) { return over(frame, mouseX, mouseY, FLASK_X, flaskY, FLASK, FLASK); }
    void subTechnology(GuiGraphicsExtractor g, UiMenuStyle.Frame frame, Tech tech) { subTechnology(g, tech, frame.x(slotX), frame.y(SLOT_Y), frame.scale()); }
    boolean overSubTechnology(UiMenuStyle.Frame frame, double mouseX, double mouseY) { return over(frame, mouseX, mouseY, slotX, SLOT_Y, SLOT_WIDTH, SLOT_HEIGHT); }
    static void subTechnology(GuiGraphicsExtractor g, Tech tech, float x, float y, float scale) {
        var frame = new UiMenuStyle.Frame(x, y, scale);
        String art = "research/subtechnology/";
        boolean ship = tech.category().equals("NAVY");
        if (tech.status() == Status.ACTIVE) UiGlow.draw(g, "research/sub/" + tech.id(), art + state(tech.status()), 2, frame.x(0), frame.y(0), frame.size(SLOT_WIDTH), frame.size(SLOT_HEIGHT), 0xFFFFFFFF);
        else frame.art(g, art + state(tech.status()), 0, 0);
        frame.art(g, art + (ship ? "battlecruiser" : "rocket"), ship ? 3 : 2, 2);
    }
    private static boolean over(UiMenuStyle.Frame frame, double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= frame.x(x) && mouseX < frame.x(x) + frame.size(width) && mouseY >= frame.y(y) && mouseY < frame.y(y) + frame.size(height);
    }
}
