package dev.hoi.client.screen.industry;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class IndustryProductionRender {
    private IndustryProductionRender() {}
    public static void startEnd(GuiGraphicsExtractor g, String fill, String background, int x, int y, int w, int h, double value) {
        startEnd(g, fill, background, x, y, w, h, value, 0);
    }
    public static void startEnd(GuiGraphicsExtractor g, String fill, String background, int x, int y, int w, int h, double value, int end) {
        int filled = Math.round(w * (float)Math.clamp(value, 0, 1)), bright = Math.min(filled, w - 1);
        if (background != null) part(g, background, x, y, w, h, end, filled, w, 0, 0, 1);
        part(g, fill, x, y, w, h, end, 0, filled, 0, 1f / 3, 2f / 3);
        part(g, fill, x, y, w, h, end, 0, filled, 0, 0, 1f / 3);
        part(g, fill, x, y, w, h, end, 0, bright, w - filled, 2f / 3, 1);
        float corner = 1f / (3 * h);
        part(g, fill, x, y + 1, w, h - 2, end, bright, filled, w - filled, 2f / 3 + corner, 1 - corner);
    }
    private static void part(GuiGraphicsExtractor g, String path, int x, int y, int w, int h, int end, int from, int to, int shift, float v0, float v1) {
        float source = end == 0 ? w : UiAssets.imageSize(path)[0];
        float[] xs = {0, end, w - end, w}, us = {0, end, source - end, source};
        for (int i = 0; i < 3; i++) {
            float left = Math.max(from + shift, xs[i]), right = Math.min(to + shift, xs[i + 1]);
            if (left >= right) continue;
            float scale = (us[i + 1] - us[i]) / (xs[i + 1] - xs[i]);
            g.blit(texture(path), x + (int)left - shift, y, x + (int)right - shift, y + h, (us[i] + (left - xs[i]) * scale) / source, (us[i] + (right - xs[i]) * scale) / source, v0, v1);
        }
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
