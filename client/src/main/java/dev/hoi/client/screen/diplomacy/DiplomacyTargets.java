package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.country.CountryView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import static com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;

public final class DiplomacyTargets extends DiplomacyConfirmation {
    private final List<CountryView.Action> targets;
    private final boolean war;
    private final List<String> chosen = new ArrayList<>();
    private int scroll;
    private boolean dragging;
    DiplomacyTargets(DiplomacyCountryScreen parent, CountryView.Action action, List<CountryView.Action> targets) {
        super(parent, action, action.id().equals("join") ? new Layout("join_allies", 360, 180, 254, 60) : new Layout("state_control", 532, 266, 0, 60));
        this.targets = List.copyOf(targets);
        war = action.id().equals("join");
    }
    @Override String selected() {
        return chosen.isEmpty() ? "" : action.id() + ":" + String.join(",", chosen.stream().map(id -> id.substring(action.id().length() + 1)).toList());
    }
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
    @Override boolean canSend() { return !chosen.isEmpty() && chosen.stream().allMatch(id -> targets.stream().anyMatch(target -> target.id().equals(id) && target.enabled())); }
    void select(String id) {
        if (targets.stream().anyMatch(target -> target.id().equals(id) && target.enabled())) {
            int index = chosen.indexOf(id);
            if (war) { chosen.clear(); chosen.add(id); }
            else if (index < 0) chosen.add(id);
            else { chosen.set(index, chosen.getLast()); chosen.removeLast(); }
        }
        rebuildWidgets();
    }
    @Override protected void init() {
        super.init();
        scroll = Math.clamp(scroll, 0, maximumScroll());
        for (var target : targets) {
            int rowY = listTop() + targets.indexOf(target) * pitch() - scroll;
            int hitTop = Math.max(listTop(), rowY), hitBottom = Math.min(listBottom(), rowY + 29);
            if (hitBottom <= hitTop) continue;
            var row = button(target.name(), "", x(listX()), y(hitTop), s(rowWidth()), s(hitBottom - hitTop), "ui.click", () -> select(target.id()));
            row.active = target.enabled();
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != MOUSE_BUTTON_LEFT) return true;
        if (bar().contains(event.x(), event.y())) {
            if (bar().arrow(event.y())) scroll = Math.clamp(scroll + (event.y() < y(boxTop()) + 8 ? -pitch() : pitch()), 0, maximumScroll());
            else { dragging = true; scroll = Math.clamp((int)Math.round(bar().offset(event.y()) / scale), 0, maximumScroll()); }
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(event, twice);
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
    @Override void content(GuiGraphicsExtractor g, int mx, int my) {
        if (war) {
            assets.tile(g, "agency/operations/gfx_tiled_paper_bg2/frame_0", x(35), y(130), s(456), s(120), 64, 64, scale);
            paragraph(g, 20, 108, 490, 0, false);
            reply(g);
        } else {
            frame.art(g, "diplomacy/dialog/cancel_background", 13, 95, 503, 48);
            paragraph(g, 40, 119, 470, 0, false);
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
            UiText.centeredSingleLine(g, font, Tooltips.officerText(target.name()), war ? x(listX() + 15) : x(listX()), y(rowY), s(war ? 400 : 200), s(29), 0xFFFFFFFF);
        }
        g.disableScissor();
        if (maximumScroll() > 0) bar().draw(g, s(scroll));
    }
    @Override void tooltip(GuiGraphicsExtractor g, int mx, int my) {
        super.tooltip(g, mx, my);
        for (var child : children()) if (child instanceof TargetButton row && row.texture.isEmpty() && Tooltips.contains(row, mx, my))
            targets.stream().filter(target -> target.name().equals(row.getMessage().getString()) && !target.detail().isEmpty()).findFirst().ifPresent(target -> Tooltips.drawExact(g, font, target.detail(), mx, my));
    }
}
