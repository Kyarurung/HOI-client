package dev.hoi.client.map.commander;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads.Assessment;
import dev.hoi.protocol.commander.CommanderOrderPayloads.Command;
import dev.hoi.protocol.commander.CommanderOrderPayloads.Context;
import dev.hoi.protocol.commander.CommanderOrderPayloads.Decision;
import dev.hoi.protocol.commander.CommanderShipPayloads.Action;
import dev.hoi.protocol.commander.CommanderShipPayloads.Force;
import dev.hoi.protocol.commander.CommanderShipPayloads.ForceSnapshot;
import dev.hoi.protocol.commander.CommanderShipPayloads.Request;
import dev.hoi.protocol.commander.CommanderShipPayloads.Row;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

final class CommanderNavalOrganizationTest {
    private static final List<Command> commands = new ArrayList<>();
    private static final List<Open> opens = new ArrayList<>();
    private static final List<Request> requests = new ArrayList<>();
    private static String json, token;
    private static long revision;
    private CommanderNavalOrganizationTest() {}
    private static Map<String, Decision> decisions() {
        return Stream.of("CREATE", "SELECT_HALF", "RESERVE", "DELETE", "SPLIT", "MERGE", "AUTO_ORGANIZE").collect(Collectors.toMap(tool -> "NAVAL_TB/" + tool, tool -> new Decision(true, false, "", tool.equals("RESERVE") ? UiCommandLabels.text("SET_TASK_FORCES_AS_RESERVE_FLEET", "missing") : "")));
    }
    private static View view(String force, int ships) {
        var root = JsonParser.parseString(json).getAsJsonObject();
        for (var card : root.getAsJsonArray("cards")) for (var member : card.getAsJsonObject().getAsJsonObject("panel").getAsJsonArray("members"))
            if (member.getAsJsonObject().get("id").getAsString().equals(force)) member.getAsJsonObject().add("composition", JsonParser.parseString("{\"unit_hud/navy_heavy_cruiser\":" + ships + "}"));
        return new Snapshot(root.toString()).view();
    }
    private static Card fleet(String name) { return view("", 0).cards().stream().filter(card -> card.name().equals(name)).findFirst().orElseThrow(); }
    private static void context(Minecraft client) { CommanderOrders.accept(new Context(token, ++revision, "KOR", client.level.dimension().identifier().toString(), "")); }
    private static void accept(Minecraft client, View view) { CommanderHud.accept(new View(view.country(), client.level.dimension().identifier().toString(), view.branch(), view.cards(), view.wings(), true, view.theaters())); }
    private static void show(ClientGameTestContext game, MenuView menu, int[] size, View view, String fleet) {
        commands.clear();
        opens.clear();
        requests.clear();
        token = UUID.randomUUID().toString();
        game.getInput().resizeWindow(size[0], size[1]);
        game.runOnClient(client -> {
            client.options.guiScale().set(2);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
            CommanderOrders.reset();
            CommanderHud.reset();
            CommanderUnitHud.reset();
            CommanderHud.requestObserver = opens::add;
            CommanderShipHud.requestObserver = requests::add;
            CommanderOrders.selectionObserver = selection -> {};
            CommanderOrders.commandObserver = commands::add;
            CommanderAvailability.queryObserver = query -> CommanderAvailability.accept(new Assessment(query.token(), query.revision(), query.sequence(), query.request(), decisions()));
            accept(client, view);
            context(client);
            CommanderPanels.select(fleet, false);
        });
        game.setScreen(MapCursor::new);
        game.getInput().setCursorPos(size[0] - 30, 90);
        game.waitTicks(3);
    }
    private static void ships(ClientGameTestContext game, Force source, String force, List<Row> rows) {
        game.runOnClient(client -> {
            var request = requests.getLast();
            check(request.action() == Action.LIST && request.target().equals(force), "The ships of the task force must be asked for: " + requests);
            CommanderShipRows.accept(new Force(request.token(), force, rows, source.labels(), ""));
        });
        game.waitTicks(3);
    }
    private static void ordered(ClientGameTestContext game, String action, List<String> values) {
        game.runOnClient(client -> {
            check(client.gui.screen() instanceof MapCursor && opens.isEmpty() && commands.size() == 1 && commands.getFirst().action().equals(action) && commands.getFirst().selection().equals(values), "One step must send exactly " + action + " " + values + ": " + commands + " " + opens + " " + client.gui.screen());
            commands.clear();
            context(client);
        });
        game.waitTicks(2);
    }
    private static void silent(ClientGameTestContext game, String message) { game.runOnClient(client -> check(commands.isEmpty() && opens.isEmpty(), message + ": " + commands + " " + opens)); }
    private static void question(ClientGameTestContext game, String key, List<String> names) {
        game.runOnClient(client -> check(client.gui.screen() instanceof CommanderConfirmation question && question.view().title().equals(UiCommandLabels.text(key + "_HEADER", "missing")) && names.stream().allMatch(name -> question.view().body().contains("§H" + name + "§!")) && !question.view().body().contains("$"), "The original question must open: " + client.gui.screen()));
        silent(game, "The question itself must not order anything");
    }
    private static void point(ClientGameTestContext game, double x, double y, int button) {
        var at = game.computeOnClient(client -> { var frame = CommanderForceWindow.window().frame; return new double[]{frame.x(x), frame.y(y)}; });
        CommanderAirOrganizationTest.click(game, at[0], at[1], button);
    }
    private static void press(ClientGameTestContext game, double x, double y) { point(game, x, y, InputConstants.MOUSE_BUTTON_LEFT); }
    private static void entry(ClientGameTestContext game, int row) { press(game, 262, 41 + 48 * row + 23); }
    private static void card(ClientGameTestContext game, String fleet, int button) {
        var box = game.computeOnClient(client -> CommanderHud.boxes().stream().filter(b -> fleet.isEmpty() ? b.request() == null && b.tip().equals(CommanderNavalOrganization.createFleetTooltip()) : b.request() != null && b.request().mode() == Mode.NAVY_FLEET && b.request().target().equals(fleet)).findFirst().orElseThrow());
        CommanderAirOrganizationTest.click(game, box.x() + box.width() / 2.0, box.y() + box.height() / 2.0, button);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static void transfer(ClientGameTestContext game, MenuView menu, int[] size, Force source) {
        var fleet = fleet("7th Maritime Task Flotilla");
        String force = source.force();
        show(game, menu, size, view(force, source.ships().size()), fleet.id());
        CommanderAirOrganizationTest.left(game, "naval_force_select/" + force);
        CommanderAirOrganizationTest.left(game, "naval_tool_CREATE");
        game.runOnClient(client -> check(CommanderForceWindow.window() instanceof CommanderShipTransferWindow && !CommanderForceWindow.covers(client.getWindow().getGuiScaledWidth() / 2.0, client.getWindow().getGuiScaledHeight() / 2.0), "The ship choice must wait for its ships: " + CommanderForceWindow.window() + " " + CommanderPanels.commandSelection() + " " + CommanderShipRows.selection() + " " + commands));
        ships(game, source, force, source.ships());
        silent(game, "Opening the ship choice must not order anything");
        game.runOnClient(client -> check(CommanderForceWindow.covers(client.getWindow().getGuiScaledWidth() / 2.0, client.getWindow().getGuiScaledHeight() / 2.0), "The ship choice must open in the middle of the screen"));
        game.takeScreenshot("hoi-naval-ship-choice-" + size[0] + "x" + size[1] + "-gui2");
        CommanderAirOrganizationTest.HEARD.clear();
        point(game, 262, 41 + 48 * 2 + 23, InputConstants.MOUSE_BUTTON_RIGHT);
        silent(game, "A right click in the ship choice must do nothing");
        entry(game, 2);
        String first = source.ships().get(0).id(), second = source.ships().get(1).id();
        ordered(game, "NAVAL_TB/CREATE", List.of(force, "ship/" + first));
        CommanderAirOrganizationTest.sounds(game, List.of("ui.click"), "Choosing a ship clicks once");
        game.runOnClient(client -> accept(client, view(force, source.ships().size() - 1)));
        game.waitTicks(3);
        entry(game, 2);
        silent(game, "No ship may move before the new list came");
        ships(game, source, force, source.ships().subList(1, source.ships().size()));
        entry(game, 2);
        ordered(game, "NAVAL_TB/JOIN", List.of("to/ship/" + first, force, "ship/" + second));
        press(game, 476 + 15, 12 + 15);
        game.runOnClient(client -> check(CommanderForceWindow.window() == null && CommanderPanels.commandSelection().equals(List.of("navy/" + force)), "The close button must only close the ship choice"));
        var same = source.ships().subList(2, 5);
        show(game, menu, size, view(force, same.size()), fleet.id());
        CommanderAirOrganizationTest.left(game, "naval_force_select/" + force);
        ships(game, source, force, same);
        CommanderAirOrganizationTest.left(game, "naval_tool_CREATE");
        game.runOnClient(client -> CommanderAirOrganizationTest.HEARD.clear());
        entry(game, 0);
        silent(game, "A new task force must leave a ship behind");
        CommanderAirOrganizationTest.sounds(game, List.of("ui.order.invalid"), "Moving every ship is refused with the original sound");
        entry(game, 1);
        ordered(game, "NAVAL_TB/CREATE", List.of(force, "ship/" + same.getFirst().id()));
        game.getInput().pressKey(InputConstants.KEY_ESCAPE);
        game.waitTicks(2);
        game.runOnClient(client -> check(CommanderForceWindow.window() == null && client.gui.screen() instanceof MapCursor && CommanderPanels.commandSelection().equals(List.of("navy/" + force)), "Escape must close only the ship choice"));
    }
    private static void chosen(ClientGameTestContext game, MenuView menu, int[] size, Force source) {
        var fleet = fleet("7th Maritime Task Flotilla");
        String force = source.force(), other = fleet.panel().members().stream().map(Member::id).filter(id -> !id.equals(force)).findFirst().orElseThrow();
        var ids = source.ships().stream().map(Row::id).toList();
        show(game, menu, size, view(force, ids.size()), fleet.id());
        CommanderAirOrganizationTest.left(game, "naval_force_select/" + force);
        ships(game, source, force, source.ships());
        for (int step = 0; step < 2; step++) {
            CommanderAirOrganizationTest.left(game, "naval_tool_SELECT_HALF");
            var expected = step == 0 ? List.of(ids.get(0), ids.get(2), ids.get(4)) : List.of(ids.get(0), ids.get(4));
            game.runOnClient(client -> check(CommanderShipRows.selection().equals(expected), "Half must take every second ship: " + CommanderShipRows.selection()));
            silent(game, "Choosing half must not order anything");
            if (step == 0) game.takeScreenshot("hoi-naval-half-chosen-" + size[0] + "x" + size[1] + "-gui2");
        }
        var values = List.of(force, "ship/" + ids.get(0), "ship/" + ids.get(4));
        game.runOnClient(client -> check(CommanderAirOrganizationTest.hit("naval_tool_RESERVE").tip().contains(UiCommandLabels.text("SET_SHIPS_AS_RESERVE_FLEET", "missing")), "The reserve button must name the chosen ships: " + CommanderAirOrganizationTest.hit("naval_tool_RESERVE").tip()));
        CommanderAirOrganizationTest.left(game, "naval_tool_CREATE");
        ordered(game, "NAVAL_TB/CREATE", values);
        CommanderAirOrganizationTest.left(game, "naval_tool_RESERVE");
        ordered(game, "NAVAL_TB/RESERVE", values);
        CommanderAirOrganizationTest.click(game, "theater_force/" + other, InputConstants.MOUSE_BUTTON_RIGHT);
        ordered(game, "NAVAL_TB/JOIN", with("to/" + other, values));
        String target = fleet("Submarine Command").id();
        card(game, target, InputConstants.MOUSE_BUTTON_RIGHT);
        ordered(game, "FLEET/MOVE", with("to/" + target, values));
        var carriers = fleet("5th Mine/Amphibious Flotilla");
        String single = carriers.panel().members().getFirst().id();
        show(game, menu, size, view("", 0), carriers.id());
        CommanderAirOrganizationTest.left(game, "naval_tool_SELECT_HALF");
        ships(game, source, single, source.ships().subList(0, 2));
        game.runOnClient(client -> check(CommanderShipRows.selection().equals(ids.subList(0, 1)), "Half must be chosen as soon as the ships came: " + CommanderShipRows.selection()));
        CommanderAirOrganizationTest.left(game, "naval_tool_CREATE");
        ordered(game, "NAVAL_TB/CREATE", List.of(single, "ship/" + ids.getFirst()));
    }
    private static List<String> with(String target, List<String> values) {
        var all = new ArrayList<>(List.of(target));
        all.addAll(values);
        return all;
    }
    private static void fleets(ClientGameTestContext game, MenuView menu, int[] size) {
        var fleet = fleet("7th Maritime Task Flotilla");
        var target = fleet("Submarine Command");
        var forces = fleet.panel().members().stream().map(Member::id).toList();
        show(game, menu, size, view("", 0), fleet.id());
        card(game, fleet.id(), InputConstants.MOUSE_BUTTON_RIGHT);
        silent(game, "A fleet must not move into itself");
        for (String choice : List.of("cancel", "confirm")) {
            card(game, target.id(), InputConstants.MOUSE_BUTTON_RIGHT);
            question(game, "REASSIGN_ALL_TASKFORCES", List.of(fleet.name(), target.name()));
            if (choice.equals("cancel")) game.takeScreenshot("hoi-naval-fleet-move-question-" + size[0] + "x" + size[1] + "-gui2");
            CommanderAirOrganizationTest.answer(game, choice);
            if (choice.equals("cancel")) silent(game, "Cancel must keep the fleets");
            else ordered(game, "FLEET/MOVE", with("to/" + target.id(), forces));
        }
        for (String choice : List.of("cancel", "confirm")) {
            CommanderAirOrganizationTest.left(game, "naval_tool_RESERVE");
            question(game, "REASSIGN_ALL_TASKFORCES", List.of(fleet.name(), UiCommandLabels.text("TASK_FORCE_IS_RESERVE_FLEET", "missing")));
            CommanderAirOrganizationTest.answer(game, choice);
            if (choice.equals("cancel")) silent(game, "Cancel must keep the task forces");
            else ordered(game, "NAVAL_TB/RESERVE", forces);
        }
        card(game, "", InputConstants.MOUSE_BUTTON_LEFT);
        ordered(game, "FLEET/CREATE", forces);
        CommanderAirOrganizationTest.left(game, "naval_force_select/" + forces.getFirst());
        card(game, target.id(), InputConstants.MOUSE_BUTTON_RIGHT);
        ordered(game, "FLEET/MOVE", with("to/" + target.id(), forces.subList(0, 1)));
        game.runOnClient(client -> CommanderPanels.closeSelection());
        game.waitTicks(3);
        game.runOnClient(client -> check(CommanderNavalOrganization.createFleetTooltip().equals(UiCommandLabels.text("CANNOT_CREATE_FLEET_FROM_SELECTED_TASK_FORCES", "missing")), "Without a selection the plus card must show its original refusal"));
        card(game, "", InputConstants.MOUSE_BUTTON_LEFT);
        silent(game, "Without a selection the plus card must do nothing");
    }
    private static void composition(ClientGameTestContext game, MenuView menu, int[] size) {
        var fleet = fleet("1st Fleet");
        var force = fleet.panel().members().stream().filter(member -> member.name().equals("12th Combat Squadron")).findFirst().orElseThrow();
        show(game, menu, size, view("", 0), fleet.id());
        for (int step = 0; step < 24 && game.computeOnClient(client -> CommanderPanels.hits().stream().noneMatch(hit -> hit.icon().equals("naval_force_select/" + force.id()))); step++) {
            game.runOnClient(client -> client.gui.screen().mouseScrolled(100, 170, 0, -1));
            game.waitTicks(1);
        }
        CommanderAirOrganizationTest.left(game, "naval_force_select/" + force.id());
        CommanderAirOrganizationTest.left(game, "nv_btn_composition_editor");
        silent(game, "Opening the composition editor must not order anything");
        game.takeScreenshot("hoi-naval-composition-" + size[0] + "x" + size[1] + "-gui2");
        int cruiser = 109, destroyer = 109 + 43, add = 109 + 86;
        press(game, 465 + 13, destroyer + 23);
        press(game, 387 + 12, cruiser + 23);
        press(game, 387 + 12, cruiser + 23);
        press(game, 262, add + 21);
        game.waitTicks(2);
        game.takeScreenshot("hoi-naval-composition-hulls-" + size[0] + "x" + size[1] + "-gui2");
        var list = game.computeOnClient(client -> { var window = (CommanderCompositionWindow) CommanderForceWindow.window(); return new double[]{window.listX(), window.listY()}; });
        press(game, list[0] + 200, list[1] + 48 + 21);
        game.runOnClient(client -> {
            var window = CommanderForceWindow.window();
            String tip = window.tooltip(window.frame.x(265 + 74), window.frame.y(109 + 2 + 43 * 4 + 18), force);
            for (String key : List.of("APPLY_TASK_FORCE_COMPOSITION", "APPLY_TASK_FORCE_COMPOSITION_AUTO_REINFORCE_ON", "APPLY_TASK_FORCE_COMPOSITION_EXCESS_TO_RESERVE")) check(tip.contains(UiCommandLabels.text(key, "missing")), "The accept button must tell what follows: " + tip);
        });
        press(game, 265 + 74, 109 + 2 + 43 * 4 + 18);
        ordered(game, "NAVAL_SETTING/COMPOSITION", List.of(force.id(), "CARRIER/1", "LIGHT_CRUISER/0", "DESTROYER/11"));
        game.runOnClient(client -> check(CommanderForceWindow.window() == null, "Accepting must close the composition editor"));
        for (String way : List.of("clear", "reset", "remove", "cancel")) {
            CommanderAirOrganizationTest.left(game, "nv_btn_composition_editor");
            press(game, 55 + 15, 54 + 15);
            if (way.equals("clear")) {
                press(game, 265 + 74, 109 + 2 + 43 + 18);
                ordered(game, "NAVAL_SETTING/COMPOSITION", List.of(force.id()));
                continue;
            }
            press(game, 25 + 15, 54 + 15);
            if (way.equals("remove")) press(game, 23 + 15, cruiser + 23);
            int rows = way.equals("remove") ? 1 : 2;
            press(game, (way.equals("cancel") ? 115 : 265) + 74, 109 + 2 + 43 * (rows + 1) + 18);
            game.runOnClient(client -> check(CommanderForceWindow.window() == null, "Both buttons must close the composition editor"));
            if (way.equals("cancel")) silent(game, "Cancel must keep the composition");
            else ordered(game, "NAVAL_SETTING/COMPOSITION", way.equals("reset") ? List.of(force.id(), "LIGHT_CRUISER/1", "DESTROYER/10") : List.of(force.id(), "DESTROYER/10"));
        }
    }
    static void run(ClientGameTestContext game, MenuView menu, String directory) throws IOException {
        json = Files.readString(Path.of(directory, "kor-command-panel-navy.json"));
        var source = new ForceSnapshot(Files.readString(Path.of(directory, "kor-ship-force.json"))).force();
        game.runOnClient(client -> client.getSoundManager().addListener(CommanderAirOrganizationTest.LISTENER));
        try {
            for (int[] size : List.of(new int[]{2560, 1440}, new int[]{1280, 720})) {
                transfer(game, menu, size, source);
                chosen(game, menu, size, source);
                fleets(game, menu, size);
                composition(game, menu, size);
            }
        } finally {
            game.runOnClient(client -> {
                client.getSoundManager().removeListener(CommanderAirOrganizationTest.LISTENER);
                CommanderOrders.commandObserver = null;
                CommanderOrders.selectionObserver = null;
                CommanderAvailability.queryObserver = null;
                CommanderHud.requestObserver = null;
                CommanderShipHud.requestObserver = null;
                CommanderOrders.reset();
                CommanderHud.reset();
                CommanderUnitHud.reset();
            });
        }
    }
}
