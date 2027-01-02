package dev.hoi.client.screen.diplomacy;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryView;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import static com.mojang.blaze3d.platform.InputConstants.*;

class DiplomacyConfirmation extends Screen implements InputSidebarMovement.InputMovementScreen, HudVisibility.HudWindow {
    record Layout(String picture, int height, int above, int strip, int footer) {}
    final DiplomacyCountryScreen parent;
    final CountryView.Action action;
    final UiDiplomacyAssets assets = new UiDiplomacyAssets();
    private final Layout layout;
    private Map<String, String> labels = Map.of();
    private int left, top, offsetX, offsetY;
    private double dragX, dragY;
    private boolean dragging, moving;
    int scroll;
    double scale;
    UiMenuStyle.Frame frame;
    DiplomacyConfirmation(DiplomacyCountryScreen parent, CountryView.Action action) { this(parent, action, layout(action.id())); }
    DiplomacyConfirmation(DiplomacyCountryScreen parent, CountryView.Action action, Layout layout) {
        super(net.minecraft.client.Minecraft.getInstance(), dev.hoi.client.ui.UiNativeFont.VCR02_14.font(), Component.literal(action.name()));
        this.parent = parent;
        this.action = action;
        this.layout = layout;
    }
    private static Layout layout(String id) {
        String key = id.split(":", 2)[0].replaceFirst("^(return|revoke|offer|stop|cancel)_", "");
        return switch (key) {
            case "access", "docking", "air_access" -> new Layout("military_access", 315, 157, 194, 60);
            case "peace", "pact", "improve", "leave_faction", "embargo" -> new Layout(key, 315, 157, 194, 60);
            case "invite_faction" -> new Layout("faction", 400, 157, 304, 48);
            case "declare" -> new Layout(key, 532, 266, 0, 57);
            case "justify" -> new Layout(key, 532, 266, 0, 60);
            case "guarantee" -> new Layout(key, 360, 157, 0, 60);
            default -> new Layout("background", 315, 157, 194, 60);
        };
    }
    static Map<String, String> labels(Minecraft minecraft) {
        var resource = minecraft.getResourceManager().getResource(Identifier.parse("hoi:ui/diplomacy_labels.json"));
        if (resource.isEmpty()) return Map.of();
        try (var reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            Map<String, String> source = new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType());
            return source == null ? Map.of() : Map.copyOf(source);
        } catch (IOException | RuntimeException invalid) { return Map.of(); }
    }
    static boolean answered(CountryView.Action action) { return action.declined() || action.human() || !action.prediction().isEmpty(); }
    static int answer(CountryView.Action action) { return action.human() ? 2 : action.declined() ? 0 : 1; }
    String selected() { return action.id(); }
    String cancelLabel() { return "DIPLOMACY_CANCEL"; }
    boolean canSend() { return true; }
    void send() {
        if (!canSend()) return;
        DialogCoordinator.setContent(parent);
        parent.send(action, selected());
    }
    int s(int value) { return (int)Math.round(value * scale); }
    int x(int value) { return left + s(value); }
    int y(int value) { return top + s(value); }
    private String label(String key) { return labels.getOrDefault(key, key); }
    @Override public void onClose() { DialogCoordinator.setContent(parent); }
    @Override protected void init() {
        labels = labels(minecraft);
        int toolbar = HudMenuBar.height(width);
        scale = Math.max(.1, Math.min(.5, Math.min((width - 12) / 527.0, (height - toolbar - 12) / (double)layout.height())));
        int centerX = (width - s(527)) / 2, bottom = Math.max(toolbar + 4, height - s(layout.height()) - 4);
        int centerY = Math.clamp(height / 2 - s(layout.above()), toolbar + 4, bottom);
        left = Math.clamp(centerX + offsetX, 4, Math.max(4, width - s(527) - 4));
        top = Math.clamp(centerY + offsetY, toolbar + 4, bottom);
        offsetX = left - centerX;
        offsetY = top - centerY;
        frame = new UiMenuStyle.Frame(left, top, (float)scale);
        if (parent != null) parent.init(width, height);
        button(label(cancelLabel()), "diplomacy/dialog/footer_button/frame_0", x(70), y(layout.height() - layout.footer()), s(123), s(36), "ui.close", this::onClose);
        button(label("DIPLOMACY_SEND"), "diplomacy/dialog/footer_button/frame_0", x(350), y(layout.height() - layout.footer()), s(123), s(36), "ui.air.filter", this::send).active = canSend();
        for (int row = 0; row < goals().size(); row++)
            button(goals().get(row).value(), "commander/log/filter/frame_" + (row == 0 ? 1 : 0), x(goalX()), y(goalY(row)), s(202), s(29), "ui.click", () -> {});
    }
    private boolean declaring() { return layout.picture().equals("declare"); }
    private List<CountryView.Item> goals() { return action.question() == null ? List.of() : action.question().goals(); }
    private List<CountryView.Item> countries() { return action.question() == null ? List.of() : action.question().countries(); }
    private int goalX() { return declaring() ? 37 : 33; }
    private int goalY(int row) { return declaring() ? 144 + row * 30 : 237 + row * 35; }
    private int flagX(int index) { return declaring() ? 30 + index % 4 * 50 : 39 + index % 8 * 60; }
    private int flagY(int index) { return declaring() ? 353 + index / 4 * 37 - scroll : 206 + index / 8 * 30; }
    int maximumScroll() { return declaring() ? Math.max(0, 1 + (countries().size() + 3) / 4 * 37 - 109) : 0; }
    int pitch() { return 37; }
    UiScrollBar bar() { return bar(244, 340, 465, 109); }
    UiScrollBar bar(int px, int from, int to, int visible) { return new UiScrollBar(x(px), y(from), y(to), s(visible), s(visible) + s(maximumScroll())); }
    boolean overList(double mx, double my) { return over(mx, my, 21, 340, 246, 125); }
    boolean over(double mx, double my, int px, int py, int width, int height) { return mx >= x(px) && mx < x(px + width) && my >= y(py) && my < y(py + height); }
    private void scroll(double value) {
        scroll = Math.clamp(Math.round(value), 0, maximumScroll());
        rebuildWidgets();
    }
    TargetButton button(String text, String texture, int x, int y, int width, int height, String sound, Runnable action) {
        return addRenderableWidget(new TargetButton(text, texture, x, y, Math.max(1, width), Math.max(1, height), sound, action));
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == KEY_ESCAPE) { AudioUiSounds.play("ui.close"); onClose(); return true; }
        if (event.key() == KEY_RETURN || event.key() == KEY_NUMPADENTER) { if (canSend()) { AudioUiSounds.play("ui.air.filter"); send(); } return true; }
        return super.keyPressed(event);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != MOUSE_BUTTON_LEFT) return true;
        if (bar().contains(event.x(), event.y())) {
            dragging = !bar().arrow(event.y());
            scroll(dragging ? bar().offset(event.y()) / scale : scroll + (event.y() < bar().top() + 8 ? -pitch() : pitch()));
        } else if (over(event.x(), event.y(), 8, 8, 511, 59)) {
            moving = true;
            dragX = event.x();
            dragY = event.y();
        } else super.mouseClicked(event, twice);
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging && !moving || event.button() != MOUSE_BUTTON_LEFT) return super.mouseDragged(event, dx, dy);
        if (dragging) scroll(bar().offset(event.y()) / scale);
        else {
            offsetX += (int)Math.round(event.x() - dragX);
            offsetY += (int)Math.round(event.y() - dragY);
            dragX = event.x();
            dragY = event.y();
            rebuildWidgets();
        }
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        moving = false;
        return super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (maximumScroll() > 0 && overList(mx, my)) scroll(scroll - vertical * pitch());
        return true;
    }
    @Override public Screen backdrop() { return parent; }
    @Override public boolean covers(double x, double y) { return x >= left && x < left + s(527) && y >= top && y < top + s(layout.height()); }
    @Override public boolean allowsMovement() { return false; }
    @Override public int unitHudLeft() { return parent == null ? 0 : parent.unitHudLeft(); }
    @Override public void removed() { assets.close(); InputSidebarMovement.release(minecraft); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    UiNativeFont title() { return UiNativeFont.VCR02_14; }
    UiNativeFont caption() { return UiNativeFont.VCR02_14; }
    static float[] lineTops(Font font, List<FormattedCharSequence> lines, double height) {
        float line = UiNativeFont.line(font);
        long blanks = lines.stream().filter(text -> font.width(text) == 0).count();
        double blank = blanks == 0 ? 0 : Math.floor(Math.clamp((height - (lines.size() - blanks) * line) / blanks, 4, line));
        var tops = new float[lines.size() + 1];
        for (int index = 0; index < lines.size(); index++) tops[index + 1] = tops[index] + (font.width(lines.get(index)) == 0 ? (float)blank : line);
        return tops;
    }
    void paragraph(GuiGraphicsExtractor g, double x, double center, double width, int align, boolean downward) {
        var lines = Tooltips.sourceLines(font, action.confirmation().replace("§T", "§W"), frame.len(width) + 24);
        UiText.middleRows(g, font, lines, frame.x(x), frame.y(center) + (downward ? (lines.size() - 1) * UiNativeFont.line(font) / 2 : 0), frame.size(width), 0xFFFFFFFF, align);
    }
    void reply(GuiGraphicsExtractor g) {
        frame.art(g, "diplomacy/dialog/response", 30, layout.strip());
        if (!answered(action)) return;
        UiText.marqueeCell(g, font, Tooltips.officerText(action.prediction().split("\n", 2)[0]), frame.x(117), frame.y(layout.strip() + 1), frame.size(315), frame.size(37), 0xFFFFFFFF, true, 0);
        frame.art(g, "diplomacy/dialog/accept/frame_" + answer(action), 432, layout.strip() + 9);
    }
    private void line(GuiGraphicsExtractor g, String text, int px, double center, int width, int align) {
        var shown = Tooltips.officerText(text);
        UiText.marquee(g, font, shown, frame.x(px), UiText.centeredY(font, shown.getVisualOrderText(), frame.y(center) - font.lineHeight / 2f, font.lineHeight, 1), frame.size(width), 1, 0xFFFFFFFF, true, align);
    }
    private void goal(GuiGraphicsExtractor g, int px, double center, int width) {
        line(g, goals().isEmpty() ? label("DIPLOMACY_NO_WARGOAL") : goals().getFirst().value(), px, center, width, 0);
    }
    private void tension(GuiGraphicsExtractor g, int px, int py) {
        if (action.question().tension() == null) return;
        frame.art(g, "commander/commands/generic_w_box/frame_0", px, py);
        frame.art(g, "hud/world_tension", px + 3, py + 1);
        line(g, action.question().tension().value(), px + 43, py + 13.5, 55, 0);
    }
    private void flags(GuiGraphicsExtractor g, int px, int py, int width, int height, int margin) {
        frame.tile(g, "agency/operations/gfx_tiled_paper_bg2/frame_0", px, py, width, height, 64, UiMenuStyle.TILE);
        g.enableScissor(x(px), y(py + margin), x(px + width), y(py + height - margin));
        for (int index = 0; index < countries().size(); index++) {
            CountryFlags.draw(g, HudMenuBar.flagTexture(countries().get(index).value()), "small2", frame.x(flagX(index) + 3), frame.y(flagY(index) + 2), frame.size(41), frame.size(26));
            frame.art(g, "map_detail/flag_frame_thin", flagX(index), flagY(index));
        }
        g.disableScissor();
    }
    void content(GuiGraphicsExtractor g, int mx, int my) {
        boolean asked = action.question() != null;
        switch (layout.picture()) {
            case "declare" -> {
                paragraph(g, 20, 99.5, 372, 0, false);
                if (!asked) return;
                tension(g, 400, 86);
                frame.tile(g, "decision/ui/list_frame", 18, 125, 250, 200, 64, UiMenuStyle.TILE);
                goal(g, 275, 141.5, 230);
                flags(g, 21, 340, 246, 125, 8);
                line(g, label("POTENTIAL_ENEMIES"), 32, 328.5, 220, 0);
                bar().draw(g, s(scroll));
            }
            case "justify" -> {
                paragraph(g, 18, asked ? 164 : 173.5, 489, 0, false);
                if (!asked) return;
                goal(g, 30, 108, 470);
                frame.art(g, "diplomacy/dialog/wargoal_modifiers", 153, 188);
                tension(g, 213, 186);
                frame.tile(g, "decision/ui/list_frame", 15, 220, 250, 240, 64, UiMenuStyle.TILE);
            }
            case "guarantee" -> {
                paragraph(g, 31, 97.5, 470, -1, true);
                if (!asked) return;
                line(g, label("ACTIVE_THREATS"), 40, 185.5, 270, -1);
                flags(g, 29, 197, 470, 95, 0);
            }
            default -> {
                paragraph(g, 31, 107.5, 470, 0, true);
                if (answered(action)) reply(g);
            }
        }
    }
    void tooltip(GuiGraphicsExtractor g, int mx, int my) {
        if (layout.strip() > 0 && !action.prediction().isEmpty() && mx >= x(117) && mx < x(456) && my >= y(layout.strip()) && my < y(layout.strip() + 38))
            Tooltips.drawExact(g, action.prediction(), mx, my);
        if (action.question() == null) return;
        if (layout.picture().equals("justify")) {
            if (over(mx, my, 153, 188, 40, 25)) Tooltips.drawExact(g, action.question().modifiers(), mx, my);
            if (action.question().tension() != null && over(mx, my, 213, 186, 102, 27)) Tooltips.drawExact(g, action.question().tension().detail(), mx, my);
        }
        for (int row = 0; row < goals().size(); row++)
            if (over(mx, my, goalX(), goalY(row), 202, 29)) Tooltips.drawExact(g, goals().get(row).detail(), mx, my);
        for (int index = 0; index < countries().size(); index++)
            if (over(mx, my, flagX(index), flagY(index), 47, 32) && (declaring() ? over(mx, my, 21, 348, 223, 109) : over(mx, my, 29, 197, 470, 95)))
                Tooltips.drawExact(g, countries().get(index).detail(), mx, my);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        assets.beginFrame();
        HudVisibility.behind(g, this, mx, my, delta);
        frame.art(g, "diplomacy/dialog/" + layout.picture(), 0, 0);
        UiText.marqueeCell(g, title().font(), Tooltips.officerText(action.name()), frame.x(117), frame.y(21), frame.size(294), frame.size(43), 0xFFFFFFFF, true, 0);
        content(g, mx, my);
        for (var child : children()) if (child instanceof Renderable widget) widget.extractRenderState(g, mx, my, delta);
        tooltip(g, mx, my);
    }
    final class TargetButton extends Button {
        final String texture;
        private final String sound;
        TargetButton(String text, String texture, int x, int y, int width, int height, String sound, Runnable action) {
            super(x, y, width, height, Component.literal(text), button -> action.run(), DEFAULT_NARRATION);
            this.texture = texture;
            this.sound = sound;
        }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play(sound); }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            if (texture.isEmpty()) return;
            var state = !active ? UiDiplomacyAssets.State.DISABLED : Tooltips.contains(this, mx, my) ? UiDiplomacyAssets.State.OVER : UiDiplomacyAssets.State.UP;
            assets.button(g, texture + ":" + getMessage().getString(), texture, getX(), getY(), getWidth(), getHeight(), UiDiplomacyAssets.Effect.BUTTON_STATE, state);
            UiText.centeredSingleLine(g, caption().font(), Tooltips.officerText(getMessage().getString()), getX() + 1, getY(), getWidth() - 2, getHeight(), 0xFFFFFFFF);
        }
    }
}
