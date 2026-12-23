package dev.hoi.client.screen.dialog;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiDiplomacyAssets;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.DialogView;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.FormattedCharSequence;
import static com.mojang.blaze3d.platform.InputConstants.*;

public final class DialogProposal extends DialogScreen {
    private static final int TEXT_LEFT = 132, TEXT_TOP = 90, TEXT_WIDTH = 325, TEXT_HEIGHT = 160, BAR = 12;
    private final UiDiplomacyAssets assets = new UiDiplomacyAssets();
    private int left, top, scroll, maximum, offsetX, offsetY;
    private double scale, dragX, dragY;
    private boolean pending, draggingScroll, draggingWindow;
    public DialogProposal(DialogView view, BiConsumer<DialogView, String> send) { super(view, send); }
    public static boolean matches(DialogView view) {
        return view.kind() == DialogView.Kind.DIPLOMACY && view.choices().stream().map(DialogView.Choice::id).toList().equals(List.of("reject", "accept"));
    }
    private int s(double value) { return (int)Math.round(value * scale); }
    private int x(double value) { return left + s(value); }
    private int y(double value) { return top + s(value); }
    @Override public int panelLeft() { return left; }
    @Override public int panelTop() { return top; }
    @Override public int panelWidth() { return s(584); }
    @Override public int panelHeight() { return s(325); }
    @Override public void update(DialogView next) {
        if (next.token().equals(view().token()) && next.revision() > view().revision()) pending = false;
        super.update(next);
    }
    @Override protected void init() {
        int toolbar = HudMenuBar.height(width);
        scale = Math.max(.1, Math.min(.5, Math.min((width - 8) / 584.0, (height - toolbar - 8) / 325.0)));
        int originX = width / 2 - s(225), originY = height / 2 - s(160);
        left = Math.clamp(originX + offsetX, 4, Math.max(4, width - s(584) - 4));
        top = Math.clamp(originY + offsetY, toolbar + 4, Math.max(toolbar + 4, height - s(325) - 4));
        offsetX = left - originX;
        offsetY = top - originY;
        button("reject", 77, "ui.click");
        button("accept", 386, "ui.confirm");
    }
    private void button(String id, int x, String sound) {
        var choice = view().choices().stream().filter(value -> value.id().equals(id)).findFirst().orElseThrow();
        var button = new UiMenuButton(choice.label(), x(x), y(265), s(123), s(36), () -> choose(id)).background("diplomacy/dialog/footer_button/frame_0").sound(sound);
        button.active = !pending;
        addRenderableWidget(button);
    }
    @Override protected void choose(String choice) {
        if (choice.isEmpty()) { super.choose(choice); return; }
        if (pending || view().choices().stream().noneMatch(value -> value.id().equals(choice))) return;
        pending = true;
        for (var child : children()) if (child instanceof UiMenuButton button) button.active = false;
        AudioUiSounds.play("ui.window_close");
        super.choose(choice);
    }
    @Override public void removed() { assets.close(); }
    private List<FormattedCharSequence> lines(int width) {
        return Tooltips.split(font, Tooltips.officerText(view().body()), Math.max(1, (int)(width / UiText.scale(font))));
    }
    private int pitch() { return UiText.MIN_HEIGHT + 1; }
    private int visible() { return s(TEXT_HEIGHT) / pitch() * pitch(); }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        assets.tile(g, "diplomacy/lease/popup_background", left, top, s(584), s(320), 64, 64, scale);
        UiAssets.draw(g, "diplomacy/lease/popup_header", x(0), y(8), s(584), s(87));
        UiText.centeredSingleLine(g, font, Tooltips.officerText(view().title()), x(132), y(30), s(320), s(24), UiMenuStyle.TEXT);
        side(g, 0, 20, 15, 12);
        side(g, 1, 466, 449, 445);
        var lines = lines(s(TEXT_WIDTH));
        if (lines.size() * pitch() > visible()) lines = lines(s(TEXT_WIDTH - BAR));
        maximum = Math.max(0, lines.size() * pitch() - visible());
        scroll = Math.clamp(scroll, 0, maximum);
        int textX = x(TEXT_LEFT), textY = y(TEXT_TOP), textWidth = s(maximum > 0 ? TEXT_WIDTH - BAR : TEXT_WIDTH);
        g.enableScissor(textX, textY, textX + textWidth, textY + s(TEXT_HEIGHT));
        for (int i = 0; i < lines.size(); i++) {
            int lineY = i * pitch() - scroll;
            if (lineY < 0 || lineY + UiText.MIN_HEIGHT > visible()) continue;
            UiText.text(g, font, lines.get(i), textX + Math.round((textWidth - font.width(lines.get(i)) * UiText.scale(font)) / 2), textY + lineY, UiMenuStyle.TEXT);
        }
        g.disableScissor();
        if (maximum > 0) {
            int barX = x(TEXT_LEFT + TEXT_WIDTH - BAR), size = s(BAR), bottom = textY + s(TEXT_HEIGHT);
            String path = "commander/commands/";
            assets.tile(g, path + "scroll_track/frame_0", barX, textY + size, size, bottom - textY - size * 2, 4, 4, scale);
            UiAssets.draw(g, path + "scroll_up/frame_0", barX, textY, size, size);
            UiAssets.draw(g, path + "scroll_down/frame_0", barX, bottom - size, size, size);
            UiAssets.draw(g, path + "scroll_drager/frame_0", barX, textY + size + (int)Math.round((bottom - textY - size * 3) * scroll / (double)maximum), size, size);
        }
        UiAssets.draw(g, "diplomacy/lease/popup_bottom", x(0), y(253), s(584), s(72));
        g.nextStratum();
        for (var child : children()) if (child instanceof Renderable widget) widget.extractRenderState(g, mx, my, delta);
    }
    private void side(GuiGraphicsExtractor g, int index, int flagX, int leaderX, int frameX) {
        if (view().tiles().size() <= index) return;
        var tile = view().tiles().get(index);
        CountryFlags.draw(g, "country/" + tile.name().toLowerCase(Locale.ROOT) + "/flag", "medium",
                (float)(left + (flagX + 8) * scale), (float)(top + 17.5 * scale), (float)(82 * scale), (float)(52 * scale));
        if (!UiAssets.draw(g, tile.icon(), x(leaderX), y(83), s(124.8), s(168))) UiAssets.draw(g, "politics/empty/leader", x(leaderX), y(83), s(124.8), s(168));
        UiAssets.draw(g, "diplomacy/popup/leader_frame", x(frameX), y(80), s(136), s(181));
    }
    private boolean overBar(double mx, double my) {
        return maximum > 0 && mx >= x(TEXT_LEFT + TEXT_WIDTH - BAR) && mx < x(TEXT_LEFT + TEXT_WIDTH) && my >= y(TEXT_TOP) && my < y(TEXT_TOP + TEXT_HEIGHT);
    }
    private void moveScroll(double my) {
        double position = (my - y(TEXT_TOP) - s(BAR) - s(BAR) / 2.0) / Math.max(1.0, s(TEXT_HEIGHT) - s(BAR) * 3);
        scroll = Math.clamp((int)Math.round(position * maximum / pitch()) * pitch(), 0, maximum);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.clamp(scroll - (int)(vertical * pitch() * 3), 0, maximum);
        return true;
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != MOUSE_BUTTON_LEFT) return true;
        if (overBar(event.x(), event.y())) {
            if (event.y() < y(TEXT_TOP + BAR)) scroll = Math.max(0, scroll - pitch());
            else if (event.y() >= y(TEXT_TOP + TEXT_HEIGHT - BAR)) scroll = Math.min(maximum, scroll + pitch());
            else { draggingScroll = true; moveScroll(event.y()); }
            return true;
        }
        if (super.mouseClicked(event, twice)) return true;
        draggingWindow = true;
        dragX = event.x();
        dragY = event.y();
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != MOUSE_BUTTON_LEFT) return true;
        if (draggingScroll) { moveScroll(event.y()); return true; }
        if (draggingWindow) {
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
        draggingScroll = false;
        draggingWindow = false;
        return super.mouseReleased(event);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == KEY_ESCAPE || event.key() == KEY_RETURN || event.key() == KEY_NUMPADENTER) {
            boolean accept = event.key() != KEY_ESCAPE;
            if (!pending) {
                AudioUiSounds.play(accept ? "ui.confirm" : "ui.click");
                choose(accept ? "accept" : "reject");
            }
            return true;
        }
        return super.keyPressed(event);
    }
}
