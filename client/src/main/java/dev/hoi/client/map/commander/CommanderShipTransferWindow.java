package dev.hoi.client.map.commander;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.CommanderHudPayloads.Member;
import dev.hoi.protocol.commander.CommanderShipPayloads;
import dev.hoi.protocol.commander.CommanderShipPayloads.Row;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class CommanderShipTransferWindow extends CommanderForceWindow {
    private static final int WIDTH = 535, TOP = 41, ROW = 48, LIST = 340, WHEEL = 47;
    private static final Pattern TYPE = Pattern.compile("gfx_unit_([a-z_]+?)(?:_\\d+)?_icon_medium");
    private record Entry(String name, String type, String icon, String pride, List<String> ships) {}
    private List<Row> rows = List.of();
    private List<Entry> entries = List.of();
    private String first = "";
    private int offset;
    private CommanderShipTransferWindow(Member member) { super(member, WIDTH, 476, 12); }
    static void open(Member member) { show(new CommanderShipTransferWindow(member)); }
    static String source() { return window() instanceof CommanderShipTransferWindow open ? open.force : ""; }
    @Override boolean ready() { return !entries().isEmpty(); }
    @Override boolean finished(Member member) { return super.finished(member) || !CommanderPanels.navalForces().equals(List.of(member)); }
    @Override int height() { return 58 + list(); }
    @Override void paint(GuiGraphicsExtractor g, Font font, Member member) {
        frame.tile(g, ART + "tiled_window_1b_border/frame_0", 0, 0, WIDTH, height(), 64, UiMenuStyle.TILE);
        art(g, "trade_header", 9, 10);
        UiMenuStyle.title(g, UiNativeFont.HOI_20BS.font(), frame, text("MOVE_SHIPS_TITLE"), 35, 27.5, 441, 0, UiMenuStyle.TEXT);
        art(g, "nv_btn_close", 476, 12);
        offset = Math.clamp(offset, 0, bar().maximum());
        g.enableScissor(frame.ix(0), frame.iy(TOP), frame.ix(WIDTH), frame.iy(TOP + list()));
        for (int n = 0; n < entries().size(); n++) {
            int y = TOP + ROW * n - offset;
            if (y + ROW <= TOP || y >= TOP + list()) continue;
            var entry = entries().get(n);
            art(g, "naval_unit_ship_entry", 16, y);
            if (!entry.pride().isEmpty()) frame.art(g, ART + "nv_icon_pride/frame_0", 19, y + 10, 32 * .8, 30 * .8);
            ship(g, entry.icon(), 41, y + 23);
            UiMenuStyle.text(g, UiNativeFont.HOI_18MBS.font(), frame, Tooltips.officerText(entry.name()), 136, y + (entry.type().isEmpty() ? 23 : 13), 300, -1, UiMenuStyle.TEXT);
            UiMenuStyle.text(g, UiNativeFont.HOI_16MBS.font(), frame, Tooltips.officerText(entry.type()), 136, y + 32, 300, -1, UiMenuStyle.TEXT);
        }
        g.disableScissor();
        bar().draw(g, offset);
    }
    @Override String tooltip(double x, double y, Member member) {
        int row = row(x, y);
        return row >= 0 && at(x, y, 19, TOP + ROW * row - offset + 10, 32 * .8, 30 * .8) ? entries().get(row).pride() : "";
    }
    @Override boolean press(double x, double y, Member member) {
        if (bar().contains(x, y)) {
            if (bar().arrow(y)) offset = bar().step(y, offset, WHEEL);
            else {
                sliding = true;
                slide(y);
            }
            return true;
        }
        int row = row(x, y);
        if (row < 0) return false;
        move(entries().get(row).ships(), member);
        return true;
    }
    @Override void slide(double y) { offset = bar().offset(y); }
    @Override void wheel(double vertical) { offset = Math.clamp(offset - (int)Math.round(Math.signum(vertical)) * WHEEL, 0, bar().maximum()); }
    private void move(List<String> ships, Member member) {
        if (Math.min(CommanderPanels.shipCount(member), CommanderShipPayloads.ROWS) != rows.size()) return;
        boolean fresh = first.isEmpty() || rows.stream().anyMatch(row -> row.id().equals(first));
        if (fresh && ships.size() == rows.size()) {
            AudioUiSounds.play("ui.order.invalid");
            return;
        }
        if (!CommanderNavalOrganization.send("NAVAL_TB/" + (fresh ? "CREATE" : "JOIN"), fresh ? "" : "ship/" + first, List.of(member), ships)) return;
        AudioUiSounds.play("ui.click");
        if (fresh) first = ships.getFirst();
    }
    private int list() { return Math.min(LIST, ROW * entries().size()); }
    private UiScrollBar bar() { return new UiScrollBar(frame.ix(516), frame.iy(TOP), frame.iy(TOP + list()), list(), ROW * entries().size()); }
    private int row(double x, double y) {
        if (!at(x, y, 16, TOP, 493, list())) return -1;
        for (int n = 0; n < entries().size(); n++) if (at(x, y, 16, TOP + ROW * n - offset, 493, 47)) return n;
        return -1;
    }
    private List<Entry> entries() {
        var ships = CommanderShipRows.rows(force);
        if (ships == rows) return entries;
        rows = ships;
        var designs = new LinkedHashMap<String, List<Row>>();
        ships.forEach(ship -> designs.computeIfAbsent(ship.tooltip(), key -> new ArrayList<>()).add(ship));
        var next = new ArrayList<Entry>();
        designs.forEach((tooltip, same) -> {
            String name = text("ALL_SAME_TYPE_SHIPS").replace("$TYPE$", tooltip.lines().findFirst().orElse("").replaceAll("§.", ""));
            next.add(entry(name, "", same.getFirst(), same.stream().anyMatch(Row::pride) ? pride("NAVY_CONTAINS_PRIDE_OF_FLEET", "$NAME$", same) : "", same));
        });
        ships.forEach(ship -> next.add(entry(ship.name(), ship.type(), ship, ship.pride() ? pride("SHIP_IS_PRIDE_OF_FLEET", "$NAME|H$", List.of(ship)) : "", List.of(ship))));
        return entries = List.copyOf(next);
    }
    private static Entry entry(String name, String type, Row icon, String pride, List<Row> ships) {
        var matcher = TYPE.matcher(icon.icon());
        return new Entry(name, type, matcher.find() ? matcher.group(1) : "unknown", pride, ships.stream().map(Row::id).toList());
    }
    static String pride(String key, String placeholder, List<Row> ships) {
        String name = ships.stream().filter(Row::pride).map(Row::name).findFirst().orElse("");
        return ProtocolTooltip.delayed(text(key).replace(placeholder, placeholder.contains("|H") ? "§H" + name + "§!" : name), "\n\n", text("SHIP_IS_PRIDE_OF_FLEET_DESC"));
    }
}
