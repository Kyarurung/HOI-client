package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderHudPayloads.Member;
import dev.hoi.protocol.commander.CommanderHudPayloads.Mode;
import dev.hoi.protocol.commander.CommanderHudPayloads.Open;
import dev.hoi.protocol.commander.CommanderShipPayloads.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class CommanderShipRows {
    private static final LinkedHashSet<String> chosen = new LinkedHashSet<>();
    private static String force = "", token = "", anchor = "";
    private static Force data;
    private static int count;
    private static boolean halving;
    private CommanderShipRows() {}
    static void track(String id, int ships) {
        boolean same = id.equals(force);
        if (same && (id.isEmpty() || ships == count)) return;
        count = ships;
        if (!same) {
            if (!force.isEmpty()) CommanderShipHud.send(new Request(token, Action.CLOSE_LIST, force));
            reset();
            force = id;
            token = UUID.randomUUID().toString();
        }
        if (!id.isEmpty()) CommanderShipHud.send(new Request(token, Action.LIST, id));
    }
    static void accept(Force next) {
        if (!next.token().equals(token) || !next.force().equals(force)) return;
        data = next;
        chosen.retainAll(next.ships().stream().map(Row::id).toList());
        if (halving) half();
    }
    static void reset() { force = ""; anchor = ""; data = null; halving = false; chosen.clear(); }
    static List<Row> rows(String id) { return data == null || !id.equals(force) ? List.of() : data.ships(); }
    static String force() { return force; }
    static List<String> selection() { return List.copyOf(chosen); }
    static void half() {
        halving = data == null;
        if (halving) return;
        var ships = chosen.isEmpty() ? data.ships().stream().map(Row::id).toList() : selection();
        chosen.clear();
        for (int n = 0; n < ships.size(); n += 2) chosen.add(ships.get(n));
    }
    private static void choose(Row ship, boolean twice) {
        var ids = data == null ? List.<String>of() : data.ships().stream().map(Row::id).toList();
        if (!ids.contains(ship.id())) return;
        if (twice) {
            if (!CommanderPanels.shift() && !CommanderPanels.control()) chosen.clear();
            data.ships().stream().filter(row -> row.tooltip().equals(ship.tooltip())).map(Row::id).forEach(chosen::add);
            return;
        }
        if (CommanderPanels.control() && chosen.remove(ship.id())) return;
        if (!CommanderPanels.control() && !CommanderPanels.shift()) chosen.clear();
        if (!CommanderPanels.control() && chosen.contains(anchor)) {
            int from = ids.indexOf(anchor), to = ids.indexOf(ship.id());
            chosen.addAll(ids.subList(Math.min(from, to), Math.max(from, to) + 1));
        }
        chosen.add(ship.id());
        anchor = ship.id();
    }
    static void draw(GuiGraphicsExtractor g, List<CommanderPanels.Hit> out, Member member, Row ship, int y, int color) {
        var frame = new UiMenuStyle.Frame(0, y, 1);
        frame.art(g, "commander/commands/naval_unit_ship_entry/frame_" + (chosen.contains(ship.id()) ? 1 : 0), 0, 0, 493, 47);
        CommanderPanels.verticalProgress(g, "navieslist_bar_org", 7, y + 6, 6, 28, ship.organization());
        CommanderPanels.verticalProgress(g, "navieslist_bar_str", 15, y + 6, 6, 28, ship.strength());
        CommanderPanels.verticalProgress(g, "unit_xp_bar", 144, y + 6, 6, 28, ship.progress());
        int[] size = UiAssets.imageSize(ship.icon());
        double iconY = 25 - size[1] / 2.0;
        frame.art(g, ship.icon(), 25, iconY);
        frame.art(g, "commander/commands/unit_level/frame_" + ship.level(), 109, 8, 27, 27);
        if (ship.pride()) {
            frame.art(g, "commander/commands/nv_icon_pride/frame_0", 83, 8, 32 * .8, 30 * .8);
            out.add(hit(frame, 83, 8, 32 * .8, 30 * .8, CommanderShipTransferWindow.pride("SHIP_IS_PRIDE_OF_FLEET", "$NAME|H$", List.of(ship)), () -> {}, "", "ship_pride/" + ship.id()));
        }
        String activity = member.data() == null || member.data().navy() == null ? "" : member.data().navy().activityIcon();
        if (!activity.isEmpty()) frame.art(g, "commander/commands/" + activity + "/frame_0", 154, 11, 24, 24);
        boolean refit = ship.refit() || !ship.refitCancel().isEmpty();
        if (refit) frame.art(g, "commander/commands/nv_btn_refit_ship/frame_" + (ship.refit() ? 0 : 1), 448, 4, 37, 37);
        else UiAssets.drawTinted(g, member.icon(), 450, y + 8, 33, 32, color);
        text(g, UiNativeFont.HOI_18MBS, frame, ship.name(), 3);
        text(g, UiNativeFont.HOI_18, frame, ship.type(), 21);
        out.add(hit(frame, 23, 2, 84, 43, data.label("CLICK_NAVY_SEE_DETAILS"), () -> CommanderShipHud.open(ship.id()), "ui.click", "ship_details/" + ship.id()));
        java.util.function.BiConsumer<Integer, Boolean> gesture = (button, twice) -> {
            if (button == InputConstants.MOUSE_BUTTON_LEFT) choose(ship, twice);
            else CommanderShipHud.send(new Request(UUID.randomUUID().toString(), Action.FOCUS, ship.id()));
        };
        out.add(hit(frame, 5, 4, 9, 34, ship.organizationTooltip(), () -> {}, gesture, "ui.fleet.select", "ship_organization/" + ship.id()));
        out.add(hit(frame, 14, 4, 9, 34, ship.strengthTooltip(), () -> {}, gesture, "ui.fleet.select", "ship_strength/" + ship.id()));
        if (refit) out.add(hit(frame, 448, 4, 37, 37, ship.refit() ? data.label("SHIP_REFIT_UPGRADE_TOOLTIP") : ship.refitCancel(),
                () -> CommanderHud.open(ship.refit() ? new Open(Mode.NAVAL_ORGANIZE, "REFIT", List.of("ship/" + ship.id())) : new Open(Mode.NAVAL_ORGANIZE, "REFIT_REMOVE", List.of("line/refit/" + ship.id()))), "ui.click", "ship_refit/" + ship.id()));
        out.add(hit(frame, 0, 0, 493, 41, ship.tooltip(), () -> {}, gesture, "ui.fleet.select", "ship_row/" + ship.id()));
    }
    private static void text(GuiGraphicsExtractor g, UiNativeFont face, UiMenuStyle.Frame frame, String value, double y) {
        var font = face.font();
        var line = net.minecraft.locale.Language.getInstance().getVisualOrder(Tooltips.officerText(value));
        float scale = UiText.scale(font) / CommanderPanels.sourceUnit(g);
        UiText.marquee(g, font, line, frame.x(184), UiText.centeredY(font, line, frame.y(y), frame.size(18), scale), frame.size(262), scale, UiMenuStyle.TEXT, false, -1);
    }
    private static CommanderPanels.Hit hit(UiMenuStyle.Frame frame, double x, double y, double w, double h, String tip, Runnable action, String sound, String icon) {
        return hit(frame, x, y, w, h, tip, action, null, sound, icon);
    }
    private static CommanderPanels.Hit hit(UiMenuStyle.Frame frame, double x, double y, double w, double h, String tip, Runnable action, java.util.function.BiConsumer<Integer, Boolean> gesture, String sound, String icon) {
        int left = frame.ix(x), top = frame.iy(y);
        return new CommanderPanels.Hit(left, top, frame.ix(x + w) - left, frame.iy(y + h) - top, tip, action, gesture, sound, icon);
    }
}
