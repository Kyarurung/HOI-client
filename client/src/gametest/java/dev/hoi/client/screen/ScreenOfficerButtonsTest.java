package dev.hoi.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.screen.commander.CommanderOfficerRoster;
import dev.hoi.client.screen.commander.CommanderRoster;
import dev.hoi.client.screen.commander.CommanderRosterNumbersTest;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.hud.HudMenuGlowTest;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderHudPayloads.Mode;
import dev.hoi.protocol.commander.CommanderHudPayloads.Open;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class ScreenOfficerButtonsTest {
    private static final List<String> IDS = List.of("army", "division", "navy", "naval_headquarters");
    private ScreenOfficerButtonsTest() {}
    public static void run(ClientGameTestContext game) {
        int previous = game.computeOnClient(client -> client.options.guiScale().get());
        var requests = new ArrayList<Open>();
        try {
            observe(game, requests::add);
            game.getInput().resizeWindow(2560, 1440);
            game.runOnClient(client -> client.options.guiScale().set(2));
            String suffix = "-2560x1440";
            buttons(game, requests, suffix);
            headquarters(game, suffix);
            rosters(game, suffix);
            numbers(game, suffix);
        } catch (IOException missing) {
            throw new AssertionError("Officer corps server fixture unavailable", missing);
        } finally {
            observe(game, null);
            game.runOnClient(client -> { DialogCoordinator.reset(); client.options.guiScale().set(previous); });
            game.setScreen(() -> null);
        }
    }
    private static void buttons(ClientGameTestContext game, List<Open> requests, String suffix) throws IOException {
        var view = menu("kor-officer-corps");
        var screen = open(game, view);
        game.takeScreenshot("hoi-officer-buttons" + suffix);
        var opens = Map.of("army", new Open(Mode.ASSIGN_ARMY, ""), "division", new Open(Mode.FIELD_OFFICERS, "", List.of("none")), "navy", new Open(Mode.NAVY_FLEET, ""));
        for (String id : IDS) {
            var entry = entry(view, id);
            check(entry.value().equals("0"), "No badge is counted at the start: " + id);
            double[] at = game.computeOnClient(client -> centre(screen, entry.name()));
            hover(game, at, 2);
            check(game.computeOnClient(client -> screen.hoveredOfficerTooltip()).equals(entry.detail()) && TooltipDelay.delayed(entry.detail()), "The button shows its original tooltip: " + id);
            game.takeScreenshot("hoi-officer-button-" + id + "-hover" + suffix);
            hover(game, at, 30);
            game.takeScreenshot("hoi-officer-button-" + id + "-tooltip" + suffix);
            requests.clear();
            game.runOnClient(client -> {
                press(screen, at, InputConstants.MOUSE_BUTTON_RIGHT);
                check(requests.isEmpty() && screen.navalHeadquarters() == null, "The right button opens nothing: " + id);
                press(screen, at, InputConstants.MOUSE_BUTTON_LEFT);
                if (opens.containsKey(id)) check(requests.equals(List.of(opens.get(id))) && screen.navalHeadquarters() == null, "The button asks for its own list: " + requests);
                else {
                    check(requests.isEmpty() && screen.navalHeadquarters() != null, "The headquarters need no request");
                    screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
                    check(screen.navalHeadquarters() == null && client.gui.screen() == screen, "Escape closes only the headquarters");
                }
            });
        }
        game.runOnClient(client -> {
            var before = IDS.stream().map(id -> centre(screen, entry(view, id).name())).toList();
            screen.mouseScrolled(100, 300, 0, -2);
            for (int i = 0; i < IDS.size(); i++) check(Arrays.equals(before.get(i), centre(screen, entry(view, IDS.get(i)).name())), "The whole officer corps fits, so the wheel moves no button: " + IDS.get(i));
        });
        var cited = menu("kor-officer-corps-cited");
        var badge = open(game, cited);
        check(entry(cited, "division").value().equals("1") && entry(cited, "division").detail().endsWith("\n§e1§r개 사단이 훈장을 받았습니다."), "One cited division is counted");
        game.takeScreenshot("hoi-officer-buttons-cited" + suffix);
        double[] at = game.computeOnClient(client -> centre(badge, entry(cited, "division").name()));
        hover(game, at, 30);
        game.takeScreenshot("hoi-officer-button-division-cited" + suffix);
    }
    private static void headquarters(ClientGameTestContext game, String suffix) throws IOException {
        var view = menu("kor-officer-corps");
        var screen = open(game, view);
        game.runOnClient(client -> press(screen, centre(screen, entry(view, "naval_headquarters").name()), InputConstants.MOUSE_BUTTON_LEFT));
        game.waitTicks(3);
        game.takeScreenshot("hoi-officer-window-naval-headquarters" + suffix);
        game.runOnClient(client -> {
            var window = screen.navalHeadquarters(); var frame = window.frame();
            check(frame.x(576) <= screen.width + .5 && frame.y(607) <= screen.height + .5 && screen.covers(frame.x(200), frame.y(300)), "The headquarters stay inside the screen");
            check(window.source(frame.x(288), frame.y(76), key -> label(view, key)).equals(label(view, "NAVAL_HEADQUARTER_ACTIVE_TT")) && !label(view, "NAVAL_HEADQUARTER_ACTIVE_TT").isBlank(), "The assigned count shows its original tooltip");
            check(!label(view, "NAVAL_HEADQIARTER_HEADER").isBlank() && label(view, "NAVAL_HEADQUARTER_ACTIVE").contains("0") && label(view, "NAVAL_HEADQUARTER_ACTIVE").contains("3"), "The empty window keeps its original text: " + label(view, "NAVAL_HEADQUARTER_ACTIVE"));
            check(screen.mouseScrolled(frame.x(200), frame.y(300), 0, -2), "The window takes the wheel");
            press(screen, new double[]{frame.x(200), frame.y(300)}, InputConstants.MOUSE_BUTTON_LEFT);
            check(screen.navalHeadquarters() == window, "The empty list has nothing to press");
            press(screen, new double[]{frame.x(549), frame.y(26)}, InputConstants.MOUSE_BUTTON_LEFT);
            check(screen.navalHeadquarters() == null, "The close button closes the headquarters");
        });
    }
    private static void rosters(ClientGameTestContext game, String suffix) throws IOException {
        var menu = menu("kor-officer-corps");
        for (String name : List.of("commander", "officer", "admiral")) {
            var screen = open(game, menu);
            var view = new DialogPayloads.Show(Files.readString(fixture("kor-" + name + "-roster")), true).view().issued(UUID.randomUUID().toString(), 7);
            game.runOnClient(client -> { DialogCoordinator.reset(); DialogCoordinator.receive(DialogPayloads.Show.of(view, true)); });
            game.waitTicks(3);
            away(game);
            var shot = HudMenuGlowTest.read(game, "hoi-officer-window-" + name + suffix);
            game.runOnClient(client -> check(searchFace(client.gui.screen()) == UiNativeFont.VCR02_18, "The search box uses its original font: " + name));
            if (name.equals("officer")) {
                game.runOnClient(client -> check(client.gui.screen() instanceof CommanderOfficerRoster roster && roster.backdrop() == screen && roster.covers(270, 41) && !roster.covers(269, 41) && !roster.covers(270, 39), "The officers open at their original place beside the officer corps"));
                continue;
            }
            game.runOnClient(client -> check(client.gui.screen() instanceof CommanderRoster roster && roster.backdrop() == screen, "The list opens beside the officer corps: " + client.gui.screen()));
            for (int row = 0; row < 4; row++) CommanderRosterNumbersTest.levels(shot, 552, 156 + row * 98);
            var sent = new ArrayList<DialogPayloads.Action>();
            var roster = game.computeOnClient(client -> new CommanderRoster(view, screen, sent::add));
            game.setScreen(() -> roster);
            game.waitTicks(2);
            game.runOnClient(client -> {
                check(roster.covers(270, 41) && !roster.covers(269, 41) && !roster.covers(270, 39), "The list keeps its original place");
                var tiles = view.tiles().stream().filter(tile -> tile.leader() != null).toList();
                var row = tiles.stream().map(tile -> widget(roster, tile.name())).filter(Objects::nonNull).findFirst().orElseThrow();
                check(!row.active, "A row without an army has nothing to assign");
                press(roster, new double[]{row.getX() + 150, row.getY() + 3}, InputConstants.MOUSE_BUTTON_LEFT);
                check(sent.isEmpty(), "A row without an army sends nothing: " + sent);
                var remove = roster.choiceButton("remove");
                check(name.equals("commander") ? remove == null : remove != null && remove.active, "Only the admiral list keeps the unassign button");
                String officers = name.equals("commander") ? "officers" : "captains";
                check(roster.choiceButton(officers) != null && roster.choiceButton(officers).active, "The list keeps the way to its officers");
                press(roster, name.equals("commander") ? centre(roster.choiceButton(officers)) : centre(remove), InputConstants.MOUSE_BUTTON_LEFT);
                check(sent.size() == 1 && sent.getFirst().choice().equals(name.equals("commander") ? officers : "remove"), "The button sends its issued choice: " + sent);
            });
        }
    }
    private static UiNativeFont searchFace(Screen screen) {
        try {
            var field = EditBox.class.getDeclaredField("font"); field.setAccessible(true);
            return UiNativeFont.of((Font)field.get(screen.children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow()));
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static void numbers(ClientGameTestContext game, String suffix) throws IOException {
        var menu = menu("kor-officer-corps");
        var widths = new HashMap<String, Integer>();
        for (String name : List.of("officer", "admiral", "commander")) for (String number : List.of("5", "24", "200")) {
            open(game, menu);
            String source = Files.readString(fixture("kor-" + name + "-roster")), changed = source.replaceAll("\"(capacity|experience)\":[0-9.]+", "\"$1\":" + number);
            var view = new DialogPayloads.Show(changed, true).view().issued(UUID.randomUUID().toString(), 7);
            game.runOnClient(client -> { DialogCoordinator.reset(); DialogCoordinator.receive(DialogPayloads.Show.of(view, true)); });
            away(game);
            var shot = HudMenuGlowTest.read(game, "hoi-officer-window-" + name + "-" + number + suffix);
            for (int row = 0; row < 4; row++) widths.put(number, CommanderRosterNumbersTest.centred(shot, number, 552, 156 + row * 98, name.equals("admiral") ? 467 : 468, name.equals("officer") ? 0 : widths.get(number)));
        }
    }
    private static ScreenMenu open(ClientGameTestContext game, MenuView view) {
        var screen = game.computeOnClient(client -> new ScreenMenu(view, MenuTab.OFFICER_CORPS, () -> {}));
        game.setScreen(() -> screen);
        away(game);
        return screen;
    }
    private static void away(ClientGameTestContext game) {
        int[] size = game.computeOnClient(client -> new int[]{client.getWindow().getWidth(), client.getWindow().getHeight()});
        game.getInput().setCursorPos(size[0] - 5, size[1] - 5);
        game.waitTicks(3);
    }
    private static void hover(ClientGameTestContext game, double[] at, int ticks) { game.getInput().setCursorPos(at[0] * 2, at[1] * 2); game.waitTicks(ticks); }
    private static void press(Screen screen, double[] at, int button) {
        var event = new MouseButtonEvent(at[0], at[1], new MouseButtonInfo(button, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static AbstractWidget widget(Screen screen, String label) {
        return screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(child -> child.getMessage().getString().equals(label)).findFirst().orElse(null);
    }
    private static double[] centre(Screen screen, String label) {
        var widget = widget(screen, label);
        check(widget != null && widget.active && widget.getWidth() >= 61 && widget.getHeight() >= 17, "The button is whole and clickable: " + label);
        return centre(widget);
    }
    private static double[] centre(AbstractWidget widget) { return new double[]{widget.getX() + widget.getWidth() / 2., widget.getY() + widget.getHeight() / 2.}; }
    private static MenuView.Entry entry(MenuView view, String id) { return entries(view).filter(entry -> entry.icon().equals("officer/roster/" + id)).findFirst().orElseThrow(); }
    private static String label(MenuView view, String key) { return entries(view).filter(entry -> entry.icon().equals("officer/roster_label") && entry.name().equals(key)).findFirst().orElseThrow().detail(); }
    private static java.util.stream.Stream<MenuView.Entry> entries(MenuView view) { return view.page(MenuTab.OFFICER_CORPS).sections().stream().filter(section -> section.icon().equals("army_hq")).flatMap(section -> section.entries().stream()); }
    private static Path fixture(String name) { return Path.of(System.getenv("HOI_COMMANDER_PREVIEW"), name + ".json"); }
    private static MenuView menu(String name) throws IOException { return new MenuPayloads.OpenScreen(Files.readString(fixture(name))).view(); }
    private static void observe(ClientGameTestContext game, Consumer<Open> observer) {
        game.runOnClient(client -> {
            try {
                var field = CommanderHud.class.getDeclaredField("requestObserver");
                field.setAccessible(true);
                field.set(null, observer);
            } catch (ReflectiveOperationException changed) { throw new AssertionError(changed); }
        });
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
