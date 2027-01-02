package dev.hoi.client.screen.lobby;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.screen.politics.PoliticsPartyChart;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle.Frame;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.politics.PoliticsTooltip;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

final class LobbyCountry {
    static final int WIDTH = 492, HEIGHT = 301, RIGHT = 20, SHOWN = 90, HIDDEN = -490, LINE = 24;
    private static final int PIE = 52, PIE_X = 181, PIE_Y = 36;
    private static final List<String[]> ROWS = List.of(new String[]{"지도자", "지도자"}, new String[]{"이념", "이념"}, new String[]{"정부", "통치 형태"}, new String[]{"다음 선거", "다음 선거"}, new String[]{"집권 정당", "집권 정당"});
    private record Spot(MenuView.Entry entry, double x, double y, double width, double height) {
        boolean covers(double px, double py) { return px >= x && px < x + width && py >= y && py < y + height; }
    }
    private MenuView view;
    private List<MenuView.Entry> spirits = List.of(), parties = List.of();
    private List<PoliticsPartyChart.Span> pie = List.of();
    private List<Spot> spots = List.of();
    private MenuView.Entry hovered;
    private boolean open = true, shown;
    private double from = HIDDEN;
    private long changed;
    private int tooltipScroll;
    boolean open() { return open; }
    void toggle() {
        open = !open;
        AudioUiSounds.play(open ? "ui.window_open" : "ui.window_close");
    }
    void update(MenuView next) {
        if (next == view) return;
        if (next != null) {
            spirits = next.page(MenuTab.POLITICS).sections().stream().filter(section -> section.title().equals("국가 정신"))
                    .flatMap(section -> section.entries().stream()).filter(entry -> !entry.name().equals("없음")).toList();
            parties = PoliticsPartyChart.parties(next);
            pie = PoliticsPartyChart.spans(parties, PIE, PIE / 2.0, PIE / 2.0, PIE / 2.0);
        }
        view = next;
    }
    private MenuView.Entry entry(String name) {
        return view.page(MenuTab.POLITICS).sections().stream().flatMap(section -> section.entries().stream()).filter(entry -> entry.name().equals(name)).findFirst().orElse(null);
    }
    private double top(long now) {
        double target = shown ? SHOWN : HIDDEN;
        return target + (from - target) * LobbyScreen.remaining(now - changed);
    }
    private Frame frame(float width, float scale, double top) { return new Frame(width - (WIDTH - RIGHT) * scale, (float)(top * scale), scale); }
    boolean covers(double x, double y, float width, float scale) {
        var frame = frame(width, scale, top(Util.getMillis()));
        return view != null && x >= frame.x(0) && y >= frame.y(0) && y < frame.y(HEIGHT);
    }
    boolean scroll(double amount) {
        if (hovered == null) return false;
        tooltipScroll = Math.max(0, tooltipScroll - (int)Math.signum(amount));
        return true;
    }
    void draw(GuiGraphicsExtractor g, float width, float scale, int mx, int my) {
        long now = Util.getMillis();
        boolean wanted = open && view != null;
        if (wanted != shown) { from = top(now); shown = wanted; changed = now; }
        double top = top(now);
        if (view == null || top <= -HEIGHT) { hovered = null; return; }
        var frame = frame(width, scale, top);
        frame.art(g, "lobby/details", 0, 0);
        var leader = entry("지도자");
        var ideology = entry("이념");
        var found = new ArrayList<Spot>();
        if (leader != null) {
            UiAssets.drawExact(g, leader.icon().isEmpty() ? "politics/empty/leader" : leader.icon(), frame.x(30), frame.y(20), frame.size(62.4), frame.size(84));
            found.add(new Spot(leader, 27, 16, 69, 95));
        }
        frame.art(g, "commander/commands/naval_unit_leader_frame/frame_0", 27, 16);
        if (ideology != null && !ideology.icon().isEmpty()) {
            int[] size = UiAssets.imageSize(ideology.icon());
            frame.art(g, ideology.icon(), 105, 30);
            found.add(new Spot(ideology, 105, 30, size[0], size[1]));
        }
        g.pose().pushMatrix();
        g.pose().translate(frame.x(PIE_X), frame.y(PIE_Y));
        g.pose().scale(scale);
        for (var span : pie) g.fill(span.left(), span.row(), span.right(), span.row() + 1, span.color());
        g.pose().popMatrix();
        frame.art(g, "lobby/pie_overlay", 180, 35);
        frame.art(g, "lobby/pie_frame", 174, 29);
        boolean packed = spirits.size() > 3;
        for (int i = 0; i < Math.min(spirits.size(), packed ? 12 : 3); i++) {
            var spirit = spirits.get(i);
            String art = spirit.icon().isEmpty() ? "menu/politics" : spirit.icon();
            double side = packed ? 32 : 60, x = 250 + i % 6 * (packed ? 33 : 60), y = packed ? 20 + i / 6 * 32 : 30;
            UiAssets.drawExact(g, art, frame.x(x), frame.y(y), frame.size(side), frame.size(side));
            found.add(new Spot(spirit, x, y, side, side));
        }
        for (int i = 0; i < ROWS.size(); i++) {
            var entry = entry(ROWS.get(i)[1]);
            boolean party = i == ROWS.size() - 1;
            UiMenuStyle.source(g, UiNativeFont.VCR02_16, frame, Tooltips.officerText(ROWS.get(i)[0]), 30, 140 + i * LINE, party ? 120 : 150, -1, UiMenuStyle.TEXT);
            if (entry != null) UiMenuStyle.source(g, UiNativeFont.VCR02_16, frame, Tooltips.officerText(entry.value()), party ? 160 : 180, 140 + i * LINE, party ? 270 : 250, 1, UiMenuStyle.TEXT);
        }
        spots = List.copyOf(found);
        var next = at((mx - frame.x(0)) / scale, (my - frame.y(0)) / scale);
        if (!Objects.equals(next, hovered)) tooltipScroll = 0;
        hovered = next;
    }
    private MenuView.Entry at(double x, double y) {
        var party = PoliticsPartyChart.at(parties, x - PIE_X - PIE / 2.0, y - PIE_Y - PIE / 2.0, PIE / 2.0);
        return party != null ? party : spots.stream().filter(spot -> spot.covers(x, y)).map(Spot::entry).findFirst().orElse(null);
    }
    void tooltip(GuiGraphicsExtractor g, int mx, int my, int width, int height) {
        if (hovered == null) return;
        if (parties.contains(hovered)) Tooltips.drawExact(g, hovered.detail(), mx, my);
        else if (hovered.name().equals("지도자")) tooltipScroll = PoliticsTooltip.drawLeader(g, hovered, view.country(), CountryDisplays.name(view.country(), view.countryName()), mx, my, width, height, tooltipScroll);
        else tooltipScroll = PoliticsTooltip.drawEntry(g, hovered, spirits.contains(hovered), mx, my, width, height, tooltipScroll);
    }
}
