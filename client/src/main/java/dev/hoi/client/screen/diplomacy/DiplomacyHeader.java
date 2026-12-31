package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ui.*;
import dev.hoi.client.screen.agency.AgencyIntelLedger;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.menu.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.*;

final class DiplomacyHeader {
    private final List<MenuView.Entry> parties;
    private final List<MenuView.Entry> spirits;
    private static final int SPIRIT_THUMB = 18, SPIRIT_TRAVEL = 15, SPIRIT_DOWN = 53;
    private int spiritScroll;
    private boolean draggingSpirits;
    DiplomacyHeader(CountryView view, int pane) {
        parties = view.diplomacy().stream().filter(e -> e.icon().startsWith("politics/party/") || e.icon().startsWith("politics/ideology/")).toList();
        spirits = view.diplomacy().stream().filter(e -> e.detail().startsWith("국가 정신\n")).toList();
    }
    static final int LEFT = -3;
    static int scaled(int value, int pane) { return Math.round(value * pane / 550f); }
    static float flagTop(int rowY, int pane) { return rowY + scaled(3, pane) + (scaled(44, pane) - scaled(32, pane)) / 2f; }
    static int tabs(int top) { return top + 58; }
    static int politicsTop(int top) { return tabs(top) + 20; }
    static int leaderHeight(int pane) { return Math.max(80, scaled(175, pane)); }
    static int politicsHeight(int pane) { return leaderHeight(pane) - scaled(8, pane); }
    static int spiritsTop(int top, int pane) { return politicsTop(top) + leaderHeight(pane) - scaled(14, pane); }
    static int body(int top, int pane) { return spiritsTop(top, pane) + Math.max(38, scaled(92, pane)); }
    record TitleRow(float box, float stability, float icon, float warSupport, float ours, float theirs, float oursTop, float theirsTop, float viewerFlag, float targetFlag) {}
    static TitleRow titleRow(float s, float digits, float[] opinions, float[] stats) {
        float warSupport = 441 * s - Math.max(28 * s, stats[1]), icon = warSupport - 38 * s, stability = icon - s - Math.max(28 * s, stats[0]), box = stability - 16 * s;
        float ours = box - 9 * s - Math.max(28 * s, opinions[0]), theirs = ours - 2 * s - Math.max(28 * s, opinions[1]), flag = 17 * s + .5f;
        float oursTop = Math.max(12.5f * s - digits / 2, 7 * s), theirsTop = Math.max(Math.min(37.5f * s - digits / 2, 41 * s - digits), 6.4f * s + flag);
        return new TitleRow(box, stability, icon, warSupport, ours, theirs, oursTop, theirsTop, Math.min(9 * s, theirsTop - flag), Math.max(21 * s, oursTop + digits + .5f));
    }
    static MenuView.Entry entry(CountryView view, String name) {
        return view.diplomacy().stream().filter(e -> e.name().equals(name)).findFirst().orElse(new MenuView.Entry(name, "정보 없음", ""));
    }
    static int[] chartCell(int pane, int top) {
        int right = scaled(132, pane), width = scaled(399, pane), edge = Math.max(1, scaled(5, pane));
        return new int[]{right + edge, politicsTop(top) + edge, Math.round((width - 2 * edge) * 99f / 389), Math.round((politicsHeight(pane) - 2 * edge) * 85f / 157)};
    }
    static float[] chartBox(int pane, int top) {
        var cell = chartCell(pane, top);
        int size = scaled(71, pane);
        return new float[]{cell[0] + (cell[2] - size) / 2f, cell[1] + (cell[3] - size) / 2f, size};
    }
    void draw(GuiGraphicsExtractor g, Font font, CountryView view, int pane, int top, UiDiplomacyAssets assets) {
        int y = politicsTop(top), leaderX = scaled(7, pane), leaderW = scaled(134, pane), leaderH = leaderHeight(pane);
        var leader = entry(view, "지도자");
        UiAssets.draw(g, leader.icon().isEmpty() ? "politics/empty/leader" : leader.icon(), leaderX + 3, y + 3, leaderW - 6, leaderH - 6);
        UiAssets.nineSlice(g, "diplomacy/leader_frame", leaderX, y, leaderW, leaderH, 5, pane / 550.0);
        int right = scaled(132, pane), politicsH = politicsHeight(pane);
        UiAssets.nineSlice(g, "diplomacy/politics", right, y, scaled(399, pane), politicsH, 5, pane / 550.0);
        int edge = Math.max(1, scaled(5, pane));
        int chartCellH = edge + Math.round((politicsH - edge * 2) * 85f / 157);
        var chart = chartBox(pane, top);
        assets.politicalChart(g, parties, chart[0], chart[1], (int)chart[2]);
        int textX = scaled(257, pane), textW = pane - textX - scaled(26, pane);
        int textY = y + (chartCellH - 36) / 2 + 1;
        UiText.marquee(g, font, dev.hoi.client.ui.tooltip.Tooltips.officerText(entry(view, "집권 정당").value()), textX, textY + 1, textW, UiText.scale(font), UiMenuStyle.TEXT, true, -1);
        UiText.marquee(g, font, dev.hoi.client.ui.tooltip.Tooltips.officerText(entry(view, "이념").value()), textX, textY + 13, textW, UiText.scale(font), UiMenuStyle.TEXT, true, -1);
        UiText.marquee(g, font, dev.hoi.client.ui.tooltip.Tooltips.officerText(entry(view, "다음 선거").value()), textX, textY + 25, textW, UiText.scale(font), UiMenuStyle.TEXT, true, -1);
        drawFocus(g, font, focus(view), pane, top);
        int spiritY = spiritsTop(top, pane), spiritH = Math.max(32, scaled(92, pane)), spiritInset = scaled(14, pane);
        UiAssets.nineSlice(g, "diplomacy/spirits", scaled(9, pane), spiritY, pane - scaled(30, pane), spiritH, 5, pane / 550.0);
        UiText.text(g, font, "국민정신", scaled(14, pane), spiritY + spiritInset, UiMenuStyle.TEXT);
        int start = spiritStart(pane), rowHeight = spiritRowHeight(pane), gridWidth = spiritWidth(pane);
        spiritScroll = Math.clamp(spiritScroll, 0, maxSpiritScroll(pane));
        g.enableScissor(start, spiritY + spiritInset, start + gridWidth, spiritY + spiritInset + spiritViewportHeight(pane));
        for (int i = spiritScroll / rowHeight * 6; i < spirits.size(); i++) {
            int column = i % 6, rowY = i / 6 * rowHeight - spiritScroll;
            if (rowY >= spiritViewportHeight(pane)) break;
            int x = start + column * gridWidth / 6, rightEdge = start + (column + 1) * gridWidth / 6;
            var spirit = spirits.get(i);
            UiAssets.draw(g, spirit.icon().isEmpty() ? "menu/politics" : spirit.icon(), x, spiritY + spiritInset + rowY, rightEdge - x, rowHeight);
        }
        g.disableScissor();
        if (maxSpiritScroll(pane) > 0) {
            var bar = spiritBar(pane, top);
            g.pose().pushMatrix(); g.pose().translate(bar.x(2), bar.y(0)); g.pose().scale(bar.scale());
            UiAssets.nineSlice(g, "commander/commands/scroll_track_vertical_2/frame_0", 0, 0, 18, 68, 2, 1);
            g.pose().popMatrix();
            bar.art(g, "commander/commands/scroll_up_2/frame_0", 0, 0);
            bar.art(g, "commander/commands/scroll_down_2/frame_0", 0, SPIRIT_DOWN);
            bar.art(g, "commander/commands/scroll_drager_2/frame_0", 0, SPIRIT_THUMB + SPIRIT_TRAVEL * (double)spiritScroll / maxSpiritScroll(pane));
        }
    }
    static UiMenuStyle.Frame spiritBar(int pane, int top) {
        float scale = pane / 550f;
        return new UiMenuStyle.Frame(spiritStart(pane) + spiritWidth(pane) + scale, spiritsTop(top, pane) + scaled(14, pane) - 4 * scale, scale);
    }
    boolean pressSpirits(double x, double y, int pane, int top) {
        if (maxSpiritScroll(pane) == 0) return false;
        var bar = spiritBar(pane, top);
        double px = (x - bar.x()) / bar.scale(), py = (y - bar.y()) / bar.scale();
        if (px < 0 || px >= 22 || py < 0 || py >= SPIRIT_DOWN + 18) return false;
        draggingSpirits = py >= SPIRIT_THUMB && py < SPIRIT_DOWN;
        if (draggingSpirits) dragSpirits(y, pane, top);
        else spiritScroll = Math.clamp(spiritScroll + (py < SPIRIT_THUMB ? -1 : 1) * spiritRowHeight(pane), 0, maxSpiritScroll(pane));
        return true;
    }
    boolean dragSpirits(double y, int pane, int top) {
        if (!draggingSpirits) return false;
        var bar = spiritBar(pane, top);
        double part = Math.clamp(((y - bar.y()) / bar.scale() - SPIRIT_THUMB - 10) / SPIRIT_TRAVEL, 0, 1);
        spiritScroll = (int)Math.round(part * maxSpiritScroll(pane) / spiritRowHeight(pane)) * spiritRowHeight(pane);
        return true;
    }
    boolean releaseSpirits() { boolean dragged = draggingSpirits; draggingSpirits = false; return dragged; }
    private static MenuView.Entry focus(CountryView view) {
        return view.focuses().stream().filter(entry -> !entry.value().equals("완료")).findFirst().orElse(new MenuView.Entry("", "", ""));
    }
    static int[] focusBox(int pane, int top) {
        int height = Math.max(28, scaled(64, pane)), left = scaled(241, pane);
        return new int[]{left, politicsTop(top) + politicsHeight(pane) - height - scaled(8, pane), scaled(285, pane), height};
    }
    private static void drawFocus(GuiGraphicsExtractor g, Font font, MenuView.Entry focus, int pane, int top) {
        var box = focusBox(pane, top);
        float unit = pane / 550f;
        UiAssets.nineSlice(g, "diplomacy/focus", box[0], box[1], box[2], box[3], 5, unit);
        String art = focus.icon().isEmpty() ? AgencyIntelLedger.source("goal_unknown", 0) : focus.icon();
        var size = UiAssets.imageSize(art);
        float width = size[0] * .9f * unit, height = size[1] * .9f * unit;
        UiAssets.drawExact(g, art, box[0] - 55 * unit - width / 2, box[1] + box[3] / 2f - height / 2, width, height);
        var name = dev.hoi.client.ui.tooltip.Tooltips.officerText(focus.name());
        UiText.centered(g, font, name, box[0] + 4, box[1], box[2] - 8, font.width(name) <= box[2] - 8 ? box[3] : Math.round(box[3] * 54 / 64f), UiMenuStyle.TEXT);
        if (focus.progress() < 0) return;
        float barLeft = box[0] + box[2] * 26 / 285f, barTop = box[1] + box[3] * 41 / 64f, barWidth = box[2] * 212 / 285f, barHeight = box[3] * 6 / 64f;
        UiAssets.drawExact(g, "politics/focus_progress_bg", barLeft, barTop, barWidth, barHeight);
        float fraction = (float)Math.clamp(focus.progress(), 0, 1);
        if (fraction <= 0) return;
        g.pose().pushMatrix(); g.pose().translate(barLeft, barTop); g.pose().scale(barWidth / 212, barHeight / 6);
        g.blit(net.minecraft.resources.Identifier.fromNamespaceAndPath("hoi", "textures/gui/politics/focus_progress.png"), 0, 0, Math.round(212 * fraction), 6, 0, fraction, 3f / 18, 15f / 18);
        g.pose().popMatrix();
    }
    static boolean focusButton(double x, double y, int pane, int top) {
        var box = focusBox(pane, top);
        return x >= box[0] && x < box[0] + box[2] && y >= box[1] && y < box[1] + box[3];
    }
    MenuView.Entry partyAt(CountryView view, double x, double mouseY, int pane, int top) {
        var chart = chartBox(pane, top);
        return dev.hoi.client.screen.politics.PoliticsPartyChart.at(parties, x - chart[0] - chart[2] / 2, mouseY - chart[1] - chart[2] / 2, chart[2] * 30 / 71);
    }
    MenuView.Entry focusAt(CountryView view, double x, double mouseY, int pane, int top) {
        var box = focusBox(pane, top);
        if (x < scaled(132, pane) || x >= box[0] + box[2] || mouseY < box[1] || mouseY >= box[1] + box[3]) return null;
        var focus = focus(view);
        return focus.detail().isEmpty() || focus.value().equals("진행 중") && focusButton(x, mouseY, pane, top) ? null : focus;
    }
    boolean leaderAt(double x, double y, int pane, int top) {
        int left = scaled(7, pane), upper = politicsTop(top);
        return x >= left && x < left + scaled(134, pane) && y >= upper && y < upper + leaderHeight(pane);
    }
    private static int spiritStart(int pane) { return scaled(134, pane); }
    private static int spiritWidth(int pane) { return pane - 21 - spiritStart(pane); }
    private static int spiritRowHeight(int pane) { return Math.max(24, scaled(68, pane)); }
    private static int spiritViewportHeight(int pane) { return Math.max(24, scaled(68, pane)); }
    private int maxSpiritScroll(int pane) { return Math.max(0, (spirits.size() + 5) / 6 * spiritRowHeight(pane) - spiritViewportHeight(pane)); }
    MenuView.Entry spiritAt(double x, double y, int pane, int top) {
        int start = spiritStart(pane), sy = spiritsTop(top, pane) + scaled(14, pane), gridWidth = spiritWidth(pane), rowHeight = spiritRowHeight(pane);
        if (x < start || x >= start + gridWidth || y < sy || y >= sy + spiritViewportHeight(pane)) return null;
        int column = Math.min(5, ((int)(x - start) * 6 + 5) / gridWidth);
        int index = ((int)(y - sy) + spiritScroll) / rowHeight * 6 + column;
        return index < spirits.size() ? spirits.get(index) : null;
    }
    boolean scrollSpirits(double x, double y, double amount, int pane, int top) {
        int sy = spiritsTop(top, pane);
        if (x < spiritStart(pane) || x >= pane - 6 || y < sy || y >= sy + Math.max(32, scaled(92, pane))) return false;
        int steps = (int)Math.copySign(Math.ceil(Math.abs(amount)), amount);
        spiritScroll = Math.clamp(spiritScroll - steps * spiritRowHeight(pane), 0, maxSpiritScroll(pane));
        return true;
    }
}
