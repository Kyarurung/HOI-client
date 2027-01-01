package dev.hoi.client.screen.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.ui.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.*;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

abstract class CommanderAirDialog extends DialogScreen {
    record Pane(int x, int y, int width, int height, int bar, int row) {}
    record Sheet(int width, int height, int x, int y, int closeX, int closeY, List<Pane> panes) {}
    static final String ART = "commander/commands/";
    private static final int WHEEL = 40;
    final Map<String, AbstractWidget> buttons = new HashMap<>();
    UiMenuStyle.Frame frame;
    boolean pending;
    String hovered = "";
    private final Sheet sheet;
    private final Screen parent;
    private final Consumer<DialogPayloads.Action> sender;
    private final int[] scroll;
    private AbstractWidget close;
    private int dragged = -1, tooltipScroll;
    private Tooltips.ScrolledTooltip tooltipBounds;
    CommanderAirDialog(DialogView view, Screen parent, Consumer<DialogPayloads.Action> sender, Sheet sheet) {
        super(view);
        this.parent = parent;
        this.sender = sender;
        this.sheet = sheet;
        scroll = new int[sheet.panes().size()];
    }
    abstract void fill();
    abstract int rows(int pane);
    abstract String paint(GuiGraphicsExtractor g, int mx, int my);
    @Override public Screen backdrop() { return parent; }
    @Override public boolean covers(double x, double y) { return at(x, y, 0, 0, sheet.width(), sheet.height()); }
    @Override public Tooltips.ScrolledTooltip tooltipBounds() { return tooltipBounds; }
    public AbstractWidget choiceButton(String id) { return buttons.get(id); }
    public UiMenuStyle.Frame frame() { return frame; }
    final boolean at(double x, double y, double px, double py, double pw, double ph) {
        return x >= frame.x(px) && x < frame.x(px + pw) && y >= frame.y(py) && y < frame.y(py + ph);
    }
    final double rowY(int pane, int index) { return sheet.panes().get(pane).y() - scroll[pane] + index * sheet.panes().get(pane).row(); }
    final boolean over(int pane, double x, double y) {
        var area = sheet.panes().get(pane);
        return at(x, y, area.x(), area.y(), area.width(), area.height());
    }
    final void clip(GuiGraphicsExtractor g, int pane) {
        var area = sheet.panes().get(pane);
        g.enableScissor(frame.ix(area.x()), frame.iy(area.y()), frame.ix(area.x() + area.width()), frame.iy(area.y() + area.height()));
    }
    final AbstractWidget add(String id, String name, double px, double py, double pw, double ph, Runnable action) {
        int x = frame.ix(px), y = frame.iy(py);
        var button = new UiMenuButton(name, x, y, frame.ix(px + pw) - x, frame.iy(py + ph) - y, action).caption("");
        button.setTooltip(null);
        button.active = !pending;
        buttons.put(id, button);
        return addRenderableWidget(button);
    }
    final AbstractWidget add(int pane, String id, String name, double px, double py, double pw, double ph, Runnable action) {
        var area = sheet.panes().get(pane);
        var button = UiImageButton.clip(add(id, name, px, py, pw, ph, action), frame.iy(area.y()), frame.iy(area.y() + area.height()));
        button.visible = button.getHeight() > 0;
        return button;
    }
    @Override public void update(DialogView next) {
        if (!next.token().equals(view().token()) || next.revision() < view().revision() || pending && next.revision() == view().revision()) return;
        pending = false;
        super.update(next);
    }
    final void submit(String id) {
        if (pending || view().token().isEmpty() || sender == null && !ClientPlayNetworking.canSend(DialogPayloads.Action.TYPE)) return;
        pending = true;
        buttons.values().forEach(button -> button.active = false);
        var action = new DialogPayloads.Action(view().token(), view().revision(), id);
        if (sender != null) sender.accept(action);
        else ClientPlayNetworking.send(action);
    }
    @Override protected void init() {
        int menu = HudMenuBar.height(width);
        float scale = Math.min(new UiUnits(width, height, 1).scale() * .5f, Math.min((width - 8f) / sheet.width(), (height - menu - 8f) / sheet.height()));
        frame = new UiMenuStyle.Frame(Math.clamp(width / 2f + sheet.x() * scale, 0, width - sheet.width() * scale), Math.clamp(height / 2f + sheet.y() * scale, menu, height - sheet.height() * scale), scale);
        buttons.clear();
        tooltipBounds = null;
        close = addRenderableWidget(UiMenuStyle.close(ART + "closebutton/frame_0", frame.x(sheet.closeX()), frame.y(sheet.closeY()), frame.size(32), frame.size(33), this::onClose));
        for (int i = 0; i < scroll.length; i++) scroll[i] = Math.clamp(scroll[i], 0, bar(i).maximum());
        fill();
    }
    private UiScrollBar bar(int pane) {
        var area = sheet.panes().get(pane);
        return new UiScrollBar(frame.ix(area.bar()), frame.iy(area.y()), frame.iy(area.y() + area.height()), area.height(), rows(pane) * area.row());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        HudVisibility.behind(g, this, mx, my, delta);
        String tip = paint(g, mx, my);
        for (int i = 0; i < scroll.length; i++) bar(i).draw(g, scroll[i]);
        close.extractRenderState(g, mx, my, delta);
        if (!tip.equals(hovered)) {
            hovered = tip;
            tooltipScroll = 0;
        }
        tooltipBounds = tip.isEmpty() ? null : Tooltips.drawSourceScrollable(g, tip, mx, my, width, height, tooltipScroll);
        if (tooltipBounds != null) tooltipScroll = tooltipBounds.scroll();
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) for (int i = 0; i < scroll.length; i++) {
            var bar = bar(i);
            if (!bar.contains(event.x(), event.y())) continue;
            if (bar.arrow(event.y())) scroll[i] = bar.step(event.y(), scroll[i], WHEEL);
            else {
                dragged = i;
                scroll[i] = bar.offset(event.y());
            }
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragged < 0) return super.mouseDragged(event, dx, dy);
        scroll[dragged] = bar(dragged).offset(event.y());
        rebuildWidgets();
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        boolean held = dragged >= 0;
        dragged = -1;
        return held || super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (!hovered.isEmpty() && InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)) {
            tooltipScroll -= (int)(vertical * frame.len(30));
            return true;
        }
        for (int i = 0; i < scroll.length; i++) if (over(i, mx, my) || bar(i).contains(mx, my)) {
            scroll[i] -= (int)(vertical * WHEEL);
            rebuildWidgets();
            return true;
        }
        return false;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() != InputConstants.KEY_RETURN && event.key() != InputConstants.KEY_NUMPADENTER) return super.keyPressed(event);
        if (getFocused() instanceof Button button && button.active) button.onPress(event);
        return true;
    }
    @Override protected void choose(String choice) { submit(choice); }
    @Override public void onClose() {
        submit("");
        minecraft.gui.setScreen(parent);
    }
    final void text(GuiGraphicsExtractor g, UiNativeFont face, String text, double x, double center, double width, int align) {
        UiMenuStyle.text(g, face.font(), frame, Tooltips.officerText(text), x, center, width, align, UiMenuStyle.TEXT);
    }
}
