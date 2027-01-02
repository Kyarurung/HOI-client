package dev.hoi.client.ui;

import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class UiText {
    public static final int MIN_HEIGHT = 9;
    private UiText() {}
    public static void cell(GuiGraphicsExtractor g, Font font, String value, int x, int y, int width, int height, int color, boolean right) {
        cell(g, font, value, x, y, width, height, color, right, true);
    }
    private static Object marqueeScreen;
    private static int marqueeTicks;
    private static boolean marqueeHeld;
    public static void holdMarquee(boolean held) { marqueeHeld = held; }
    public static void tick(net.minecraft.client.Minecraft client) {
        var screen = client.gui.screen();
        if (screen != marqueeScreen) { marqueeScreen = screen; marqueeTicks = 0; }
        else if (!marqueeHeld) marqueeTicks++;
    }
    public static long marqueeMillis() { return marqueeTicks * 50L; }
    public static float width(Font font, FormattedCharSequence text) { return font.getSplitter().stringWidth(text); }
    public static float width(Font font, Component text) { return font.getSplitter().stringWidth(text); }
    public static void marquee(GuiGraphicsExtractor g, Font font, FormattedCharSequence text, float x, float y, float width, float scale, int color, boolean shadow, int align) {
        marquee(g, font, text, x, y, width, scale, color, shadow, align, marqueeMillis());
    }
    private static void marquee(GuiGraphicsExtractor g, Font font, FormattedCharSequence text, float x, float y, float width, float scale, int color, boolean shadow, int align, long elapsed) {
        var face = UiNativeFont.of(font);
        if (face != null) {
            var pose = g.pose();
            float unit = pose.m01() == 0 && pose.m00() > 0 ? 1 / pose.m00() : 1;
            y += inkMiddle(font, text) * (scale - unit);
            scale = unit;
        }
        var ink = UiNativeFont.ink(font, text);
        float textWidth = (align == 0 ? ink.right() - ink.left() : ink.right()) * scale, above = scale * (face == null ? 1 : Math.max(1, -face.top())), below = scale * (face == null ? 10 : Math.max(10, face.line() + face.top()));
        boolean overflow = textWidth > width + .01f;
        int hidden = overflow ? (int)Math.ceil(ink.right() - width / scale) : 0, offset = scrollingOffset(hidden, elapsed);
        float left = overflow ? x - offset * scale
                : align < 0 ? x : align > 0 ? x + width - ink.advance() * scale : x + (width - textWidth) / 2 - ink.left() * scale;
        if (overflow) g.enableScissor(Math.round(x) - (offset == 0 ? 1 : 0), (int)Math.floor(y - above), Math.round(x + width) + (offset == hidden ? 1 : 0), (int)Math.ceil(y + below));
        g.pose().pushMatrix();
        g.pose().translate(left, y);
        g.pose().scale(scale);
        g.text(font, text, 0, 0, color, shadow);
        g.pose().popMatrix();
        if (overflow) g.disableScissor();
    }
    public static void marquee(GuiGraphicsExtractor g, Font font, Component text, float x, float y, float width, float scale, int color, boolean shadow, int align) {
        boolean tokens = dev.hoi.client.ui.tooltip.TooltipKeywordIcons.tokens(text.getString());
        marquee(g, font, (tokens ? dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text, false) : text).getVisualOrderText(), x, y, width, scale, color, shadow, align);
    }
    public static void marquee(GuiGraphicsExtractor g, Font font, String text, float x, float y, float width, float scale, int color, boolean shadow, int align) {
        marquee(g, font, Component.literal(text), x, y, width, scale, color, shadow, align);
    }
    public static void cell(GuiGraphicsExtractor g, Font font, String value, int x, int y, int width, int height, int color, boolean right, boolean shadow) {
        float scale = scale(font);
        var text = net.minecraft.locale.Language.getInstance().getVisualOrder(Tooltips.officerText(value));
        marquee(g, font, text, x, centeredY(font, text, y, height, scale), width, scale, color, shadow, right ? 1 : 0);
    }
    public static void iconText(GuiGraphicsExtractor g, Font font, String icon, String value, int x, int y, int width, int height, int iconSize, float iconScale, int color) {
        float scale = scale(font);
        int size = Math.min(iconSize, Math.min(height, Math.max(1, width - 4)));
        int textWidth = Math.min(Math.round(font.width(Tooltips.officerText(value)) * scale), Math.max(1, width - size - 3));
        int left = x + (width - size - 3 - textWidth) / 2;
        int[] art = UiAssets.imageSize(icon);
        float artWidth = art[0] * iconScale, artHeight = art[1] * iconScale;
        UiAssets.drawAlignedContent(g, icon, icon, left + (size - artWidth) / 2f, y + (height - artHeight) / 2f, artWidth, artHeight);
        cell(g, font, value, left + size + 3, y, textWidth, height, color, false);
    }
    public static void level(GuiGraphicsExtractor g, UiNativeFont face, int value, float x, float lineTop, float width, int color) {
        level(g, face, Component.literal(Integer.toString(value)), x, lineTop, width, color);
    }
    public static void level(GuiGraphicsExtractor g, UiNativeFont face, Component value, float x, float lineTop, float width, int color) {
        marquee(g, face.font(), value, x, face.cursor(lineTop), width, 1, color, false, 0);
    }
    private static boolean oneLine(int count, Component text) { return count == 1 && text.getString().indexOf('\n') < 0; }
    private static boolean hangul(FormattedCharSequence text) { return !text.accept((index, style, point) -> point < 0xAC00 || point > 0xD7A3); }
    public static float centeredY(Font font, FormattedCharSequence text, float y, float height, float scale) {
        return y + height / 2 - inkMiddle(font, text) * scale;
    }
    public static float inkMiddle(Font font, FormattedCharSequence text) {
        var face = UiNativeFont.of(font);
        return face == null || hangul(text) ? font.lineHeight / 2f : face.digits();
    }
    public static float centeredY(Font font, String text, float y, float height, float scale) {
        return centeredY(font, Component.literal(text).getVisualOrderText(), y, height, scale);
    }
    public static void centeredInk(GuiGraphicsExtractor g, Font font, FormattedCharSequence text, double middle, float y, int color, boolean shadow) {
        var ink = UiNativeFont.ink(font, text);
        text(g, font, text, (float)middle - (ink.left() + ink.right()) / 2, y, color, shadow);
    }
    public static void centeredInk(GuiGraphicsExtractor g, Font font, String text, double middleX, double middleY, int color) {
        var line = Component.literal(text).getVisualOrderText();
        centeredInk(g, font, line, middleX, centeredY(font, line, (float)middleY, 0, 1), color, false);
    }
    public static float scale(Font font) { return Math.max(1f, MIN_HEIGHT / (float)font.lineHeight); }
    public static float pixelY(double y) {
        double gui = Minecraft.getInstance().getWindow().getGuiScale();
        return (float)(Math.ceil(y * gui - .5) / gui);
    }
    public static float pixel(float value) {
        float gui = Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
        return (float)Math.floor(value * gui + .5f) / gui;
    }
    public static float digitsY(Font font, double middle) {
        var face = UiNativeFont.of(font);
        return pixelY(middle - (face == null ? font.lineHeight / 2f : face.digits()));
    }
    public static void digits(GuiGraphicsExtractor g, Font font, String value, float x, double middle, float width, int color) {
        marquee(g, font, net.minecraft.locale.Language.getInstance().getVisualOrder(Tooltips.officerText(value)), x, digitsY(font, middle), width, 1, color, false, 0);
    }
    public static float middleY(double middle, float scale) { return pixelY(middle - 4.5 * scale); }
    public static void text(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
        text(g, font, Tooltips.officerText(text).getVisualOrderText(), x, y, color);
    }
    public static void text(GuiGraphicsExtractor g, Font font, FormattedCharSequence text, int x, int y, int color) {
        text(g, font, text, x, y, color, true);
    }
    public static void text(GuiGraphicsExtractor g, Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow) {
        g.pose().pushMatrix(); g.pose().translate(x, y);
        g.text(font, text, 0, 0, color, shadow); g.pose().popMatrix();
    }
    public static void text(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        if(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.tokens(text.getString()))text=dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text,false);
        text(g, font, text.getVisualOrderText(), x, y, color);
    }
    public static void centeredAt(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
        centeredAt(g, font, Tooltips.officerText(text), x, y, color);
    }
    public static void centeredAt(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        if(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.tokens(text.getString()))text=dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text,false);
        centeredInk(g, font, text.getVisualOrderText(), x, y, color, true);
    }
    public static void leftSingleLine(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color) {
        marqueeCell(g, font, text, x, y, width, height, color, true, -1);
    }
    public static void marqueeCell(GuiGraphicsExtractor g, Font font, Component text, float x, float y, float width, float height, int color, boolean shadow, int align) {
        if(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.tokens(text.getString()))text=dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text,false);
        var sequence = text.getVisualOrderText();
        marquee(g, font, sequence, x, centeredY(font, sequence, y, height, 1), width, 1, color, shadow, align);
    }
    public static void scrollingCell(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color, boolean centered) {
        scrollingCell(g, font, text, x, y, width, height, color, centered, marqueeMillis());
    }
    public static void left(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width, int height, int color) {
        left(g, font, Component.literal(text), x, y, width, height, color);
    }
    public static void scrollingCell(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color, boolean centered, long elapsedMillis) {
        if(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.tokens(text.getString()))text=dev.hoi.client.ui.tooltip.TooltipKeywordIcons.decorateLines(text,false);
        var line = text.copy().withColor(color).getVisualOrderText();
        marquee(g, font, line, x, centeredY(font, line, y, height, 1), width, 1, color, false, centered ? 0 : -1, elapsedMillis);
    }
    public static int scrollingOffset(int overflow,long elapsedMillis) {
        double travel = overflow / 24.0, phase = Math.max(0, elapsedMillis) / 1000.0 % (2 * travel + 2);
        return (int)Math.round(24 * Math.clamp(phase <= travel + 1 ? phase - 1 : 2 * travel + 2 - phase, 0, travel));
    }
    public static void left(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color) {
        lines(g, font, text, x, y, width, height, color, true, -1);
    }
    private static void lines(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color, boolean shadow, int align) {
        float pitch = UiNativeFont.line(font);
        var lines = Tooltips.split(font, text, Math.max(1, width));
        int count = Math.min(lines.size(), Math.max(1, (int)(height / pitch)));
        if (oneLine(count, text)) { marqueeCell(g, font, text, x, y, width, height, color, shadow, align); return; }
        float top = y + (height - (count - 1) * pitch) / 2 - UiNativeFont.MIDDLE;
        for (int i = 0; i < count; i++) marquee(g, font, lines.get(i), x, top + i * pitch, width, 1, color, shadow, align);
    }
    public static float rows(GuiGraphicsExtractor g, Font font, java.util.List<FormattedCharSequence> lines, float x, float top, float width, int color, int align) {
        for (var line : lines) {
            marquee(g, font, line, x, UiNativeFont.cursor(font, top), width, 1, color, false, align);
            top += UiNativeFont.line(font);
        }
        return top;
    }
    public static void middleRows(GuiGraphicsExtractor g, Font font, java.util.List<FormattedCharSequence> lines, float x, double middle, float width, int color, int align) {
        float pitch = UiNativeFont.line(font);
        for (int i = 0; i < lines.size(); i++) marquee(g, font, lines.get(i), x, middleY(middle + (i - (lines.size() - 1) / 2.0) * pitch, 1), width, 1, color, false, align);
    }
    public static void centeredSingleLine(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color) {
        marqueeCell(g, font, text, x, y, width, height, color, true, 0);
    }
    public static void centered(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width, int height, int color) {
        centered(g,font,Component.literal(text),x,y,width,height,color);
    }
    public static void centered(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width, int height, int color, boolean shadow) {
        centered(g, font, Component.literal(text), x, y, width, height, color, shadow);
    }
    public static void centered(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color) {
        centered(g, font, text, x, y, width, height, color, true);
    }
    public static void centered(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int width, int height, int color, boolean shadow) {
        lines(g, font, text, x, y, width, height, color, shadow, 0);
    }
}
