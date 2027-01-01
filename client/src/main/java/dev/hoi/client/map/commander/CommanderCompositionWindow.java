package dev.hoi.client.map.commander;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.CommanderHudPayloads.Member;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class CommanderCompositionWindow extends CommanderForceWindow {
    static final List<String> HULLS = List.of("carrier", "battleship", "battlecruiser", "heavy_cruiser", "light_cruiser", "destroyer", "submarine");
    private static final int WIDTH = 524, TOP = 109, ROW = 43, LIMIT = 99, LIST_WIDTH = 400, LIST_HEIGHT = 370, LIST_TOP = 48;
    private final Map<String, Integer> targets = new TreeMap<>(Comparator.comparingInt(HULLS::indexOf)), start;
    private boolean choosing;
    private CommanderCompositionWindow(Member member) {
        super(member, WIDTH, 477, 15);
        var navy = member.data() == null ? null : member.data().navy();
        boolean stored = navy != null && Boolean.TRUE.equals(navy.reinforce()) && navy.targets().values().stream().anyMatch(target -> target > 0);
        for (String hull : HULLS) {
            int target = stored ? navy.targets().getOrDefault("unit_hud/navy_" + hull, 0) : count(member, hull);
            if (target > 0) targets.put(hull, Math.min(LIMIT, target));
        }
        start = Map.copyOf(targets);
    }
    static void open(Member member) { show(new CommanderCompositionWindow(member)); }
    static String hullName(String hull) { return text(sprite(hull)); }
    @Override int height() { return 161 + ROW * (targets.size() + 1); }
    @Override boolean contains(double x, double y) { return super.contains(x, y) || overList(x, y); }
    @Override void paint(GuiGraphicsExtractor g, Font font, Member member) {
        frame.tile(g, ART + "tiled_window/frame_0", 0, 0, WIDTH, height(), 64, UiMenuStyle.TILE);
        art(g, "frontend_task_force_composition_editor_upper_bar", 9, 10);
        UiMenuStyle.title(g, UiNativeFont.HOI_20BS.font(), frame, text("TASK_FORCE_COMPOSITION_EDITOR_TITLE"), 20, 30.5, 457, 0, UiMenuStyle.TEXT);
        art(g, "nv_btn_close", 477, 15);
        art(g, "nv_btn_reset", 25, 54);
        art(g, "hold", 55, 54);
        int step = step(), y = TOP;
        String size = step == 1 ? "one" : Integer.toString(step);
        for (var target : targets.entrySet()) {
            art(g, "task_force_comp_unit_bg", 15, y);
            art(g, "hold", 23, y + 8);
            ship(g, sprite(target.getKey()), 65, y + 23);
            frame.art(g, "production/picker/role_any", 165, y + 9, 35 * .865, 36 * .865);
            UiMenuStyle.text(g, UiNativeFont.HOI_18MBS.font(), frame, Tooltips.officerText(hullName(target.getKey())), 211, y + 22.5, 172, -1, UiMenuStyle.TEXT);
            art(g, "subtract_" + size, 387, y + 10);
            var amount = Component.literal(count(member, target.getKey()) + "/" + target.getValue());
            UiMenuStyle.number(g, UiNativeFont.HOI_16MBS.font(), frame, amount, 438.5 - UiMenuStyle.numberWidth(UiNativeFont.HOI_16MBS.font(), frame, amount) / 2, y + 22.5, UiMenuStyle.TEXT);
            art(g, "add_" + size, 465, y + 10);
            y += ROW;
        }
        art(g, "task_force_comp_add_bg", 15, y);
        art(g, "new_regiment_slot", 215, y + 3);
        button(g, text("FE_CANCEL"), 115);
        button(g, "OK", 265);
        if (!choosing) return;
        double x = listX(), list = listY();
        g.nextStratum();
        frame.tile(g, ART + "tiled_window_1b_border/frame_0", x, list, LIST_WIDTH, LIST_HEIGHT, 64, UiMenuStyle.TILE);
        UiMenuStyle.text(g, UiNativeFont.HOI_20BS.font(), frame, Tooltips.officerText(text("NAVAL_SUB_UNIT_DEF_SELECTION_WINDOW_TITLE")), x + 16, list + 27.5, 329, 0, UiMenuStyle.TEXT);
        art(g, "nv_btn_close", x + 345, list + 12);
        for (int n = 0; n < HULLS.size(); n++) {
            double row = list + LIST_TOP + ROW * n;
            art(g, "task_force_comp_small_bg", x + 16, row);
            ship(g, sprite(HULLS.get(n)), x + 31, row + 23);
            frame.art(g, "production/picker/role_any", x + 131, row + 8);
            UiMenuStyle.text(g, UiNativeFont.HOI_18MBS.font(), frame, Tooltips.officerText(hullName(HULLS.get(n))), x + 176, row + 22.5, 185, -1, UiMenuStyle.TEXT);
        }
    }
    @Override String tooltip(double x, double y, Member member) {
        if (overList(x, y)) return at(x, y, listX() + 345, listY() + 12, 31, 31) ? text("CLOSE") : "";
        if (at(x, y, 25, 54, 31, 31)) return text("TASK_FORCE_COMPOSITION_FROM_SELECTED");
        if (at(x, y, 55, 54, 31, 31)) return text("CLEAR_TASK_FORCE_COMPOSITION_TEMPLATE");
        if (at(x, y, 265, buttons(), 148, 36)) return accept(member);
        for (int n = 0; n < targets.size(); n++) {
            int row = TOP + ROW * n;
            if (at(x, y, 165, row + 9, 30, 31)) return text("TASK_FORCE_COMPOSITION_ANY_ROLE");
            for (String way : List.of("SUB", "ADD")) if (at(x, y, way.equals("SUB") ? 387 : 465, row + 10, 26, 26))
                return String.join("\n", text("TASK_FORCE_COMPOSITION_" + way + "_1"), text("TASK_FORCE_COMPOSITION_" + way + "_5"), text("TASK_FORCE_COMPOSITION_" + way + "_10"));
        }
        return "";
    }
    @Override boolean press(double x, double y, Member member) {
        if (overList(x, y)) {
            if (at(x, y, listX() + 345, listY() + 12, 31, 31)) {
                AudioUiSounds.play("ui.close");
                choosing = false;
            }
            for (int n = 0; n < HULLS.size(); n++) if (at(x, y, listX() + 16, listY() + LIST_TOP + ROW * n, 355, ROW)) {
                targets.merge(HULLS.get(n), 1, Math::max);
                choosing = false;
                return clicked();
            }
            return true;
        }
        if (at(x, y, 25, 54, 31, 31)) {
            targets.clear();
            targets.putAll(start);
            return clicked();
        }
        if (at(x, y, 55, 54, 31, 31)) {
            targets.clear();
            return clicked();
        }
        if (at(x, y, 115, buttons(), 148, 36)) {
            reset();
            return clicked();
        }
        if (at(x, y, 265, buttons(), 148, 36)) {
            var values = new ArrayList<>(List.of(force));
            targets.forEach((hull, target) -> values.add(hull.toUpperCase(Locale.ROOT) + "/" + target));
            if (!CommanderOrders.send("NAVAL_SETTING/COMPOSITION", values, List.of())) return true;
            reset();
            return clicked();
        }
        int row = TOP;
        for (String hull : targets.keySet()) {
            if (at(x, y, 23, row + 8, 31, 31)) {
                targets.remove(hull);
                return clicked();
            }
            boolean less = at(x, y, 387, row + 10, 25, 25);
            if (less || at(x, y, 465, row + 10, 26, 26)) {
                targets.computeIfPresent(hull, (key, target) -> Math.clamp(target + (less ? -step() : step()), 0, LIMIT));
                return clicked();
            }
            row += ROW;
        }
        if (!at(x, y, 15, row, 493, ROW)) return false;
        choosing = !choosing;
        return clicked();
    }
    private String accept(Member member) {
        var navy = member.data() == null ? null : member.data().navy();
        var later = new ArrayList<String>();
        if ((navy == null || !Boolean.TRUE.equals(navy.reinforce())) && targets.values().stream().anyMatch(target -> target > 0)) later.add(text("APPLY_TASK_FORCE_COMPOSITION_AUTO_REINFORCE_ON"));
        if (targets.entrySet().stream().anyMatch(target -> target.getValue() < count(member, target.getKey()))) later.add(text("APPLY_TASK_FORCE_COMPOSITION_EXCESS_TO_RESERVE"));
        return ProtocolTooltip.delayed(text("APPLY_TASK_FORCE_COMPOSITION"), "\n\n", String.join("\n\n", later));
    }
    private void button(GuiGraphicsExtractor g, String label, int x) {
        art(g, "button_148x34", x, buttons());
        UiMenuStyle.text(g, UiNativeFont.HOI_16MBS.font(), frame, Tooltips.officerText(label), x + 4, buttons() + 18, 140, 0, UiMenuStyle.BUTTON);
    }
    private int buttons() { return TOP + 2 + ROW * (targets.size() + 1); }
    private boolean overList(double x, double y) { return choosing && at(x, y, listX(), listY(), LIST_WIDTH, LIST_HEIGHT); }
    double listX() {
        double room = (Minecraft.getInstance().getWindow().getGuiScaledWidth() - frame.x()) / frame.scale() - LIST_WIDTH;
        return room >= 516 ? 516 : Math.min(220, room);
    }
    double listY() {
        return Math.min(listX() == 516 ? 1 : 44, (Minecraft.getInstance().getWindow().getGuiScaledHeight() - frame.y()) / frame.scale() - LIST_HEIGHT);
    }
    private static boolean clicked() {
        AudioUiSounds.play("ui.click");
        return true;
    }
    private static int step() { return CommanderPanels.shift() ? 10 : CommanderPanels.control() ? 5 : 1; }
    private static int count(Member member, String hull) { return member.composition().getOrDefault("unit_hud/navy_" + hull, 0); }
    private static String sprite(String hull) { return hull.equals("battlecruiser") ? "battle_cruiser" : hull; }
}
