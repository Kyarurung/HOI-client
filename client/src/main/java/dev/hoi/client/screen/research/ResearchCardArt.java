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
import net.minecraft.resources.Identifier;

enum ResearchCardArt {
    SMALL("electronics_folder_", 92, 92, 46, 46, 63, 52),
    WIDE("", 203, 104, 101.5, 43.5, 57, 153),
    NAVAL("naval_folder_", 266, 104, 133, 43.5, 57, 216);
    private static final String PULSE = "research/card/border";
    private static final float UNIT = 0.3125f;
    private static final int FLASK = 20, FLASK_X = 8, SLOT_Y = 10, SLOT_WIDTH = 40, SLOT_HEIGHT = 27, FALLBACK = 64, EDGE = 10, PICTURE_BOX = 68, FPS = 15, BORDER = 11;
    static final int BAND_CENTER = 86;
    final int width, height;
    final double pictureX, pictureY;
    private final String folder;
    private final int flaskY, slotX;
    ResearchCardArt(String folder, int width, int height, double pictureX, double pictureY, int flaskY, int slotX) {
        this.folder = folder; this.width = width; this.height = height; this.pictureX = pictureX; this.pictureY = pictureY;
        this.flaskY = flaskY; this.slotX = slotX;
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
    String background(Status status) { return "research/source/gfx_technology_" + folder + state(this != SMALL && status == Status.ACTIVE ? Status.AVAILABLE : status) + "_item_bg"; }
    String name(Tech tech) { return this == SMALL || tech.source() == null ? "" : tech.source().cardName(); }
    void draw(GuiGraphicsExtractor g, Font font, UiMenuStyle.Frame frame, String country, Tech tech) {
        String background = background(tech.status());
        if (tech.status() != Status.ACTIVE) frame.art(g, background + "/frame_0", 0, 0);
        else if (this == SMALL) UiGlow.draw(g, PULSE, background, FPS, frame.x(0), frame.y(0), frame.size(width), frame.size(height), 0xFFFFFFFF);
        else {
            int insideWidth = width - 2 * EDGE, insideHeight = height - 2 * EDGE, outside = BORDER - EDGE;
            float u = (float)EDGE / width, v = (float)EDGE / height;
            g.pose().pushMatrix();
            g.pose().translate(frame.x(EDGE), frame.y(EDGE));
            g.pose().scale(frame.scale());
            g.blit(Identifier.parse("hoi:textures/gui/" + background + "/frame_0.png"), 0, 0, insideWidth, insideHeight, u, 1 - u, v, 1 - v);
            g.pose().popMatrix();
            String border = SMALL.background(tech.status());
            UiGlow.border(g, PULSE, border, FPS, frame.x(-outside), frame.y(-outside), width + 2 * outside, height + 2 * outside, 0, BORDER, BORDER, frame.scale());
            UiGlow.border(g, PULSE, border, FPS, frame.x(EDGE), frame.y(EDGE), insideWidth, PICTURE_BOX, EDGE, 1, 2, frame.scale());
        }
        String picture = UiAssets.technologyPath(country, tech);
        int[] size = UiAssets.imageSize(picture);
        if (size[0] > 0) frame.art(g, picture, pictureX - size[0] / 2.0, pictureY - size[1] / 2.0);
        else UiAssets.technology(g, country, tech, frame.ix(pictureX - FALLBACK / 2.0), frame.iy(pictureY - FALLBACK / 2.0), frame.len(FALLBACK), frame.len(FALLBACK), 0xFFFFFFFF);
        String name = name(tech);
        if (name.isEmpty()) return;
        float scale = UiText.scale(font);
        UiText.marquee(g, font, Component.literal(name).getVisualOrderText(), frame.x(EDGE), UiText.middleY(frame.y(BAND_CENTER), scale),
                frame.size(width - 2 * EDGE), scale, 0xFFFFFFFF, false, 0);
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
