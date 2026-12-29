package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.commander.*;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.commander.CommanderOrderPayloads.*;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.sounds.SoundEventListener;

public final class CommanderAirOrganizationTest {
    private static final class Probe {
        final List<Open> requests = new ArrayList<>();
        final List<Command> commands = new ArrayList<>();
        final String token = UUID.randomUUID().toString();
        long revision;
    }
    static final List<String> HEARD = new ArrayList<>();
    static final SoundEventListener LISTENER = (sound, event, range) -> {
        String path = sound.getIdentifier().getPath();
        if (sound.getIdentifier().getNamespace().equals("hoi") && !path.equals("ui.menu_over")) HEARD.add(path);
    };
    private CommanderAirOrganizationTest() {}
    private static Member wing(String id, String group, String policy, Map<String, String> marks) {
        return new Member(id, "제" + id + "전투비행단", "대기 중", "unit_hud/air_fighter", "", 1, new Open(Mode.AIR_MISSION, id), "", null, Map.of(), "충청도", "HOLD", new MemberData("", "", 100, null, null, true,
                new AirData(group, group.isEmpty() ? "" : "비행대 " + group, policy, new AirBase("base-a", 200, 400, 800, "KOR"), new AirWingDetails(100, "BOTH", "", false, "대기 중")), null, null, null, null, null, null, null, null, null, null, null, "", "", null, null, "", marks));
    }
    static void sounds(ClientGameTestContext game, List<String> expected, String message) {
        game.runOnClient(client -> {
            if (!HEARD.equals(expected)) throw new AssertionError(message + ": " + HEARD);
            HEARD.clear();
        });
    }
    private static Probe show(ClientGameTestContext game, MenuView menu, int[] size, List<Member> wings) {
        var probe = new Probe();
        game.getInput().resizeWindow(size[0], size[1]);
        game.runOnClient(client -> {
            String dimension = client.level.dimension().identifier().toString();
            client.options.guiScale().set(2);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
            CommanderOrders.reset();
            CommanderHud.reset();
            CommanderUnitHud.reset();
            CommanderHud.requestObserver = probe.requests::add;
            CommanderOrders.selectionObserver = selection -> {};
            CommanderOrders.commandObserver = probe.commands::add;
            CommanderHud.accept(new View("KOR", dimension, Mode.AIR, List.of(), wings));
            CommanderOrders.accept(new Context(probe.token, 0, "KOR", dimension, ""));
            CommanderPanels.showWings(wings.stream().map(Member::id).toList());
        });
        game.setScreen(MapCursor::new);
        game.waitTicks(3);
        return probe;
    }
    static CommanderPanels.Hit hit(String icon) {
        return CommanderPanels.hits().stream().filter(hit -> hit.icon().equals(icon)).min(Comparator.comparingDouble(CommanderPanels.Hit::y)).orElseThrow(() -> new AssertionError("Missing control " + icon));
    }
    static void click(ClientGameTestContext game, double x, double y, int button) {
        double scale = game.computeOnClient(client -> client.getWindow().getGuiScale());
        game.getInput().setCursorPos(x * scale, y * scale);
        game.waitTicks(1);
        game.getInput().pressMouse(button);
        game.waitTicks(2);
    }
    static void click(ClientGameTestContext game, String icon, int button) {
        var hit = game.computeOnClient(client -> hit(icon));
        click(game, hit.x() + hit.w() / 2.0, hit.y() + hit.h() / 2.0, button);
    }
    static void left(ClientGameTestContext game, String icon) { click(game, icon, InputConstants.MOUSE_BUTTON_LEFT); }
    private static void ordered(ClientGameTestContext game, Probe probe, String action, List<String> selection) {
        game.runOnClient(client -> {
            if (!(client.gui.screen() instanceof MapCursor) || !probe.requests.isEmpty() || probe.commands.size() != 1 || !probe.commands.getFirst().action().equals(action) || !probe.commands.getFirst().selection().equals(selection))
                throw new AssertionError("One click must send exactly " + action + " " + selection + " and open no window: " + probe.commands + " " + probe.requests + " " + client.gui.screen());
            probe.commands.clear();
            CommanderOrders.accept(new Context(probe.token, ++probe.revision, "KOR", client.level.dimension().identifier().toString(), ""));
        });
    }
    private static void silent(ClientGameTestContext game, Probe probe, String message) {
        game.runOnClient(client -> {
            if (!probe.commands.isEmpty() || !probe.requests.isEmpty()) throw new AssertionError(message + ": " + probe.commands + " " + probe.requests);
        });
    }
    static void answer(ClientGameTestContext game, String choice) {
        var button = game.computeOnClient(client -> ((CommanderConfirmation) client.gui.screen()).choiceButton(choice));
        click(game, button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
    }
    private static void toolbar(ClientGameTestContext game, MenuView menu, int[] size) {
        var probe = show(game, menu, size, List.of(wing("1", "g1", "ANY", Map.of()), wing("2", "g2", "ONLY_NEW", Map.of())));
        for (var order : List.of(Map.entry("add_to_air_group", "GROUP_CREATE"), Map.entry("nv_btn_split_in_half", "SPLIT"), Map.entry("consolidate", "MERGE"), Map.entry("nv_btn_merge", "GROUP_MERGE"), Map.entry("uv_btn_unassign", "GROUP_REMOVE"))) {
            left(game, order.getKey());
            ordered(game, probe, "AIR_TB/" + order.getValue(), List.of("1", "2"));
        }
        game.runOnClient(client -> {
            String mixed = UiCommandLabels.text("AIR_REINFORCE_ONLY_NEW_MIXED", "missing").replace("$AIR_REINFORCE_ONLY_NEW_SHORT$", UiCommandLabels.text("AIR_REINFORCE_ONLY_NEW_SHORT", "missing"));
            if (!hit("naval_tool_AIR_POLICY").tip().startsWith(mixed)) throw new AssertionError("Two different policies must show the original mixed text: " + hit("naval_tool_AIR_POLICY").tip());
        });
        left(game, "naval_tool_AIR_POLICY");
        game.waitTicks(4);
        game.runOnClient(client -> {
            for (int n = 0; n < 4; n++) if (!hit("naval_menu_AIR_POLICY_" + n).tip().startsWith(UiCommandLabels.text("AIR_REINFORCE_" + CommanderAirOrganization.POLICIES.get(n) + "_SHORT", "missing"))) throw new AssertionError("The policy list must keep the original order: " + n);
        });
        game.takeScreenshot("hoi-air-policy-menu-" + size[0] + "x" + size[1] + "-gui2");
        left(game, "naval_menu_AIR_POLICY_3");
        ordered(game, probe, "AIR_TB/REINFORCE/ONLY_SAME", List.of("1", "2"));
        game.runOnClient(client -> { if (!CommanderPanels.navalMenu().isEmpty()) throw new AssertionError("Choosing a policy must close its list"); });
        left(game, "wing_prio_strip");
        silent(game, probe, "The policy picture of a row must only select its wing");
        game.runOnClient(client -> { if (!CommanderPanels.commandSelection().equals(List.of("air/1"))) throw new AssertionError("The policy picture must select its own wing: " + CommanderPanels.commandSelection()); });
    }
    private static void disband(ClientGameTestContext game, MenuView menu, int[] size) {
        for (int count = 1; count <= 2; count++) {
            var wings = List.of(wing("1", "", "ANY", Map.of()), wing("2", "", "ANY", Map.of())).subList(0, count);
            var probe = show(game, menu, size, wings);
            boolean several = count > 1;
            for (String choice : List.of("cancel", "confirm")) {
                left(game, "nv_btn_delete");
                game.runOnClient(client -> {
                    if (!(client.gui.screen() instanceof CommanderConfirmation question) || !question.view().title().equals(UiCommandLabels.text(several ? "AIR_DELETE_WINGS" : "AIR_DELETE_WING", "missing")) || !question.view().body().contains(several ? "§H2§!" : "§H제1전투비행단§!") || question.view().body().contains("$"))
                        throw new AssertionError("Disbanding must ask the original question: " + client.gui.screen());
                });
                silent(game, probe, "The question itself must not order anything");
                if (choice.equals("cancel")) game.takeScreenshot("hoi-air-disband-question-" + count + "-" + size[0] + "x" + size[1] + "-gui2");
                answer(game, choice);
                if (choice.equals("cancel")) silent(game, probe, "Cancel must keep the wings");
                else ordered(game, probe, "AIR_TB/DISBAND", wings.stream().map(Member::id).toList());
            }
        }
    }
    private static void aces(ClientGameTestContext game, MenuView menu, int[] size) {
        var led = wing("1", "", "ANY", Map.of("ace", "§H에이스 조종사 이름 미상§!", "ace_pilot", "a-own"));
        var probe = show(game, menu, size, List.of(led));
        game.takeScreenshot("hoi-air-ace-cell-" + size[0] + "x" + size[1] + "-gui2");
        game.runOnClient(client -> HEARD.clear());
        click(game, "ace_none", InputConstants.MOUSE_BUTTON_RIGHT);
        ordered(game, probe, "AIR_TB/ACE_REMOVE", List.of("air/1"));
        sounds(game, List.of("ui.click"), "Releasing an ace clicks once");
        left(game, "ace_none");
        sounds(game, List.of("ui.click"), "Asking for the aces clicks once");
        game.runOnClient(client -> {
            if (!probe.requests.equals(List.of(new Open(Mode.AIR_ACES, "1"))) || !probe.commands.isEmpty()) throw new AssertionError("The ace cell must ask for the pilots of its wing: " + probe.requests);
            DialogCoordinator.receive(DialogPayloads.Show.of(CommanderAirDialogsTest.fixture("kor-air-aces"), true));
        });
        game.waitTicks(3);
        game.runOnClient(client -> { if (!(client.gui.screen() instanceof CommanderAirAces)) throw new AssertionError("The pilots must open in the original ace window: " + client.gui.screen()); });
        game.takeScreenshot("hoi-air-aces-over-map-" + size[0] + "x" + size[1] + "-gui2");
        game.getInput().pressKey(InputConstants.KEY_ESCAPE);
        game.waitTicks(2);
        game.runOnClient(client -> { if (!(client.gui.screen() instanceof MapCursor)) throw new AssertionError("Closing the ace window must return to the map: " + client.gui.screen()); });
        var none = show(game, menu, size, List.of(wing("1", "", "ANY", Map.of("ace_blocked", ""))));
        left(game, "ace_none");
        click(game, "ace_none", InputConstants.MOUSE_BUTTON_RIGHT);
        silent(game, none, "Without any pilot the ace cell must stay silent");
        sounds(game, List.of(), "A gray ace cell makes no sound");
    }
    private static void creation(ClientGameTestContext game, MenuView menu, int[] size) {
        var probe = show(game, menu, size, List.of(wing("1", "", "ANY", Map.of())));
        var queries = new ArrayList<CommanderOrderPayloads.Check>();
        game.runOnClient(client -> {
            CommanderAvailability.queryObserver = queries::add;
            CommanderOrders.accept(new Context(probe.token, ++probe.revision, "KOR", client.level.dimension().identifier().toString(), ""));
        });
        game.waitTicks(2);
        for (boolean open : List.of(false, true)) {
            game.runOnClient(client -> {
                var query = queries.getLast();
                CommanderAvailability.accept(new Assessment(query.token(), query.revision(), query.sequence(), query.request(), Map.of("AIR_TB/CREATE", new Decision(open, false, open ? "" : "blocked"))));
            });
            game.waitTicks(2);
            game.runOnClient(client -> {
                String tip = hit("air_base_create_new_btn").tip(), name = UiCommandLabels.text("ADD_NEW_AIRWING", "missing");
                if (open ? !tip.equals(name) : !tip.startsWith(name) || !tip.endsWith(UiCommandLabels.text("AIRWING_NEW_BLOCKED", "missing"))) throw new AssertionError("The create button must show the original text of its state: " + tip);
            });
            if (!open) game.takeScreenshot("hoi-air-create-blocked-" + size[0] + "x" + size[1] + "-gui2");
            left(game, "air_base_create_new_btn");
            if (!open) silent(game, probe, "Without free planes the create button must stay silent");
        }
        var view = CommanderAirDialogsTest.fixture("kor-air-creation");
        String design = view.tiles().stream().filter(tile -> tile.plane() != null && tile.plane().stock() > tile.plane().size()).findFirst().orElseThrow().section();
        game.runOnClient(client -> {
            if (!probe.requests.equals(List.of(new Open(Mode.AIR_CREATE, "base-a"))) || !probe.commands.isEmpty()) throw new AssertionError("The create button must ask for the designs of its own base: " + probe.requests);
            probe.requests.clear();
            CommanderAvailability.queryObserver = null;
            CommanderOrders.accept(new Context(probe.token, ++probe.revision, "KOR", client.level.dimension().identifier().toString(), ""));
            DialogCoordinator.receive(DialogPayloads.Show.of(view, true));
        });
        game.waitTicks(3);
        for (String id : List.of(design, "confirm")) {
            var button = game.computeOnClient(client -> ((CommanderAirCreation) client.gui.screen()).choiceButton(id));
            click(game, button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, InputConstants.MOUSE_BUTTON_LEFT);
            if (id.equals(design)) game.takeScreenshot("hoi-air-creation-over-map-" + size[0] + "x" + size[1] + "-gui2");
        }
        ordered(game, probe, "AIR_TB/CREATE", List.of("base/base-a", "row/0/ANY/100/" + design.substring(7)));
    }
    static void run(ClientGameTestContext game, MenuView menu) {
        game.runOnClient(client -> client.getSoundManager().addListener(LISTENER));
        try {
            for (int[] size : List.of(new int[]{2560, 1440}, new int[]{1280, 720})) {
                toolbar(game, menu, size);
                disband(game, menu, size);
                aces(game, menu, size);
                creation(game, menu, size);
            }
        } finally {
            game.runOnClient(client -> {
                client.getSoundManager().removeListener(LISTENER);
                CommanderAvailability.queryObserver = null;
                CommanderOrders.commandObserver = null;
                CommanderOrders.selectionObserver = null;
                CommanderHud.requestObserver = null;
                DialogCoordinator.reset();
                CommanderOrders.reset();
                CommanderHud.reset();
                CommanderUnitHud.reset();
            });
            game.setScreen(() -> null);
        }
    }
}
