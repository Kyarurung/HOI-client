package dev.hoi.client.screen.dialog;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.DialogView;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class DialogPeacePopup extends DialogScreen {
    private static final int WIDTH = 564, HEIGHT = 300;
    private final UiDiplomacyAssets assets = new UiDiplomacyAssets();
    private int left, top, offsetX, offsetY;
    private double scale, dragX, dragY;
    private boolean pending, dragging;
    public DialogPeacePopup(DialogView view, BiConsumer<DialogView, String> send) { super(view, send); }
    public static boolean matches(DialogView view) { return view.peacePopup(); }
    private int s(double value) { return (int)Math.round(value * scale); }
    private int x(double value) { return left + s(value); }
    private int y(double value) { return top + s(value); }
    @Override public int panelLeft() { return left; }
    @Override public int panelTop() { return top; }
    @Override public int panelWidth() { return s(WIDTH); }
    @Override public int panelHeight() { return s(HEIGHT); }
    @Override public void update(DialogView next) {
        if (next.token().equals(view().token()) && next.revision() > view().revision()) pending = false;
        super.update(next);
    }
    @Override protected void init() {
        int toolbar = HudMenuBar.height(width);
        scale = Math.max(.1, Math.min(.5, Math.min((width - 8) / (double)WIDTH, (height - toolbar - 8) / (double)HEIGHT)));
        int originX = (width - s(WIDTH)) / 2, originY = (height - s(HEIGHT)) / 2;
        left = Math.clamp(originX + offsetX, 4, Math.max(4, width - s(WIDTH) - 4));
        top = Math.clamp(originY + offsetY, toolbar + 4, Math.max(toolbar + 4, height - s(HEIGHT) - 4));
        offsetX = left - originX;
        offsetY = top - originY;
        var choice = view().choices().getFirst();
        var button = new UiMenuButton(choice.label(), x(213), y(240), s(140), s(29), () -> choose(choice.id())).background("commander/commands/sort_button_140x29/frame_0").sound("ui.confirm");
        button.active = !pending;
        addRenderableWidget(button);
    }
    @Override protected void choose(String choice) {
        if (pending || view().choices().stream().noneMatch(value -> value.id().equals(choice))) return;
        pending = true;
        for (var child : children()) if (child instanceof UiMenuButton button) button.active = false;
        AudioUiSounds.play("ui.window_close");
        super.choose(choice);
    }
    @Override public void removed() { assets.close(); }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        assets.tile(g, "commander/commands/tiled_window_thin_border2/frame_0", left, top, s(WIDTH), s(HEIGHT), 64, 64, scale);
        for (var tile : view().tiles()) {
            int flagX = tile.section().equals("flag_1") ? 20 : 440;
            CountryFlags.draw(g, tile.icon(), "medium", (float)(left + (flagX + 8) * scale), (float)(top + 24.5 * scale), (float)(82 * scale), (float)(52 * scale));
        }
        paragraph(g, view().title(), 100, 25, 340, 80);
        paragraph(g, view().body(), 50, 93, 460, 100);
        paragraph(g, view().subtitle(), 50, 189, 460, 116);
        g.nextStratum();
        for (var child : children()) if (child instanceof Renderable widget) widget.extractRenderState(g, mx, my, delta);
    }
    private void paragraph(GuiGraphicsExtractor g, String text, int boxX, int y, int boxWidth, int height) {
        int width = s(boxWidth), pitch = UiText.MIN_HEIGHT + 1;
        var lines = Tooltips.split(font, TooltipKeywordIcons.decorateLines(Tooltips.officerText(text), false), Math.max(1, (int)(width / UiText.scale(font))));
        for (int i = 0; i < lines.size() && (i + 1) * pitch <= s(height); i++)
            UiText.text(g, font, lines.get(i), x(boxX) + Math.round((width - font.width(lines.get(i)) * UiText.scale(font)) / 2), y(y) + i * pitch, UiMenuStyle.TEXT);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != MOUSE_BUTTON_LEFT) return true;
        if (super.mouseClicked(event, twice)) return true;
        dragging = true;
        dragX = event.x();
        dragY = event.y();
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != MOUSE_BUTTON_LEFT) return true;
        if (dragging) {
            offsetX += (int)Math.round(event.x() - dragX);
            offsetY += (int)Math.round(event.y() - dragY);
            dragX = event.x();
            dragY = event.y();
            rebuildWidgets();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == KEY_RETURN || event.key() == KEY_NUMPADENTER) {
            if (!pending) {
                AudioUiSounds.play("ui.confirm");
                choose(view().choices().getFirst().id());
            }
            return true;
        }
        return super.keyPressed(event);
    }
}
