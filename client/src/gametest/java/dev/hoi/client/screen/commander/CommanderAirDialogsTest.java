package dev.hoi.client.screen.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.ui.tooltip.TooltipWidthTest;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;

public final class CommanderAirDialogsTest {
    private CommanderAirDialogsTest() {}
    public static DialogView fixture(String name) {
        try { return new DialogPayloads.Show(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW")), name + ".json")), true).view().issued(UUID.randomUUID().toString(), 0); }
        catch (IOException error) { throw new UncheckedIOException(error); }
    }
    private static String label(String key) { return UiCommandLabels.text(key, "missing " + key); }
    private static CommanderAirDialog window(Minecraft client) { return (CommanderAirDialog) client.gui.screen(); }
    private static void check(boolean valid, String message) { if (!valid) throw new AssertionError(message); }
    private static void move(ClientGameTestContext game, double px, double py) {
        var point = game.computeOnClient(client -> new double[]{window(client).frame.x(px) * client.getWindow().getGuiScale(), window(client).frame.y(py) * client.getWindow().getGuiScale()});
        game.getInput().setCursorPos(point[0], point[1]);
        game.waitTicks(1);
    }
    private static void click(ClientGameTestContext game, double px, double py) {
        move(game, px, py);
        game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTicks(2);
    }
    private static void press(ClientGameTestContext game, String id) {
        var point = game.computeOnClient(client -> {
            var button = window(client).choiceButton(id);
            if (button == null || !button.visible) throw new AssertionError("Missing visible control " + id);
            double scale = client.getWindow().getGuiScale();
            return new double[]{(button.getX() + button.getWidth() / 2.0) * scale, (button.getY() + button.getHeight() / 2.0) * scale};
        });
        game.getInput().setCursorPos(point[0], point[1]);
        game.waitTicks(1);
        game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTicks(2);
    }
    private static void scroll(ClientGameTestContext game, double px, double py, int steps) {
        move(game, px, py);
        for (int n = 0; n < Math.abs(steps); n++) game.getInput().scroll(Math.signum(steps));
        game.waitTicks(2);
    }
    private static String hover(ClientGameTestContext game, double px, double py) {
        move(game, px, py);
        game.waitTicks(2);
        return game.computeOnClient(client -> {
            var window = window(client);
            var bounds = window.tooltipBounds();
            int edge = Tooltips.PADDING;
            check(window.hovered.isEmpty() == (bounds == null), "The hovered text must be drawn: " + window.hovered);
            check(bounds == null || bounds.x() >= edge && bounds.y() >= edge && bounds.x() + bounds.width() + edge <= window.width && bounds.y() + bounds.height() + edge <= window.height, "The tooltip must stay on the screen: " + bounds);
            check(!window.hovered.contains("$") && !window.hovered.contains("missing "), "No raw key may reach the player: " + window.hovered);
            return window.hovered;
        });
    }
    private static void inside(ClientGameTestContext game, int width, int height) {
        game.runOnClient(client -> {
            var window = window(client);
            var frame = window.frame;
            check(frame.x(0) >= 0 && frame.y(0) >= 0 && frame.x(width) <= window.width + .01 && frame.y(height) <= window.height + .01, "The whole window must stay on the screen");
            for (var child : window.children()) if (child instanceof AbstractWidget widget && widget.visible)
                check(widget.getX() >= frame.x(0) - 1 && widget.getY() >= frame.y(0) - 1 && widget.getX() + widget.getWidth() <= frame.x(width) + 1 && widget.getY() + widget.getHeight() <= frame.y(height) + 1, "A control lies outside its window: " + widget.getMessage().getString());
        });
    }
    private static Path shot(ClientGameTestContext game, String name, int[] size) { return game.takeScreenshot("hoi-air-" + name + "-" + size[0] + "x" + size[1] + "-gui" + size[2]); }
    private static void flag(ClientGameTestContext game, Path picture, int[] size) {
        var area = game.computeOnClient(client -> { var frame = window(client).frame; return new float[]{frame.x(869) * size[2], frame.y(469) * size[2], frame.x(902) * size[2], frame.y(487) * size[2]}; });
        var image = TooltipWidthTest.image(picture);
        int white = 0, all = 0;
        for (int y = (int) area[1]; y < area[3]; y++) for (int x = (int) area[0]; x < area[2]; x++) {
            int color = image.getRGB(x, y);
            if (Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255)) > 140) white++;
            all++;
        }
        check(white * 3 > all, "The own flag must stand beside the manpower: " + white + "/" + all);
    }
    private static void aces(ClientGameTestContext game, int[] size) {
        var view = fixture("kor-air-aces");
        var actions = new ArrayList<DialogPayloads.Action>();
        check(CommanderAirAces.matches(view) && !CommanderAirCreation.matches(view), "The pilots must open in the ace window");
        game.setScreen(() -> new CommanderAirAces(view, null, actions::add));
        game.waitTicks(2);
        inside(game, 500, 510);
        String assign = label("ACE_PILOT_ASSIGN_ACE"), unfamiliar = label("ACE_PILOT_CANT_ASSIGN_UNFAMILIAR");
        for (int row = 0; row < 4; row++) {
            String seen = hover(game, 250, 60 + 105 * row + 90);
            check(seen.equals(row < 3 ? assign : unfamiliar), "Pilot row " + row + " shows the wrong text: " + seen);
        }
        String types = hover(game, 435, 60 + 15);
        check(types.startsWith(label("ACE_PILOT_ELIGIBLE_TYPES")) && types.contains(label("EQUIPMENT_FIGHTER")), "The type pictures must list the plane types: " + types);
        check(hover(game, 48, 60 + 105 + 63).equals(view.tiles().get(1).detail()), "The portrait must show the pilot's own text");
        shot(game, "aces", size);
        click(game, 250, 60 + 105 * 3 + 50);
        game.getInput().pressKey(InputConstants.KEY_RETURN);
        game.waitTicks(1);
        check(actions.isEmpty(), "An unfamiliar pilot and the enter key must not send anything: " + actions);
        scroll(game, 250, 300, -8);
        check(hover(game, 250, 450).equals(label("ACE_PILOT_CANT_ASSIGN_KIA")), "The last row must be the dead pilot");
        shot(game, "aces-end", size);
        click(game, 250, 450);
        check(actions.isEmpty(), "A dead pilot must not be chosen: " + actions);
        double end = game.computeOnClient(client -> window(client).rowY(0, 0));
        check(Math.abs(end - (60 - 6 * 105 + 437)) < 1.5, "The wheel must stop at the end of the list: " + end);
        click(game, 478, 66);
        check(game.computeOnClient(client -> window(client).rowY(0, 0)) > end, "The scroll bar arrow must move the list back");
        scroll(game, 250, 300, 8);
        press(game, "pilot/b-other");
        press(game, "pilot/b-other");
        game.runOnClient(client -> {
            var window = window(client);
            check(actions.size() == 1 && actions.getFirst().choice().equals("pilot/b-other") && window.buttons.values().stream().noneMatch(button -> button.active), "One pilot must be sent once: " + actions);
            window.update(view);
            check(window.pending, "An old answer must not open the list again");
            window.update(view.issued(view.token(), 1));
            check(!window.pending && window.choiceButton("pilot/b-other").active && !window.choiceButton("pilot/d-support").active, "A new answer must open the list again");
        });
        click(game, 471, 29);
        game.runOnClient(client -> check(client.gui.screen() == null && actions.size() == 2 && actions.getLast().choice().isEmpty(), "The close button must end the choice: " + actions));
    }
    private static void creation(ClientGameTestContext game, int[] size) {
        var view = fixture("kor-air-creation");
        var commands = new ArrayList<CommanderOrderPayloads.Command>();
        check(CommanderAirCreation.matches(view) && !CommanderAirAces.matches(view), "The designs must open in the creation window");
        game.runOnClient(client -> {
            CommanderOrders.commandObserver = commands::add;
            CommanderOrders.selectionObserver = selection -> {};
            CommanderOrders.accept(new CommanderOrderPayloads.Context(UUID.randomUUID().toString(), 0, "KOR", client.level.dimension().identifier().toString(), ""));
        });
        game.setScreen(() -> new CommanderAirCreation(view, null, action -> {}));
        game.waitTicks(2);
        inside(game, 1000, 515);
        var designs = view.tiles().stream().filter(tile -> tile.plane() != null).toList();
        var fighter = designs.stream().filter(tile -> tile.name().equals("F-5E/KF-5")).findFirst().orElseThrow();
        check(fighter.plane().stock() == 160 && fighter.plane().size() == 100 && fighter.plane().category() == 1, "The fixture design changed: " + fighter.plane());
        for (var tile : designs) check(!IndustryEquipmentDesigns.generalName(tile.detail(), "").isEmpty(), "Every design must name its own plane type: " + tile.name() + " " + tile.detail());
        check(IndustryEquipmentDesigns.generalName(fighter.detail(), "").equals("초기 다목적 기체"), "The second line must name the plane type of the design: " + fighter.detail());
        check(hover(game, 500, 478).equals(label("AIRWING_CREATE_EMPTY")), "An empty list must explain the grey button");
        game.runOnClient(client -> check(!window(client).choiceButton("confirm").active && !window(client).choiceButton("policy/0").active, "Nothing can be confirmed before a wing is chosen"));
        flag(game, shot(game, "creation-empty", size), size);
        for (int category = 0; category < 2; category++) {
            int chosen = category;
            hover(game, 60 + 90 * category, 70);
            if (category == 0) shot(game, "creation-filter", size);
            press(game, "filter/" + category);
            game.runOnClient(client -> { for (var tile : designs) check((window(client).choiceButton(tile.section()) != null) == (tile.plane().category() == chosen), "The filter must keep only its own planes: " + tile.name()); });
            press(game, "filter/" + category);
            game.runOnClient(client -> { for (var tile : designs) check(window(client).choiceButton(tile.section()) != null, "A second click must show every plane again: " + tile.name()); });
        }
        press(game, fighter.section());
        press(game, fighter.section());
        game.runOnClient(client -> check(window(client).choiceButton(fighter.section()) == null && window(client).choiceButton("wing/1") != null && window(client).choiceButton("wing/2") == null, "A design without planes must leave the left list"));
        press(game, "policy/2");
        check(hover(game, 833 + 28 * 2 + 14, 84).equals(label("AIR_REINFORCE_ONLY_NEW")), "The policy pictures must keep their original text");
        press(game, "wing/1/policy");
        check(hover(game, 793 + 14, 127 + 80 + 41).equals(label("AIR_REINFORCE_OBSOLETE_ONLY")), "The row list must start with the obsolete policy");
        shot(game, "creation-policy", size);
        press(game, "wing/1/3");
        game.runOnClient(client -> check(window(client).choiceButton("wing/1/3") == null, "Choosing a policy must close the row list"));
        String stats = hover(game, 600, 127 + 40);
        check(stats.endsWith(label("SETUP_AIR_WING_MOVE_INFO")) && stats.contains("\n\n"), "A row must show its values and the original hint: " + stats);
        check(stats.lines().findFirst().orElseThrow().endsWith("범위: §e650km§r") && stats.contains("속도: §e3.1Kkm/h§r"), "The values must keep the original order and shorten thousands: " + stats);
        for (String id : List.of("manpower", "supply_consumption", "surface_detection", "sub_detection", "weather_penalty"))
            check(!stats.contains(IndustryEquipmentDesigns.statName(id).strip()), "A value the plane does not have must not get a line: " + id + " " + stats);
        shot(game, "creation-tooltip", size);
        press(game, "wing/0");
        game.runOnClient(client -> check(window(client).choiceButton(fighter.section()) != null && window(client).choiceButton("wing/0") != null && window(client).choiceButton("wing/1") == null, "A click on a chosen row must return its last wing"));
        press(game, fighter.section());
        press(game, "wing/1/policy");
        press(game, "wing/1/0");
        var small = designs.stream().filter(tile -> tile.plane().stock() < tile.plane().size()).findFirst().orElseThrow();
        press(game, small.section());
        scroll(game, 240, 280, -8);
        for (int n = 0; n < 2; n++) press(game, designs.get(4).section());
        move(game, 500, 20);
        game.waitTicks(1);
        shot(game, "creation-rows", size);
        double[] tops = game.computeOnClient(client -> new double[]{window(client).rowY(0, 0), window(client).rowY(1, 0)});
        check(tops[0] < 127 && tops[1] == 127, "Each list must scroll on its own: " + Arrays.toString(tops));
        game.getInput().pressKey(InputConstants.KEY_RETURN);
        game.waitTicks(1);
        check(commands.isEmpty(), "Enter must only choose the marked design once more and order nothing: " + commands);
        press(game, "confirm");
        String plane = "/" + fighter.section().substring(7), other = "/100/" + designs.get(4).section().substring(7);
        var rows = List.of("row/0/ONLY_NEW/100" + plane, "row/1/OBSOLETE_ONLY/60" + plane, "row/2/ONLY_NEW/" + small.plane().stock() + "/" + small.section().substring(7), "row/3/ONLY_NEW" + other, "row/4/ONLY_NEW" + other, "row/5/ONLY_NEW/" + (designs.get(4).plane().stock() - 200) + "/" + designs.get(4).section().substring(7));
        game.runOnClient(client -> check(client.gui.screen() == null && commands.size() == 1 && commands.getFirst().action().equals("AIR_TB/CREATE") && commands.getFirst().selection().getFirst().startsWith("base/") && commands.getFirst().selection().subList(1, commands.getFirst().selection().size()).equals(rows), "The chosen wings must be ordered at once: " + commands));
        var tiles = view.tiles().stream().map(tile -> tile.section().equals("manpower") ? new DialogView.Tile(tile.section(), tile.name(), "100", tile.icon(), tile.detail()) : tile).toList();
        var poor = new DialogView(view.token(), 0, view.kind(), view.title(), view.subtitle(), view.body(), view.flag(), view.image(), view.sound(), tiles, view.choices());
        game.setScreen(() -> new CommanderAirCreation(poor, null, action -> {}));
        game.waitTicks(2);
        press(game, fighter.section());
        check(hover(game, 500, 478).equals(label("AIRWING_CREATE_NO_MANPOWER")), "Too few people must explain the grey button");
        shot(game, "creation-manpower", size);
        press(game, "confirm");
        check(commands.size() == 1, "Too few people must not order anything: " + commands);
        game.getInput().pressKey(InputConstants.KEY_ESCAPE);
        game.waitTicks(1);
        game.runOnClient(client -> check(client.gui.screen() == null, "Escape must close the creation window"));
    }
    public static void run(ClientGameTestContext game, MenuView menu) {
        try {
            for (int[] size : List.of(new int[]{2560, 1440, 2}, new int[]{1280, 720, 2}, new int[]{1920, 1080, 2})) {
                game.getInput().resizeWindow(size[0], size[1]);
                game.runOnClient(client -> {
                    client.options.guiScale().set(size[2]);
                    ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
                });
                aces(game, size);
                creation(game, size);
            }
        } finally {
            game.runOnClient(client -> {
                CommanderOrders.commandObserver = null;
                CommanderOrders.selectionObserver = null;
            });
            game.setScreen(() -> null);
        }
    }
}
