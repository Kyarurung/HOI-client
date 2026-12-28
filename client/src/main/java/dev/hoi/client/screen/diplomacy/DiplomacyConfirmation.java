package dev.hoi.client.screen.diplomacy;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryView;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import static com.mojang.blaze3d.platform.InputConstants.*;

class DiplomacyConfirmation extends Screen implements InputSidebarMovement.InputMovementScreen, HudVisibility.HudWindow {
    record Layout(String picture, int height, int above, int strip, int footer) {}
    final DiplomacyCountryScreen parent;
    final CountryView.Action action;
    final UiDiplomacyAssets assets = new UiDiplomacyAssets();
    private final Layout layout;
    private Map<String, String> labels = Map.of();
    private int left, top;
    double scale;
    UiMenuStyle.Frame frame;
    DiplomacyConfirmation(DiplomacyCountryScreen parent, CountryView.Action action) { this(parent, action, layout(action.id())); }
    DiplomacyConfirmation(DiplomacyCountryScreen parent, CountryView.Action action, Layout layout) {
        super(Component.literal(action.name()));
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
        left = (width - s(527)) / 2;
        top = Math.max(toolbar + 4, Math.min(height / 2 - s(layout.above()), height - s(layout.height()) - 4));
        frame = new UiMenuStyle.Frame(left, top, (float)scale);
        if (parent != null) parent.init(width, height);
        button(label("DIPLOMACY_CANCEL"), "diplomacy/dialog/footer_button/frame_0", x(70), y(layout.height() - layout.footer()), s(123), s(36), "ui.close", this::onClose);
        button(label("DIPLOMACY_SEND"), "diplomacy/dialog/footer_button/frame_0", x(350), y(layout.height() - layout.footer()), s(123), s(36), "ui.air.filter", this::send).active = canSend();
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
        if (event.button() == MOUSE_BUTTON_LEFT) super.mouseClicked(event, twice);
        return true;
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) { return true; }
    @Override public Screen backdrop() { return parent; }
    @Override public boolean covers(double x, double y) { return x >= left && x < left + s(527) && y >= top && y < top + s(layout.height()); }
    @Override public boolean allowsMovement() { return false; }
    @Override public int unitHudLeft() { return parent == null ? 0 : parent.unitHudLeft(); }
    @Override public void removed() { assets.close(); InputSidebarMovement.release(minecraft); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    void paragraph(GuiGraphicsExtractor g, double x, double center, double width, int align, boolean downward) {
        String text = action.confirmation().isEmpty() ? TooltipDelay.summary(action.detail()) : action.confirmation();
        var lines = Tooltips.sourceLines(font, text.replace("§T", "§W"), Math.max(1, frame.len(width)));
        float first = frame.y(center) - font.lineHeight / 2f - (downward ? 0 : (lines.size() - 1) * 5);
        for (int index = 0; index < lines.size(); index++)
            UiText.marquee(g, font, lines.get(index), frame.x(x), first + index * 10, frame.size(width), 1, 0xFFFFFFFF, true, align);
    }
    void reply(GuiGraphicsExtractor g) {
        frame.art(g, "diplomacy/dialog/response", 30, layout.strip());
        if (!answered(action)) return;
        UiText.marqueeCell(g, font, Tooltips.officerText(action.prediction().split("\n", 2)[0]), frame.x(117), frame.y(layout.strip() + 1), frame.size(315), frame.size(37), 0xFFFFFFFF, true, 0);
        frame.art(g, "diplomacy/dialog/accept/frame_" + answer(action), 432, layout.strip() + 9);
    }
    void content(GuiGraphicsExtractor g, int mx, int my) {
        switch (layout.picture()) {
            case "declare" -> paragraph(g, 20, 103.5, 372, 0, false);
            case "justify" -> paragraph(g, 22, 173, 480, 0, false);
            case "guarantee" -> paragraph(g, 31, 97.5, 470, -1, true);
            default -> {
                paragraph(g, 31, 107.5, 470, 0, true);
                if (answered(action)) reply(g);
            }
        }
    }
    void tooltip(GuiGraphicsExtractor g, int mx, int my) {
        if (layout.strip() > 0 && !action.prediction().isEmpty() && mx >= x(117) && mx < x(456) && my >= y(layout.strip()) && my < y(layout.strip() + 38))
            Tooltips.drawExact(g, font, action.prediction(), mx, my);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        assets.beginFrame();
        HudVisibility.behind(g, this, mx, my, delta);
        frame.art(g, "diplomacy/dialog/" + layout.picture(), 0, 0);
        UiText.marqueeCell(g, font, Tooltips.officerText(action.name(), true), frame.x(117), frame.y(21), frame.size(294), frame.size(43), 0xFFFFFFFF, true, 0);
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
            UiText.centeredSingleLine(g, font, Tooltips.officerText(getMessage().getString()), getX() + 1, getY(), getWidth() - 2, getHeight(), 0xFFFFFFFF);
        }
    }
}
