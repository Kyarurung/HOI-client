package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.commander.CommanderHudPayloads.Member;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;

public abstract class CommanderForceWindow {
    static final String ART = "commander/commands/";
    private static CommanderForceWindow window;
    final String force;
    UiMenuStyle.Frame frame;
    boolean sliding;
    private final int width, closeX, closeY;
    private float left = Float.NaN, top;
    private boolean moving;
    private double grabX, grabY;
    CommanderForceWindow(Member member, int width, int closeX, int closeY) {
        force = member.id();
        this.width = width;
        this.closeX = closeX;
        this.closeY = closeY;
    }
    abstract int height();
    abstract void paint(GuiGraphicsExtractor g, Font font, Member member);
    abstract String tooltip(double x, double y, Member member);
    abstract boolean press(double x, double y, Member member);
    boolean ready() { return true; }
    boolean finished(Member member) { return member == null; }
    boolean contains(double x, double y) { return at(x, y, 0, 0, width, height()); }
    void slide(double y) {}
    void wheel(double vertical) {}
    public static void register() { HudVisibility.register("hoi:force_window", CommanderForceWindow::covers, CommanderForceWindow::draw); }
    static CommanderForceWindow window() { return window; }
    static void show(CommanderForceWindow next) { window = next; }
    static void reset() { window = null; }
    static boolean closeWindow() {
        if (shown() == null) return false;
        window = null;
        return true;
    }
    private static CommanderForceWindow shown() {
        var client = Minecraft.getInstance();
        return window == null || CommanderHud.view() == null || client.level == null || client.gui.hud.isHidden() || AgencyHud.active() || !HudVisibility.world() || !window.ready() ? null : window;
    }
    public static boolean covers(double x, double y) {
        var open = shown();
        return open != null && open.frame != null && open.contains(x, y);
    }
    public static void draw(GuiGraphicsExtractor g, int mx, int my) {
        var open = window;
        if (open == null) return;
        var member = open.member();
        if (open.finished(member)) {
            window = null;
            return;
        }
        if (shown() == null) return;
        open.layout();
        open.paint(g, dev.hoi.client.ui.UiNativeFont.VCR02_14.font(), member);
        String tip = open.tooltip(mx, my, member);
        if (tip.isEmpty() && open.at(mx, my, open.closeX, open.closeY, 31, 31)) tip = text("CLOSE");
        if (!tip.isEmpty()) CommanderHud.drawTooltip(g, mx, my, TooltipDelay.visible(tip));
    }
    public static boolean click(MouseButtonEvent event) {
        double x = event.x(), y = event.y();
        if (!covers(x, y)) return false;
        var open = window;
        var member = open.member();
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || member == null || open.press(x, y, member)) return true;
        if (open.at(x, y, open.closeX, open.closeY, 31, 31)) {
            AudioUiSounds.play("ui.close");
            window = null;
            return true;
        }
        open.moving = true;
        open.grabX = x - open.left;
        open.grabY = y - open.top;
        return true;
    }
    public static boolean drag(MouseButtonEvent event) {
        var open = shown();
        if (open == null || !open.moving && !open.sliding) return false;
        if (open.sliding) open.slide(event.y());
        else {
            open.left = (float)(event.x() - open.grabX);
            open.top = (float)(event.y() - open.grabY);
        }
        return true;
    }
    public static boolean release() {
        if (window == null) return false;
        boolean held = window.moving || window.sliding;
        window.moving = window.sliding = false;
        return held;
    }
    public static boolean scroll(double x, double y, double vertical) {
        if (!covers(x, y)) return false;
        window.wheel(vertical);
        return true;
    }
    private Member member() {
        var view = CommanderHud.view();
        return view == null ? null : view.cards().stream().filter(card -> card.panel() != null).flatMap(card -> card.panel().members().stream())
                .filter(member -> member.id().equals(force)).findFirst().orElse(null);
    }
    private void layout() {
        var screen = Minecraft.getInstance().getWindow();
        int wide = screen.getGuiScaledWidth(), high = screen.getGuiScaledHeight(), menu = HudMenuBar.height(wide);
        float scale = Math.min(CommanderLayout.units(wide, high).scale() * .5f, Math.min((wide - 8f) / width, (high - menu - 8f) / height()));
        if (Float.isNaN(left)) {
            left = (wide - width * scale) / 2;
            top = (high - height() * scale) / 2;
        }
        left = Math.clamp(left, 0, Math.max(0, wide - width * scale));
        top = Math.clamp(top, menu, Math.max(menu, high - height() * scale));
        frame = new UiMenuStyle.Frame(left, top, scale);
    }
    final boolean at(double x, double y, double px, double py, double pw, double ph) {
        return x >= frame.x(px) && x < frame.x(px + pw) && y >= frame.y(py) && y < frame.y(py + ph);
    }
    final void art(GuiGraphicsExtractor g, String name, double px, double py) { frame.art(g, ART + name + "/frame_0", px, py); }
    final void ship(GuiGraphicsExtractor g, String type, double px, double middle) {
        String icon = ART + "navalcombat_ship_icon_" + type + "/frame_1";
        frame.art(g, icon, px, middle - UiAssets.imageSize(icon)[1] / 2.0);
    }
    static String text(String key) { return UiCommandLabels.text(key, ""); }
}
