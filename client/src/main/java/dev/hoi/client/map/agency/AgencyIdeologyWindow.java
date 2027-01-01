package dev.hoi.client.map.agency;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.UiUnits;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.agency.AgencyView;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

public final class AgencyIdeologyWindow {
    private static final int WIDTH = 527, HEIGHT = 362;
    private static final int BUTTON = 36;
    private static final int[] IDEOLOGY = {154, 151, 205}, BACK = {70, 302, 123}, SEND = {350, 302, 123};
    private static AgencyView.Boost boost;
    private static UiMenuStyle.Frame frame;
    private static float left, top;
    private static boolean moving, sending;
    private static double grabX, grabY;
    private AgencyIdeologyWindow() {}
    public static void register() {
        HudVisibility.register("hoi:ideology_window", false, AgencyIdeologyWindow::covers, AgencyIdeologyWindow::draw);
    }
    public static void update(AgencyView view) {
        var client = Minecraft.getInstance();
        if (view.boost() != null) {
            boost = view.boost(); left = Float.NaN; moving = sending = false;
            if (client.gui.screen() == null) client.gui.setScreen(new MapCursor());
        } else if (boost != null && view.items().stream().noneMatch(item -> item.id().equals(boost.item()) && item.enabled()
                && item.parameters().getLast().choices().stream().anyMatch(choice -> choice.value().equals(boost.ideology())))) boost = null;
    }
    static boolean closeWindow() {
        boolean open = visible();
        boost = null;
        return open;
    }
    private static boolean visible() {
        return boost != null && AgencyHud.active() && !Minecraft.getInstance().gui.hud.isHidden() && HudVisibility.world();
    }
    private static void layout() {
        var screen = Minecraft.getInstance().getWindow();
        int width = screen.getGuiScaledWidth(), height = screen.getGuiScaledHeight(), menu = HudMenuBar.height(width), start = HudVisibility.left();
        float scale = Math.min(new UiUnits(width, height, 1).scale() * .5f, Math.min((width - start - 8f) / WIDTH, (height - menu - 8f) / HEIGHT));
        if (Float.isNaN(left)) { left = width / 2f - 263 * scale; top = height / 2f - 181 * scale; }
        left = Math.clamp(left, start, Math.max(start, width - WIDTH * scale));
        top = Math.clamp(top, menu, Math.max(menu, height - HEIGHT * scale));
        frame = new UiMenuStyle.Frame(left, top, scale);
    }
    public static boolean covers(double x, double y) { return visible() && frame != null && at(x, y, 0, 0, WIDTH, HEIGHT); }
    private static boolean at(double x, double y, double px, double py, double pw, double ph) {
        return x >= frame.x(px) && x < frame.x(px + pw) && y >= frame.y(py) && y < frame.y(py + ph);
    }
    private static boolean at(double x, double y, int[] button) { return at(x, y, button[0], button[1], button[2], BUTTON); }
    public static void draw(GuiGraphicsExtractor g, int mx, int my) {
        if (!visible()) return;
        if (sending && AgencyHud.assign(boost.item(), List.of(boost.target(), boost.ideology()))) {
            boost = null;
            return;
        }
        layout();
        var font = dev.hoi.client.ui.UiNativeFont.VCR02_14.font();
        frame.art(g, "diplomacy/dialog/boost_party", 0, 0);
        UiMenuStyle.title(g, font, frame, UiCommandLabels.text("DIPLOMACY_BOOST_PARTY_POPULARITY_TITLE", "정당 인기도 증가"), 0, 42.5, 530, 0, UiMenuStyle.TEXT);
        UiMenuStyle.text(g, font, frame, Tooltips.officerText(boost.description()), 20, 107, 470, 0, 0xFFFFFFFF);
        frame.tile(g, "agency/operations/gfx_tiled_paper_bg2/frame_0", 136, 140, 240, 140, 64, 192);
        button(g, boost.label(), IDEOLOGY);
        button(g, UiCommandLabels.text("BACK", "뒤로가기"), BACK);
        button(g, UiCommandLabels.text("DIPLOMACY_SEND", "실행"), SEND);
        if (at(mx, my, IDEOLOGY)) Tooltips.drawSourceScrollable(g, TooltipDelay.visible(boost.tooltip()), mx, my, g.guiWidth(), g.guiHeight(), 0);
    }
    private static void button(GuiGraphicsExtractor g, String text, int[] at) {
        frame.tile(g, "agency/operations/gfx_button_123x34/frame_0", at[0], at[1], at[2], BUTTON, 30, 0);
        UiText.marqueeCell(g, dev.hoi.client.ui.UiNativeFont.VCR02_14.font(), Tooltips.officerText(text), frame.x(at[0] + 4), frame.y(at[1]), frame.size(at[2] - 8), frame.size(BUTTON), 0xFFFFFFFF, true, 0);
    }
    public static boolean click(MouseButtonEvent event) {
        double x = event.x(), y = event.y();
        if (!covers(x, y)) return false;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || sending) return true;
        if (at(x, y, BACK)) {
            AudioUiSounds.play("ui.close");
            boost = null;
        } else if (at(x, y, SEND)) {
            AudioUiSounds.play("ui.air.filter");
            sending = true;
        } else if (at(x, y, IDEOLOGY)) AudioUiSounds.play("ui.click");
        else {
            moving = true;
            grabX = x - left;
            grabY = y - top;
        }
        return true;
    }
    public static boolean drag(MouseButtonEvent event) {
        if (!moving || !visible()) return false;
        left = (float)(event.x() - grabX);
        top = (float)(event.y() - grabY);
        return true;
    }
    public static boolean release() {
        boolean held = moving;
        moving = false;
        return held;
    }
}
