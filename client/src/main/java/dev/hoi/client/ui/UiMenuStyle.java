package dev.hoi.client.ui;

import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class UiMenuStyle {
    public static final int TEXT = 0xFFE3E1D8, BUTTON = 0xFFFFFFFF, ACCENT = 0xFFB8BDB6, MUTED = 0xFF9B9D97;
    public record Window(String tile, int width, int originX, int headerX, int headerY, int titleX, int titleWidth, int closeX, int closeY, boolean clip, UiNativeFont face) {
        public Window(String tile, int width, int headerX, int titleX, UiNativeFont face) { this(tile, width, 0, headerX, 0, titleX, 0, 0, 0, true, face); }
    }
    public record Frame(float x, float y, float scale) {
        private static float pixel(float value) {
            double gui = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
            return gui > 0 ? (float)(Math.round(value * gui) / gui) : value;
        }
        public float x(double px) { return pixel(x + (float)(px * scale)); }
        public float y(double py) { return pixel(y + (float)(py * scale)); }
        public int ix(double px) { return Math.round(x(px)); }
        public int iy(double py) { return Math.round(y(py)); }
        public int len(double px) { return Math.round((float)(px * scale)); }
        public float size(double px) { return (float)(px * scale); }
        public boolean art(GuiGraphicsExtractor g, String path, double px, double py) {
            int[] size = UiAssets.imageSize(path);
            return size[0] > 0 && UiAssets.drawExact(g, path, x(px), y(py), size(size[0]), size(size[1]));
        }
        public boolean art(GuiGraphicsExtractor g, String path, double px, double py, boolean offered) {
            int[] size = UiAssets.imageSize(path);
            return art(g, path, px, py, size[0], size[1], offered);
        }
        public boolean art(GuiGraphicsExtractor g, String path, double px, double py, int pw, int ph, boolean offered) {
            g.pose().pushMatrix();
            g.pose().translate(x(px), y(py));
            g.pose().scale(scale);
            boolean drawn = offered ? UiAssets.draw(g, path, 0, 0, pw, ph) : UiAssets.drawGrayscale(g, path, 0, 0, pw, ph);
            g.pose().popMatrix();
            return drawn;
        }
        public boolean art(GuiGraphicsExtractor g, String path, double px, double py, double pw, double ph) {
            return UiAssets.drawExact(g, path, x(px), y(py), size(pw), size(ph));
        }
        public void tile(GuiGraphicsExtractor g, String path, double px, double py, int pw, int ph, int border, int declared) {
            g.pose().pushMatrix();
            g.pose().translate(x(px), y(py));
            g.pose().scale(scale);
            UiAssets.tiledNineSlice(g, path, 0, 0, pw, ph, border, 1, declared);
            g.pose().popMatrix();
        }
    }
    public static final int NO_HEADER = Integer.MIN_VALUE, TILE = 192;
    public static final Frame SCREEN = new Frame(0, 0, 1);
    private static final int HEADER_WIDTH = 794, HEADER_SOURCE_HEIGHT = 41, HEADER_CENTER = 19;
    private static final net.minecraft.resources.Identifier HEADER = net.minecraft.resources.Identifier.parse("hoi:textures/gui/decision/ui/window_header.png");
    private static final String THIN_BORDER = "commander/commands/tiled_window_thin_border2/frame_0", TILED_BG = "commander/commands/tiled_bg/frame_0";
    public static final Window DIPLOMACY = new Window(TILED_BG, 550, 0, -248, 6, 14, 0, 0, 0, true, UiNativeFont.VCR02_24), OCCUPATION = new Window(TILED_BG, 550, -249, 45, UiNativeFont.HOI_36HEADER),
            TEMPLATES = new Window("commander/commands/tiled_window_1b_thin_border/frame_0", 550, NO_HEADER, 45, UiNativeFont.VCR02_24);
    private UiMenuStyle() {}
    public static double savePlate(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean active) {
        UiAssets.button(g, "production/design/division/save", x, y, width, height, active);
        return y + height * 16.5 / 36;
    }
    public static Window window(dev.hoi.protocol.menu.MenuTab tab) {
        return switch (tab) {
            case POLITICS -> new Window(THIN_BORDER, 726, -5, -70, 4, 40, 400, 683, 6, true, UiNativeFont.VCR02_24);
            case TRADE -> new Window("commander/commands/tiled_window_1b_border/frame_0", 620, -6, -170, 6, 332, 217, 582, 8, false, UiNativeFont.VCR02_24);
            case CONSTRUCTION -> new Window(THIN_BORDER, 550, -9, -248, 7, 45, 240, 507, 9, true, UiNativeFont.VCR02_24);
            case PRODUCTION -> new Window("commander/commands/tiled_plain_bg/frame_0", 550, -6, -245, 7, 45, 440, 507, 9, true, UiNativeFont.VCR02_26);
            case RECRUITMENT -> new Window("commander/commands/tiled_window/frame_0", 550, -6, -248, 7, 45, 440, 507, 9, true, UiNativeFont.VCR02_24);
            case LOGISTICS -> new Window(THIN_BORDER, 560, -6, -240, 7, 45, 240, 514, 10, true, UiNativeFont.VCR02_24);
            case INTELLIGENCE -> new Window(TILED_BG, 550, -6, -245, 7, 45, 440, 507, 9, true, UiNativeFont.VCR02_24);
            case OFFICER_CORPS -> new Window(TILED_BG, 550, -6, 5, 7, 45, 440, 507, 10, true, UiNativeFont.VCR02_26);
            case DECISIONS -> new Window("diplomacy/dialog/panel_dark", 550, -6, -248, 7, 45, 440, 507, 9, true, UiNativeFont.VCR02_24);
            case RESEARCH -> new Window(THIN_BORDER, 550, -6, -245, 7, 45, 440, 507, 9, true, UiNativeFont.VCR02_24);
        };
    }
    public static Frame frame(Window window, int screenWidth, int pane) {
        float scale = pane / (float)window.width();
        return new Frame(window.originX() * scale, dev.hoi.client.ui.hud.HudMenuBar.windowTop(screenWidth), scale);
    }
    public static void window(GuiGraphicsExtractor g, Window window, Frame frame, int bottom) {
        int height = (int)Math.ceil((bottom - frame.y()) / frame.scale());
        frame.tile(g, window.tile(), 0, 0, window.width(), height, 64, TILE);
        header(g, window, frame);
    }
    private static void header(GuiGraphicsExtractor g, Window window, Frame frame) {
        if (window.headerX() == NO_HEADER) return;
        int start = Math.max(0, -window.headerX()), end = window.clip() ? Math.min(HEADER_WIDTH, window.width() - window.headerX()) : HEADER_WIDTH;
        if (end <= start) return;
        g.pose().pushMatrix();
        g.pose().translate(frame.x(window.headerX() + start), frame.y(window.headerY()));
        g.pose().scale(frame.scale());
        g.blit(HEADER, 0, 0, end - start, HEADER_SOURCE_HEIGHT, (float)start / HEADER_WIDTH, (float)end / HEADER_WIDTH, 0, 1);
        g.pose().popMatrix();
    }
    public static void title(GuiGraphicsExtractor g, Window window, Frame frame, String text) {
        title(g, window.face().font(), frame, text, window.titleX() + 2, window.headerY() + HEADER_CENTER, window.titleWidth() - 2, -1, TEXT);
    }
    public static void source(GuiGraphicsExtractor g, UiNativeFont face, Frame frame, net.minecraft.network.chat.Component text, double x, double top, double width, int align, int color) {
        UiText.marquee(g, face.font(), text, frame.x(x), face.cursor(frame.y(top)), frame.size(width), 1, color, false, align);
    }
    public static void title(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, Frame frame, String text, int x, double center, int width, int align, int color) {
        var line = net.minecraft.locale.Language.getInstance().getVisualOrder(Tooltips.officerText(text));
        UiText.marquee(g, font, line, frame.x(x), UiText.middleY(frame.y(center), 1), frame.size(width), 1, color, false, align);
    }
    public static void text(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, Frame frame, net.minecraft.network.chat.Component text, double x, double center, double width, int align, int color) {
        var line = net.minecraft.locale.Language.getInstance().getVisualOrder(text);
        UiText.marquee(g, font, line, frame.x(x), UiText.centeredY(font, line, frame.y(center), 0, 1), frame.size(width), 1, color, false, align);
    }
    public static double number(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, Frame frame, String value, double right, double center, int color) {
        var text = net.minecraft.network.chat.Component.literal(value);
        double x = right - numberWidth(font, frame, text);
        number(g, font, frame, text, x, center, color);
        return x;
    }
    public static void number(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, Frame frame, net.minecraft.network.chat.Component value, double x, double center, int color) {
        var line = value.getVisualOrderText();
        UiText.text(g, font, line, frame.x(x), UiText.centeredY(font, line, frame.y(center), 0, 1), color, false);
    }
    public static double numberWidth(net.minecraft.client.gui.Font font, Frame frame, net.minecraft.network.chat.Component value) {
        return UiText.width(font, value) / frame.scale();
    }
    public static UiMenuButton close(Window window, Frame frame, Runnable action) {
        return new UiMenuButton("×", frame.ix(window.closeX()), frame.iy(window.closeY()), frame.len(32), frame.len(33), action)
                .caption("").background("menu/close").art(frame.x(window.closeX()), frame.y(window.closeY()), frame.size(32), frame.size(33)).sound("ui.close");
    }
    public static UiMenuButton close(float x, float y, Runnable action) { return close("×", "menu/close", x, y, 16, 16.5f, action); }
    public static UiMenuButton close(String sprite, float x, float y, float w, float h, Runnable action) { return close("×", sprite, x, y, w, h, action); }
    public static UiMenuButton close(String label, String sprite, float x, float y, float w, float h, Runnable action) {
        int left = (int)Math.floor(x), upper = (int)Math.floor(y);
        return new UiMenuButton(label, left, upper, (int)Math.ceil(x + w) - left, (int)Math.ceil(y + h) - upper, action).caption("").background(sprite).art(x, y, w, h).sound("ui.close").closes();
    }
    public static void window(GuiGraphicsExtractor g, Window window, int x, int y, int w, int h) {
        g.enableScissor(x, y, x + w, y + h);
        UiAssets.tiledNineSlice(g, window.tile(), x - 32, y, w + 32, h + 32, 64, .5);
        g.disableScissor();
        header(g, window, new Frame(x, y, w / (float)window.width()));
    }
    public static void title(GuiGraphicsExtractor g, Window window, String text, int x, int y, int width) {
        title(g, window.face().font(), new Frame(x, y, width / (float)window.width()), text, window.titleX(), window.headerX() == NO_HEADER ? 27 : window.headerY() + HEADER_CENTER, window.width() - window.titleX() - 44, -1, TEXT);
    }
}
