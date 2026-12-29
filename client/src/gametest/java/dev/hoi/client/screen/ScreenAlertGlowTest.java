package dev.hoi.client.screen;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiGlowTest;
import dev.hoi.client.ui.hud.HudMenuGlowTest;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;

public final class ScreenAlertGlowTest {
    static final int STATS = 47;
    private static final String GLOW = "doctrine/gfx_ongoing_generic_glow_yellow", SPIRIT_GLOW = "officer/spirit/ui/glow";
    private static final List<String> VACANT_ADVISORS = List.of("politics/high_command", "politics/navy_chief", "politics/army_chief", "politics/air_chief");
    record Cell(String icon, int index, MenuView.Entry entry, int[] box) {
        boolean spirit() { return Set.of("army", "navy", "air").contains(icon) && index > 1; }
        double[] glow() {
            if (spirit()) return new double[]{box[0] + 75.6 - 71.55, box[1] + 31.5 - 51.75, 143.1, 103.5};
            int[] picture = picture();
            return new double[]{picture[0] + (picture[2] - 91.65) / 2, picture[1] + (picture[3] - 74.75) / 2, 91.65, 74.75};
        }
        int[] area() { double[] glow = glow(); return new int[]{(int)glow[0], (int)glow[1], (int)glow[2], (int)glow[3]}; }
        int[] picture() { return spirit() ? new int[]{box[0] + 36, box[1] - 21, 84, 87} : icon.equals("high_command") || Set.of("army", "navy", "air").contains(icon) ? new int[]{box[0], box[1], 68, 68} : box; }
    }
    private ScreenAlertGlowTest() {}
    public static void run(ClientGameTestContext context) {
        String directory = System.getenv("HOI_OFFICER_PREVIEW");
        if (directory == null) return;
        var previous = context.computeOnClient(client -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        try {
            var initial = view(directory, "kor-initial");
            var ready = view(directory, "kor-ready");
            var full = view(directory, "kor-full");
            window(context, MenuTab.POLITICS, "politics", initial, ready, full);
            window(context, MenuTab.OFFICER_CORPS, "officer", initial, ready, full);
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> { UiGlow.hold(0); ClientCampaignHud.accept(previous); });
            context.getInput().resizeWindow(1600, 1000);
        }
    }
    static MenuView view(String directory, String name) {
        try { return new MenuPayloads.OpenScreen(Files.readString(Path.of(directory, name + ".json"))).view(); }
        catch (IOException failure) { throw new AssertionError(failure); }
    }
    static List<Cell> open(ClientGameTestContext context, MenuView view, MenuTab tab) {
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of(view.country(), view.hud())));
        context.setScreen(() -> new ScreenMenu(view, tab, () -> {}));
        context.getInput().setCursorPos(2400, 1300);
        context.waitTicks(3);
        return cells(context, view, tab);
    }
    static List<Cell> cells(ClientGameTestContext context, MenuView view, MenuTab tab) {
        return context.computeOnClient(client -> {
            var widgets = new ArrayList<AbstractWidget>();
            for (var child : client.gui.screen().children()) if (child instanceof AbstractWidget widget) widgets.add(widget);
            var cells = new ArrayList<Cell>();
            for (var section : view.page(tab).sections()) for (int i = 0; i < section.entries().size(); i++) {
                var entry = section.entries().get(i);
                var widget = widgets.stream().filter(each -> each.getMessage().getString().equals(entry.name() + " · " + entry.value())).findFirst().orElse(null);
                if (widget == null) continue;
                widgets.remove(widget);
                cells.add(new Cell(section.icon(), i, entry, new int[]{widget.getX() * 2, widget.getY() * 2, widget.getWidth() * 2, widget.getHeight() * 2}));
            }
            return cells;
        });
    }
    private static void window(ClientGameTestContext context, MenuTab tab, String name, MenuView initial, MenuView ready, MenuView full) {
        var idle = open(context, initial, tab);
        if (idle.stream().anyMatch(cell -> cell.entry().alert())) throw new AssertionError("Nothing can be paid at the start: " + name);
        var plain = HudMenuGlowTest.read(context, "hoi-" + name + "-glow-off-gui2");
        badges(context, tab, name, idle, plain);
        var cells = open(context, ready, tab);
        var glowing = cells.stream().filter(cell -> cell.entry().alert()).toList();
        if (tab == MenuTab.POLITICS ? glowing.stream().noneMatch(cell -> cell.icon().endsWith("_laws")) || glowing.stream().filter(cell -> cell.icon().equals("military_staff")).count() != 6 : glowing.size() != 14)
            throw new AssertionError("The server lights the cells that can be paid: " + name + " " + glowing);
        var shots = UiGlowTest.cycle(context, "hoi-" + name + "-glow", GLOW, 1, glowing.stream().map(Cell::area).toList());
        for (int half = 0; half < shots.size(); half++) for (var row : rows(glowing)) {
            var glow = UiGlowTest.glow(context, row.getFirst().spirit() ? SPIRIT_GLOW : GLOW, half / 2.);
            var fit = UiGlowTest.fit(plain, shots.get(half), glow, row.stream().map(Cell::glow).toList(), cells.stream().map(Cell::picture).toList());
            String measured = name + " " + row.getFirst().entry().name() + " at " + half / 2. + " s: " + fit;
            System.out.println("CELL_GLOW " + measured);
            if (Math.abs(fit.x()) > 1 || Math.abs(fit.y()) > 1 || fit.error() > 4) throw new AssertionError("The glow leaves the centre of its picture: " + measured);
        }
        for (var cell : glowing) if (VACANT_ADVISORS.contains(cell.entry().icon())) for (var shot : shots) {
            int changed = UiGlowTest.changed(plain, shot, new int[]{cell.box()[0] + 18, cell.box()[1] + 14, 36, 40});
            if (changed != 0) throw new AssertionError("Every glow of a row stays behind its pictures: " + name + " " + cell.entry().name() + " " + changed);
        }
        quiet(tab, name, cells, plain, shots);
        var filled = open(context, full, tab);
        var before = HudMenuGlowTest.read(context, "hoi-" + name + "-glow-filled-gui2");
        context.runOnClient(client -> UiGlow.hold(1000));
        context.waitTicks(2);
        var after = HudMenuGlowTest.read(context, "hoi-" + name + "-glow-filled-1000ms-gui2");
        context.runOnClient(client -> UiGlow.hold(0));
        quiet(tab, name + " filled", filled, before, List.of(after));
        for (var cell : filled) if ((cell.icon().equals("military_staff") || tab == MenuTab.OFFICER_CORPS) && cell.entry().alert()) throw new AssertionError("A filled slot does not glow: " + cell);
    }
    private static void badges(ClientGameTestContext context, MenuTab tab, String name, List<Cell> cells, BufferedImage shot) {
        var vacant = cells.stream().filter(cell -> VACANT_ADVISORS.contains(cell.entry().icon())).toList();
        if (vacant.size() != 6) throw new AssertionError("The server leaves the six advisor cells vacant: " + name + " " + vacant);
        for (var cell : vacant) {
            int type = VACANT_ADVISORS.indexOf(cell.entry().icon());
            int x = tab == MenuTab.POLITICS || type == 0 ? 29 : 28, y = tab == MenuTab.POLITICS ? 32 : type == 0 ? 30 : 31;
            var picture = UiGlowTest.picture(context, cell.entry().icon());
            var badge = UiGlowTest.picture(context, "officer/spirit/ui/advisor_type/frame_" + type);
            var shown = UiGlowTest.crop(shot, new int[]{cell.box()[0] + x, cell.box()[1] + y, 28, 28});
            double with = Double.MAX_VALUE, without = Double.MAX_VALUE;
            for (int dy = -2; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) {
                var expected = new BufferedImage(28, 28, BufferedImage.TYPE_INT_RGB);
                UiGlowTest.layer(expected, picture, dx / 2. - x, dy / 2. - y, picture.width(), picture.height());
                without = Math.min(without, UiGlowTest.error(expected, shown, List.of()));
                UiGlowTest.layer(expected, badge, dx / 2., dy / 2., 28, 28);
                with = Math.min(with, UiGlowTest.error(expected, shown, List.of()));
            }
            System.out.println("ADVISOR_BADGE " + name + " " + cell.entry().name() + " with=" + with + " without=" + without);
            if (with > 3 || without < 2 * with) throw new AssertionError("A vacant advisor cell carries its original badge: " + name + " " + cell.entry().name() + " with " + with + " without " + without);
        }
    }
    private static Collection<List<Cell>> rows(List<Cell> glowing) {
        var rows = new LinkedHashMap<String, List<Cell>>();
        for (var cell : glowing) rows.computeIfAbsent(cell.icon() + (Set.of("army", "navy", "air").contains(cell.icon()) ? cell.index() : "") + "/" + cell.box()[1], ignored -> new ArrayList<>()).add(cell);
        return rows.values();
    }
    private static void quiet(MenuTab tab, String name, List<Cell> cells, BufferedImage plain, List<BufferedImage> shots) {
        for (var cell : cells) {
            if (cell.entry().alert()) continue;
            int[] area = tab == MenuTab.POLITICS ? new int[]{cell.box()[0] + 1, cell.box()[1] + 1, cell.box()[2] - 2, cell.box()[3] - 2} : new int[]{cell.box()[0] + 4, cell.box()[1], Math.min(cell.box()[2], 68) - 18, Math.min(cell.box()[3], 60)};
            for (var shot : shots) {
                int changed = UiGlowTest.changed(plain, shot, area);
                if (changed != 0) throw new AssertionError("A cell that cannot be changed glows: " + name + " " + cell.entry().name() + " " + changed);
            }
        }
    }
}
