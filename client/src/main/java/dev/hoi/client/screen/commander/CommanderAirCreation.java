package dev.hoi.client.screen.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderAirOrganization;
import dev.hoi.client.screen.industry.IndustryProductionTooltips;
import dev.hoi.client.ui.*;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.dialog.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public final class CommanderAirCreation extends CommanderAirDialog {
    private record Wing(String design, int count, int policy) {}
    private static final Sheet SHEET = new Sheet(1000, 515, -450, -390, 947, 10, List.of(new Pane(18, 127, 458, 315, 481, 80), new Pane(514, 127, 458, 315, 977, 80)));
    private static final List<String> MISSIONS = List.of("SUPERIORITY", "CLOSE_AIR_SUPPORT", "INTERCEPTION", "STRATEGIC_BOMBING", "NAVAL_STRIKE", "", "PARADROP", "", "PORT_STRIKE", "LOGISTICS_STRIKE", "AIR_SUPPLY", "", "MINELAYING", "MINESWEEPING", "RECON", "NAVAL_PATROL");
    private static final int DEFAULT_POLICY = 1;
    private final List<Wing> wings = new ArrayList<>();
    private final Map<String, Integer> stock = new HashMap<>();
    private int filter = -1, policy = DEFAULT_POLICY, opened = -1;
    public CommanderAirCreation(DialogView view, Screen parent) { this(view, parent, null); }
    public CommanderAirCreation(DialogView view, Screen parent, Consumer<DialogPayloads.Action> sender) { super(view, parent, sender, SHEET); }
    public static boolean matches(DialogView view) { return view.image().equals("air/creation"); }
    private List<DialogView.Tile> designs() { return view().tiles().stream().filter(tile -> tile.plane() != null).toList(); }
    private List<DialogView.Tile> offered() {
        return designs().stream().filter(tile -> stock.getOrDefault(tile.section(), 0) > 0 && (filter < 0 || tile.plane().category() == filter)).toList();
    }
    private List<Integer> categories() { return designs().stream().map(tile -> tile.plane().category()).distinct().sorted().toList(); }
    private DialogView.Tile design(Wing wing) { return designs().stream().filter(tile -> tile.section().equals(wing.design())).findFirst().orElseThrow(); }
    private long needed() { return wings.stream().mapToLong(wing -> wing.count() * design(wing).plane().manpower()).sum(); }
    private long free() { return view().tiles().stream().filter(tile -> tile.section().equals("manpower")).mapToLong(tile -> Long.parseLong(tile.value())).sum(); }
    private void balance() {
        stock.clear();
        designs().forEach(tile -> stock.put(tile.section(), tile.plane().stock()));
        wings.replaceAll(wing -> {
            int count = Math.min(wing.count(), stock.getOrDefault(wing.design(), 0));
            stock.merge(wing.design(), -count, Integer::sum);
            return new Wing(wing.design(), count, wing.policy());
        });
        if (wings.removeIf(wing -> wing.count() < 1)) opened = -1;
        if (!categories().contains(filter)) filter = -1;
    }
    @Override protected void init() {
        balance();
        super.init();
    }
    @Override int rows(int pane) { return pane == 0 ? offered().size() : wings.size(); }
    @Override void fill() {
        var categories = categories();
        for (int i = 0; i < categories.size(); i++) {
            int category = categories.get(i);
            add("filter/" + category, "", 15 + 90 * (i % 4), 56 + 29 * (i / 4), 90, 29, () -> change(() -> filter = filter == category ? -1 : category));
        }
        for (int i = 0; i < 4; i++) {
            int next = i;
            add("policy/" + i, "", 833 + 28 * i, 65, i < 3 ? 28 : 36, 37, () -> change(() -> {
                policy = next;
                wings.replaceAll(wing -> new Wing(wing.design(), wing.count(), next));
            })).active = !pending && !wings.isEmpty();
        }
        var offered = offered();
        for (int i = 0; i < offered.size(); i++) {
            var tile = offered.get(i);
            add(0, tile.section(), tile.name(), 18, rowY(0, i), 458, 80, () -> change(() -> {
                opened = -1;
                wings.add(new Wing(tile.section(), Math.min(tile.plane().size(), stock.get(tile.section())), policy));
            }));
        }
        for (int i = 0; i < wings.size(); i++) {
            int row = i;
            double y = rowY(1, i);
            if (opened == i) for (int n = 0; n < 4; n++) {
                int next = n;
                add(1, "wing/" + i + "/" + n, "", 793 + 28 * n, y + 23, n < 3 ? 28 : 36, 37, () -> change(() -> {
                    opened = -1;
                    wings.set(row, new Wing(wings.get(row).design(), wings.get(row).count(), next));
                }));
            }
            add(1, "wing/" + i + "/policy", "", 921, y + 21.5, 36, 37, () -> change(() -> opened = opened == row ? -1 : row));
            add(1, "wing/" + i, design(wings.get(i)).name(), 514, y, 458, 80, () -> change(() -> {
                opened = -1;
                wings.remove(wings.stream().map(Wing::design).toList().lastIndexOf(wings.get(row).design()));
            }));
        }
        add("confirm", "", 390, 460, 221, 36, this::confirm).active = !pending && blocked().isEmpty();
    }
    private void change(Runnable change) {
        change.run();
        rebuildWidgets();
    }
    private String blocked() { return wings.isEmpty() ? "AIRWING_CREATE_EMPTY" : needed() > free() ? "AIRWING_CREATE_NO_MANPOWER" : ""; }
    private void confirm() {
        var rows = new ArrayList<String>();
        for (var wing : wings) rows.add("row/" + rows.size() + "/" + CommanderAirOrganization.POLICIES.get(wing.policy()) + "/" + wing.count() + "/" + wing.design().substring(7));
        if (CommanderAirOrganization.create(rows)) onClose();
    }
    @Override String paint(GuiGraphicsExtractor g, int mx, int my) {
        frame.tile(g, ART + "tiled_plain_bg/frame_0", 0, 0, 1000, 515, 64, UiMenuStyle.TILE);
        UiMenuStyle.text(g, font, frame, Tooltips.officerText(view().title()), 340, 22.5, 310, 0, UiMenuStyle.TEXT);
        frame.tile(g, ART + "mini_bg/frame_0", 10, 50, 490, 67, 12, 32);
        frame.tile(g, ART + "mini_bg/frame_0", 500, 50, 490, 67, 12, 32);
        String tip = "";
        var categories = categories();
        for (int i = 0; i < categories.size(); i++) {
            int category = categories.get(i), x = 15 + 90 * (i % 4), y = 56 + 29 * (i / 4);
            var designs = designs().stream().filter(tile -> tile.plane().category() == category).toList();
            frame.art(g, "production/picker/filter_bg", x, y);
            if (filter == category) frame.art(g, "production/picker/filter_highlight", x, y);
            text(g, UiNativeFont.HOI_18MBS, Integer.toString(designs.size()), x + 4, y + 10, 30, -1);
            frame.art(g, ART + "air_overview_plane_strip/frame_" + category, x + 44 - 25.65, y + 16 - 9.45, 51.3, 18.9);
            if (at(mx, my, x, y, 90, 29)) tip = filterTooltip(designs);
        }
        for (int i = 0; i < 4; i++) strip(g, i + (!wings.isEmpty() && policy == i ? 4 : 0), 833 + 28 * i, 65, !wings.isEmpty());
        tip = policyTooltip(tip, mx, my, 833, 65);
        for (int x : new int[]{3, 499}) frame.tile(g, ART + "tiled_window2_1b_border/frame_0", x, 114, 498, 341, 64, UiMenuStyle.TILE);
        var offered = offered();
        clip(g, 0);
        for (int i = 0; i < offered.size(); i++) tip = row(g, offered.get(i), stock.get(offered.get(i).section()), 0, i, tip, mx, my);
        g.disableScissor();
        clip(g, 1);
        for (int i = 0; i < wings.size(); i++) {
            var wing = wings.get(i);
            double y = rowY(1, i);
            tip = row(g, design(wing), wing.count(), 1, i, tip, mx, my);
            strip(g, wing.policy(), 921, y + 21.5, true);
            boolean inside = over(1, mx, my);
            if (inside && at(mx, my, 921, y + 21.5, 36, 37)) tip = policyText(wing.policy());
            if (opened != i) continue;
            frame.tile(g, ART + "equipment_role_selector_tiled_window/frame_0", 789, y + 15, 130, 50, 16, 48);
            for (int n = 0; n < 4; n++) strip(g, n + (wing.policy() == n ? 4 : 0), 793 + 28 * n, y + 23, true);
            if (inside) tip = policyTooltip(at(mx, my, 789, y + 15, 130, 50) ? "" : tip, mx, my, 793, y + 23);
        }
        g.disableScissor();
        frame.art(g, ART + "generic_w_box/frame_0", 638, 465);
        frame.art(g, "commander/equipment/planes", 640, 472);
        text(g, UiNativeFont.HOI_18MBS, Integer.toString(wings.stream().mapToInt(Wing::count).sum()), 675, 479, 60, 0);
        if (at(mx, my, 638, 465, 102, 27)) tip = UiCommandLabels.text("AIR_EQUIPMENT_TOTAL", "");
        frame.art(g, ART + "generic_w_box/frame_0", 758, 465);
        frame.art(g, ART + "manpower_icon/frame_0", 762, 465);
        text(g, UiNativeFont.HOI_18MBS, Long.toString(needed()), 795, 479, 60, 0);
        CountryFlags.draw(g, HudMenuBar.flagTexture(ClientCampaignHud.country()), "small2", frame.x(865), frame.y(465), frame.size(41), frame.size(26));
        if (at(mx, my, 758, 465, 102, 27)) tip = "§H" + UiCommandLabels.text("SERVICE_MANPOWER_HEADER", "") + "§!\n" + UiCommandLabels.text("AIR_SERVICE_MANPOWER_DESC", "");
        String blocked = blocked(), art = "mio/ui/gfx_button_221x34/frame_0";
        frame.art(g, art, 390, 460, blocked.isEmpty());
        UiMenuStyle.text(g, UiNativeFont.HOI_20B.font(), frame, Tooltips.officerText(UiCommandLabels.text("BUTTON_OK", "")), 394, UiAssets.visibleCenter(art, 460, 36), 213, 0, UiMenuStyle.BUTTON);
        if (!blocked.isEmpty() && at(mx, my, 390, 460, 221, 36)) tip = UiCommandLabels.text(blocked, "");
        return tip;
    }
    private String row(GuiGraphicsExtractor g, DialogView.Tile tile, int count, int pane, int index, String tip, int mx, int my) {
        var plane = tile.plane();
        double x = pane == 0 ? 18 : 514, y = rowY(pane, index);
        frame.art(g, "production/picker/land", x, y);
        frame.art(g, tile.icon(), x + 157 - pane, y + 7);
        double carrier = x + (pane == 0 ? 141.5 : 231.5);
        if (plane.carrier()) frame.art(g, ART + "airwing_carrier_icon/frame_0", carrier, y + 51);
        int cell = 0;
        for (int mission = 0; mission < MISSIONS.size(); mission++) if (plane.missions().contains(MISSIONS.get(mission))) {
            frame.art(g, ART + "strategicair_mission_types/frame_" + mission, x + (pane == 0 ? 2 : 5) + 25 * (cell % 6), y + 38 + 19 * (cell / 6), 29.4, 20.3);
            cell++;
        }
        text(g, UiNativeFont.HOI_18MBS, Integer.toString(count), x + 257 - pane, y + 59, 100, 1);
        text(g, UiNativeFont.HOI_16MBS, IndustryEquipmentDesigns.generalName(tile.detail(), tile.value()), x + 9 - pane, y + 31.5, pane == 0 ? 150 : 250, -1);
        text(g, UiNativeFont.HOI_16MBS, tile.name(), x + 12 - pane, y + 11.5, 250, -1);
        if (!over(pane, mx, my) || !at(mx, my, x, y, 458, 80)) return tip;
        if (plane.carrier() && at(mx, my, carrier, y + 51, 25, 22)) return UiCommandLabels.text("AIR_CARRIER_CAPABLE", "");
        var text = new StringBuilder();
        IndustryProductionTooltips.appendStats(text, plane.stats().stream().filter(stat -> !stat.id().equals("manpower")).toList());
        return text.append("\n\n").append(UiCommandLabels.text("SETUP_AIR_WING_MOVE_INFO", "").replace("100", Integer.toString(plane.size()))).toString().strip();
    }
    private void strip(GuiGraphicsExtractor g, int picture, double px, double py, boolean offered) {
        g.pose().pushMatrix();
        g.pose().translate(frame.x(px), frame.y(py));
        g.pose().scale(frame.scale());
        CommanderAirOrganization.strip(g, picture, 0, 0, 36, 37, offered);
        g.pose().popMatrix();
    }
    private String policyTooltip(String tip, int mx, int my, double x, double y) {
        for (int i = 0; i < 4; i++) if (at(mx, my, x + 28 * i, y, i < 3 ? 28 : 36, 37)) return policyText(i);
        return tip;
    }
    private static String policyText(int policy) { return UiCommandLabels.text("AIR_REINFORCE_" + CommanderAirOrganization.POLICIES.get(policy), ""); }
    private static String filterTooltip(List<DialogView.Tile> designs) {
        var counts = new TreeMap<String, Integer>();
        designs.forEach(tile -> counts.merge(tile.value(), 1, Integer::sum));
        return UiCommandLabels.text("CREATE_AIRWING_VIEW_FILTER_DESC", "").replace("$ARCHTYPES$", counts.entrySet().stream()
                .map(type -> UiCommandLabels.text("CREATE_AIRWING_VIEW_FILTER_BREAKDOWN", "").replace("$ARCHTYPE|H$", "§H" + type.getKey() + "§!").replace("$COUNT|H$", "§H" + type.getValue() + "§!"))
                .collect(Collectors.joining(" " + UiCommandLabels.text("AND", ""))));
    }
}
