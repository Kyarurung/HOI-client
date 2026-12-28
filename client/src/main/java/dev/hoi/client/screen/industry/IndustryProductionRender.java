package dev.hoi.client.screen.industry;

import dev.hoi.client.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class IndustryProductionRender {
    private IndustryProductionRender() {}
    public static void startEnd(GuiGraphicsExtractor g, String fill, String background, int x, int y, int w, int h, double value) {
        if (background != null) g.blit(texture(background), x, y, x + w, y + h, 0, 1, 0, 1);
        int filled = Math.round(w * (float)Math.clamp(value, 0, 1));
        if (filled <= 0) return;
        var texture = texture(fill);
        float u = filled / (float)w;
        g.blit(texture, x, y, x + filled, y + h, 0, u, 1f / 3, 2f / 3);
        g.blit(texture, x, y, x + filled, y + h, 0, u, 0, 1f / 3);
        g.blit(texture, x, y, x + filled, y + h, 1 - u, 1, 2f / 3, 1);
    }
    private static Identifier texture(String path) {
        return Identifier.parse("hoi:textures/gui/" + path + ".png");
    }
    static void text(GuiGraphicsExtractor g, Font font, String value, int x, int y, int w, int h, int color) {
        text(g, font, value, x, y, w, h, color, 0);
    }
    static void text(GuiGraphicsExtractor g, Font font, String value, float x, float y, float w, float h, int color, int align) {
        if (g == null) return;
        float scale = Math.min(UiText.scale(font), h / (float)font.lineHeight);
        UiText.marquee(g, font, value, x, UiText.centeredY(font, value, y, h, scale), w, scale, color, true, align);
    }
    static void outlined(GuiGraphicsExtractor g, Font font, String value, float x, float y, float w, float h, int color, int align) {
        float scale = Math.min(UiText.scale(font), h / (float)font.lineHeight);
        UiText.outlined(g, font, Component.literal(value).getVisualOrderText(), x, UiText.centeredY(font, value, y, h, scale), w, scale, color, false, align);
    }
}
