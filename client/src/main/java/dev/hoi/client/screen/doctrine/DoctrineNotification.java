package dev.hoi.client.screen.doctrine;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.screen.industry.IndustryProductionRender;
import dev.hoi.client.ui.UiImageButton;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.DialogView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.function.BiConsumer;

public final class DoctrineNotification extends DialogScreen {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("H:mm, d M월, u");
    private static final int TIMEOUT_DAYS = 3;
    private final BiConsumer<DialogView, String> send;
    private UiMenuStyle.Frame frame = new UiMenuStyle.Frame(0, 0, .5f);
    private LocalDateTime opened = clock();
    private int scroll, total;
    private boolean scrolling, pending;
    public DoctrineNotification(DialogView view, BiConsumer<DialogView, String> send) {
        super(view, send); this.send = send;
    }
    public static boolean matches(DialogView view) {
        return view.presentation().equals("doctrine_reward_complete") || view.presentation().equals("doctrine_milestone_complete");
    }
    private static LocalDateTime clock() {
        try { return LocalDateTime.parse(ClientCampaignHud.clock().date(), CLOCK); }
        catch (DateTimeParseException unknown) { return null; }
    }
    public boolean reward() { return view().presentation().equals("doctrine_reward_complete"); }
    @Override public int panelTop() { return frame.iy(0); }
    @Override public int panelHeight() { return frame.len(reward() ? 220 : 320); }
    @Override public int panelLeft() { return frame.ix(0); }
    @Override public int panelWidth() { return frame.len(reward() ? 350 : 500); }
    @Override public int scrollOffset() { return scroll; }
    private int bodyTop() { return frame.iy(reward() ? 76 : 90); }
    private int bodyBottom() { return frame.iy(reward() ? 158 : 240); }
    private UiScrollBar bar() { return new UiScrollBar(frame.ix(reward() ? 329 : 465), bodyTop(), bodyBottom(), bodyBottom() - bodyTop(), total); }
    double elapsed() {
        var now = clock();
        if (opened == null) opened = now;
        return now == null ? 0 : Math.clamp(ChronoUnit.MINUTES.between(opened, now) / (TIMEOUT_DAYS * 1440.0), 0, 1);
    }
    @Override protected void init() {
        frame = reward() ? new UiMenuStyle.Frame(Math.max(0, width - 174.5f), Math.max(0, height - 232), .5f)
                : new UiMenuStyle.Frame(Math.clamp(Math.round(width / 2f - 112.5f), 0, Math.max(0, width - 250)), Math.clamp(height / 2 - 80, 0, Math.max(0, height - 160)), .5f);
        String label = view().choices().stream().filter(c -> c.id().equals("ack")).map(DialogView.Choice::label).findFirst().orElse("");
        var confirm = addRenderableWidget(new UiImageButton(label, label, "completion/button", frame.x(reward() ? 115 : 180), frame.y(reward() ? 160 : 265), this::ack));
        confirm.active = !pending && !label.isEmpty();
    }
    @Override public void tick() { if (reward() && elapsed() >= 1) ack(); }
    @Override public void update(DialogView next) {
        if (!next.token().equals(view().token()) || next.revision() < view().revision()) return;
        if (next.revision() > view().revision()) pending = false;
        super.update(next);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        boolean reward = reward();
        frame.tile(g, "commander/commands/tiled_bg/frame_0", 0, 0, reward ? 350 : 500, reward ? 220 : 320, 64, UiMenuStyle.TILE);
        if (!reward) frame.art(g, "completion/header", 3, 8);
        int lineHeight = font.lineHeight + 2, titleWidth = frame.len(reward ? 210 : 280);
        var title = font.split(Tooltips.officerText(view().title(), true), titleWidth);
        for (int i = 0; i < Math.min(reward ? 2 : 1, title.size()); i++)
            g.text(font, title.get(i), frame.ix(reward ? 70 : 110) + (titleWidth - font.width(title.get(i))) / 2, frame.iy(reward ? 26 : 35) + i * lineHeight, UiMenuStyle.TEXT, true);
        int left = frame.ix(reward ? 21 : 27), bodyWidth = frame.len(reward ? 308 : 438);
        var lines = Tooltips.sourceLines(font, view().body(), bodyWidth);
        total = lines.size() * lineHeight;
        scroll = Math.clamp(scroll, 0, bar().maximum());
        g.enableScissor(left, bodyTop(), left + bodyWidth, bodyBottom());
        for (int i = 0; i < lines.size(); i++) {
            int y = bodyTop() + i * lineHeight - scroll;
            if (y + lineHeight > bodyTop() && y < bodyBottom()) g.text(font, lines.get(i), left + (bodyWidth - font.width(lines.get(i))) / 2, y, UiMenuStyle.TEXT, false);
        }
        g.disableScissor();
        bar().draw(g, scroll);
        if (reward) {
            g.pose().pushMatrix();
            g.pose().translate(frame.x(14), frame.y(193));
            g.pose().scale(frame.scale());
            IndustryProductionRender.startEnd(g, "recruitment/ui/entry_progress_fill", "recruitment/ui/entry_progress_bg", 0, 0, 322, 12, Math.floor(elapsed() * 100) / 100);
            g.pose().popMatrix();
        } else frame.art(g, "completion/bottom", 3, 249);
        for (var child : children()) if (child instanceof net.minecraft.client.gui.components.Renderable widget) widget.extractRenderState(g, mx, my, delta);
    }
    private void ack() {
        if (pending || view().choices().stream().noneMatch(c -> c.id().equals("ack"))) return;
        pending = true;
        send.accept(view(), "ack");
        rebuildWidgets();
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            if (reward() && event.button() == InputConstants.MOUSE_BUTTON_RIGHT && covers(event.x(), event.y())) ack();
            return true;
        }
        if (bar().contains(event.x(), event.y())) {
            scrolling = !bar().arrow(event.y());
            scroll = scrolling ? bar().offset(event.y()) : bar().step(event.y(), scroll, font.lineHeight + 2);
            return true;
        }
        return super.mouseClicked(event, twice);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!scrolling) return false;
        scroll = bar().offset(event.y()); return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) { boolean result = scrolling; scrolling = false; return result || super.mouseReleased(event); }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!covers(x, y) || y < bodyTop() || y >= bodyBottom()) return false;
        scroll = Math.clamp(scroll - (int)(vertical * (font.lineHeight + 2) * 3), 0, bar().maximum()); return true;
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) { ack(); return true; }
        return super.keyPressed(event);
    }
    @Override public void onClose() { ack(); }
}
