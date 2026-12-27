package dev.hoi.client.screen.diplomacy;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryView;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class DiplomacyTargets extends Screen implements InputSidebarMovement.InputMovementScreen, HudVisibility.HudWindow {
    private final DiplomacyCountryScreen parent;
    private final CountryView.Action action;
    private final List<CountryView.Action> targets;
    private final boolean war;
    private final UiDiplomacyAssets assets = new UiDiplomacyAssets();
    private Map<String, String> labels = Map.of();
    private final List<String> chosen = new ArrayList<>();
    private int left, top, scroll;
    private double scale;
    private boolean dragging;
    DiplomacyTargets(DiplomacyCountryScreen parent, CountryView.Action action, List<CountryView.Action> targets) {
        super(Component.literal(action.name()));
        this.parent = parent;
        this.action = action;
        this.targets = List.copyOf(targets);
        war = action.id().equals("join");
    }
    static Map<String, String> labels(Minecraft minecraft) {
        var resource = minecraft.getResourceManager().getResource(Identifier.parse("hoi:ui/diplomacy_labels.json"));
        if (resource.isEmpty()) return Map.of();
        try (var reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            Map<String, String> source = new Gson().fromJson(reader, new TypeToken<Map<String, String>>() {}.getType());
            return source == null ? Map.of() : Map.copyOf(source);
        } catch (IOException | RuntimeException invalid) { return Map.of(); }
    }
    String selected() {
        return chosen.isEmpty() ? "" : action.id() + ":" + String.join(",", chosen.stream().map(id -> id.substring(action.id().length() + 1)).toList());
    }
    private int windowHeight() { return war ? 360 : 532; }
    private int listX() { return war ? 41 : 35; }
    private int listTop() { return war ? 140 : 168; }
    private int listBottom() { return war ? 250 : 450; }
    private int pitch() { return war ? 29 : 35; }
    private int rowWidth() { return war ? 428 : 202; }
    private int maximumScroll() { return Math.max(0, targets.size() * pitch() - (listBottom() - listTop())); }
    private int boxTop() { return war ? 130 : 155; }
    private UiScrollBar bar() {
        return new UiScrollBar(x(war ? 468 : 244), y(boxTop()), y(war ? 250 : 465), s(listBottom() - listTop()), s(listBottom() - listTop()) + s(maximumScroll()));
    }
    private int s(int value) { return (int)Math.round(value * scale); }
    private int x(int value) { return left + s(value); }
    private int y(int value) { return top + s(value); }
    private String label(String key) { return labels.getOrDefault(key, key); }
    private boolean canSend() { return !chosen.isEmpty() && chosen.stream().allMatch(id -> targets.stream().anyMatch(target -> target.id().equals(id) && target.enabled())); }
    void select(String id) {
        if (targets.stream().anyMatch(target -> target.id().equals(id) && target.enabled())) {
            int index = chosen.indexOf(id);
            if (war) { chosen.clear(); chosen.add(id); }
            else if (index < 0) chosen.add(id);
            else { chosen.set(index, chosen.getLast()); chosen.removeLast(); }
        }
        rebuildWidgets();
    }
    void send() {
        if (!canSend()) return;
        DialogCoordinator.setContent(parent);
        parent.sendTarget(action, selected());
    }
    @Override public void onClose() { DialogCoordinator.setContent(parent); }
    @Override protected void init() {
        labels = labels(minecraft);
        int toolbar = HudMenuBar.height(width);
        scale = Math.max(.1, Math.min(.5, Math.min((width - 12) / 527.0, (height - toolbar - 12) / (double)windowHeight())));
        left = (width - s(527)) / 2;
        top = Math.max(toolbar + 4, (height - s(windowHeight())) / 2);
        if (parent != null) parent.init(width, height);
        scroll = Math.clamp(scroll, 0, maximumScroll());
        for (var target : targets) {
            int rowY = listTop() + targets.indexOf(target) * pitch() - scroll;
            int hitTop = Math.max(listTop(), rowY), hitBottom = Math.min(listBottom(), rowY + 29);
            if (hitBottom <= hitTop) continue;
            var row = button(target.name(), "", x(listX()), y(hitTop), s(rowWidth()), s(hitBottom - hitTop), "ui.click", () -> select(target.id()));
            row.active = target.enabled();
        }
        button(label("DIPLOMACY_CANCEL"), "diplomacy/dialog/footer_button/frame_0", x(70), y(windowHeight() - 60), s(123), s(36), "ui.close", this::onClose);
        button(label("DIPLOMACY_SEND"), "diplomacy/dialog/footer_button/frame_0", x(350), y(windowHeight() - 60), s(123), s(36), "ui.air.filter", this::send).active = canSend();
    }
    private TargetButton button(String text, String texture, int x, int y, int width, int height, String sound, Runnable action) {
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
            if (bar().arrow(event.y())) scroll = Math.clamp(scroll + (event.y() < y(boxTop()) + 8 ? -pitch() : pitch()), 0, maximumScroll());
            else { dragging = true; scroll = Math.clamp((int)Math.round(bar().offset(event.y()) / scale), 0, maximumScroll()); }
            rebuildWidgets();
            return true;
        }
        super.mouseClicked(event, twice);
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging || event.button() != MOUSE_BUTTON_LEFT) return super.mouseDragged(event, dx, dy);
        scroll = Math.clamp((int)Math.round(bar().offset(event.y()) / scale), 0, maximumScroll());
        rebuildWidgets();
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (mx >= x(listX()) && mx < x(listX() + rowWidth()) && my >= y(listTop()) && my < y(listBottom())) {
            scroll = Math.clamp(scroll - (int)Math.round(vertical * pitch()), 0, maximumScroll());
            rebuildWidgets();
        }
        return true;
    }
    @Override public Screen backdrop() { return parent; }
    @Override public boolean covers(double x, double y) { return x >= left && x < left + s(527) && y >= top && y < top + s(windowHeight()); }
    @Override public boolean allowsMovement() { return false; }
    @Override public int unitHudLeft() { return parent == null ? 0 : parent.unitHudLeft(); }
    @Override public void removed() { assets.close(); InputSidebarMovement.release(minecraft); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    private void paragraph(GuiGraphicsExtractor g, String text, int x, int y, int width, int height) {
        float naturalScale = Math.min(1f, (float)(18 * scale / font.lineHeight));
        var lines = Tooltips.sourceLines(font, text.replace("§T", "§W"), Math.max(1, (int)(width / naturalScale)));
        if (lines.isEmpty()) return;
        float fitted = Math.min(naturalScale, height / (float)Math.max(1, lines.size() * (font.lineHeight + 1)));
        float used = lines.size() * (font.lineHeight + 1) * fitted;
        g.pose().pushMatrix();
        g.pose().translate(x, y + Math.max(0, (height - used) / 2));
        g.pose().scale(fitted);
        for (int index = 0; index < lines.size(); index++) g.text(font, lines.get(index), Math.round((width / fitted - font.width(lines.get(index))) / 2), index * (font.lineHeight + 1), 0xFFFFFFFF);
        g.pose().popMatrix();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        assets.beginFrame();
        HudVisibility.behind(g, this, mx, my, delta);
        UiAssets.draw(g, war ? "diplomacy/dialog/join_allies" : "diplomacy/dialog/state_control", left, top, s(527), s(windowHeight()));
        UiText.centeredSingleLine(g, font, Tooltips.officerText(action.name(), true), x(0), y(30), s(527), s(20), 0xFFFFFFFF);
        if (war) {
            assets.tile(g, "agency/operations/gfx_tiled_paper_bg2/frame_0", x(35), y(130), s(456), s(120), 64, 64, scale);
            paragraph(g, action.confirmation(), x(20), y(88), s(490), s(40));
            UiAssets.draw(g, "diplomacy/dialog/response", x(30), y(254), s(449), s(40));
            if (!action.prediction().isEmpty()) UiText.centeredSingleLine(g, font, Tooltips.officerText(action.prediction()), x(117), y(261), s(315), s(26), 0xFFFFFFFF);
            if (action.declined() || action.human()) UiAssets.draw(g, "diplomacy/dialog/accept/frame_" + (action.human() ? 2 : 0), x(432), y(265), s(24), s(21));
        } else {
            UiAssets.draw(g, "diplomacy/dialog/cancel_background", x(13), y(95), s(503), s(48));
            paragraph(g, action.confirmation(), x(40), y(95), s(470), s(48));
            assets.tile(g, "diplomacy/dialog/panel_border", x(17), y(155), s(250), s(310), 64, 64, scale);
        }
        g.enableScissor(x(listX()), y(listTop()), x(listX() + rowWidth()), y(listBottom()));
        for (int index = 0; index < targets.size(); index++) {
            var target = targets.get(index);
            int rowY = listTop() + index * pitch() - scroll;
            if (rowY + 29 <= listTop() || rowY >= listBottom()) continue;
            boolean hovered = target.enabled() && mx >= x(listX()) && mx < x(listX() + rowWidth()) && my >= y(Math.max(listTop(), rowY)) && my < y(Math.min(listBottom(), rowY + 29));
            int frame = war ? (chosen.contains(target.id()) || hovered ? 1 : 0) : chosen.contains(target.id()) ? 2 : hovered ? 1 : 0;
            UiAssets.draw(g, "diplomacy/dialog/" + (war ? "war_entry" : "state_entry") + "/frame_" + frame, x(listX()), y(rowY), s(rowWidth()), s(29));
            UiText.centeredSingleLine(g, font, Tooltips.officerText(target.name()), war ? x(listX() + 15) : x(listX()), y(rowY + (war ? 3 : 5)), s(war ? 400 : 200), s(20), 0xFFFFFFFF);
        }
        g.disableScissor();
        if (maximumScroll() > 0) bar().draw(g, s(scroll));
        for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable widget) widget.extractRenderState(g, mx, my, delta);
        for (var child : children()) if (child instanceof TargetButton row && row.texture.isEmpty() && Tooltips.contains(row, mx, my))
            targets.stream().filter(target -> target.name().equals(row.getMessage().getString()) && !target.detail().isEmpty()).findFirst().ifPresent(target -> Tooltips.drawExact(g, font, target.detail(), mx, my));
    }
    private final class TargetButton extends Button {
        private final String texture, sound;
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
            UiText.centeredSingleLine(g, font, Tooltips.officerText(getMessage().getString()), getX() + 1, getY(), getWidth() - 2, getHeight(), 0xFFFFFFFF);
        }
    }
}
