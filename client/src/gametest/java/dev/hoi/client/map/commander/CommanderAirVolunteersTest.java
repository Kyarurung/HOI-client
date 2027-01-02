package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.protocol.commander.CommanderAirWingPayloads;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudPayloads;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class CommanderAirVolunteersTest {
    private static final String ICON = "volunteer_airwings_icon", COUNT = "volunteer_wings", CREATE = "air_base_create_new_btn";
    private CommanderAirVolunteersTest() {}
    public static void run(ClientGameTestContext game, CountryHud hud) {
        View abroad = read("wings", "1/2"), over = read("wings-over", "1/2"), wide = read("wings", "100/200");
        String guest = abroad.wings().stream().filter(wing -> !tip(wing, "volunteer").isEmpty()).findFirst().orElseThrow().id();
        String home = abroad.wings().stream().filter(wing -> tip(wing, "volunteer").isEmpty()).findFirst().orElseThrow().id();
        int scale = game.computeOnClient(client -> client.options.guiScale().get());
        try {
            for (int[] size : List.of(new int[]{2560, 1440}, new int[]{1920, 1080}, new int[]{1280, 720})) {
                String name = size[0] + "x" + size[1] + "-gui2";
                var requests = show(game, hud, size, abroad, List.of(guest, home));
                var wing = abroad.wings().stream().filter(member -> member.id().equals(guest)).findFirst().orElseThrow();
                game.runOnClient(client -> {
                    var icon = only(ICON);
                    var count = only(COUNT);
                    var picture = CommanderPanels.hits().stream().filter(hit -> hit.icon().equals("unitlist_unitinfo_button") && hit.tip().equals(tip(wing, "picture"))).findFirst().orElseThrow();
                    check(icon.tip().equals(tip(wing, "volunteer")) && inside(icon, picture), "The volunteer mark must lie on the picture of its own wing: " + icon + " " + picture);
                    check(count.tip().equals("의용항공대 비행단 한도"), "The used volunteer places must keep the original explanation: " + count.tip());
                    var create = creates();
                    check(create.size() == 2, "Both bases need their own create button: " + create);
                    var blocked = create.stream().filter(hit -> Math.abs(hit.y() - count.y()) < hit.h()).findFirst().orElseThrow();
                    check(blocked.sound().isEmpty() && blocked.tip().endsWith("\n" + UiCommandLabels.text("ADD_NEW_AIRWING_VOLUNTEER_BASE", "missing")), "A volunteer base must refuse a new wing with the original reason: " + blocked);
                    check(create.stream().filter(hit -> hit != blocked).allMatch(hit -> hit.tip().equals(UiCommandLabels.text("ADD_NEW_AIRWING", "missing"))), "Our own base must still take a new wing");
                    var details = new ArrayList<CommanderAirWingPayloads.Request>();
                    CommanderAirWingHud.requestObserver = details::add;
                    try {
                        CommanderAirBasePanelsTest.click(blocked);
                        check(requests.isEmpty() && details.isEmpty(), "A blocked create button must not ask the server");
                        CommanderAirBasePanelsTest.click(icon);
                        check(details.size() == 1 && details.getFirst().wing().equals(guest), "The volunteer mark must open the details of its wing like the picture below it: " + details);
                    } finally {
                        CommanderAirWingHud.requestObserver = null;
                        CommanderAirWingHud.reset();
                    }
                });
                game.waitTicks(2);
                game.takeScreenshot("hoi-air-volunteers-" + name);
                tooltip(game, ICON, name);
                tooltip(game, COUNT, name);
                game.runOnClient(client -> check(tip(wing, "volunteer_wings").equals("1/2"), "The fixture must use one of two places"));
                var both = over.wings().stream().filter(member -> member.data().air().wing().carrier()).findFirst().orElseThrow();
                show(game, hud, size, over, List.of(guest, both.id()));
                var red = pixels(game.takeScreenshot("hoi-air-volunteers-over-" + name));
                game.runOnClient(client -> {
                    check(red(red, only(COUNT)), "More wings than the limit must turn the count red");
                    var icons = CommanderPanels.hits().stream().filter(hit -> hit.icon().equals(ICON)).toList();
                    var carriers = CommanderPanels.hits().stream().filter(hit -> hit.icon().equals("airwing_carrier_icon")).toList();
                    long rows = CommanderPanels.hits().stream().filter(hit -> hit.icon().equals("unitlist_unitinfo_button")).count();
                    check(icons.size() == rows && !carriers.isEmpty() && icons.stream().noneMatch(hit -> carriers.stream().anyMatch(carrier -> overlap(hit, carrier))), "Each of the " + rows + " volunteer wings needs a mark beside its carrier mark: " + icons.size() + " " + carriers.size());
                });
                show(game, hud, size, wide, List.of(guest));
                game.takeScreenshot("hoi-air-volunteers-wide-" + name);
                game.runOnClient(client -> {
                    var count = only(COUNT);
                    check(count.w() >= UiNativeFont.HOI_16MBS.font().width("100/200"), "The box must grow with its text: " + count);
                    var row = CommanderPanels.hits().stream().filter(hit -> hit.w() < 100 && !hit.icon().equals(COUNT) && overlap(hit, count)).toList();
                    check(row.isEmpty(), "The used volunteer places must not cover the capacity or a button: " + count + " " + row);
                });
            }
        } finally {
            game.runOnClient(client -> {
                client.options.guiScale().set(scale);
                CommanderHud.requestObserver = null;
                CommanderHud.reset();
                CommanderUnitHud.reset();
            });
        }
    }
    private static List<Open> show(ClientGameTestContext game, CountryHud hud, int[] size, View source, List<String> selected) {
        var requests = new ArrayList<Open>();
        game.getInput().resizeWindow(size[0], size[1]);
        game.runOnClient(client -> {
            client.options.guiScale().set(2);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", hud));
            CommanderHud.reset();
            CommanderUnitHud.reset();
            CommanderHud.requestObserver = requests::add;
            CommanderHud.accept(new View(source.country(), client.level.dimension().identifier().toString(), source.branch(), source.cards(), source.wings(), source.running(), source.theaters(), source.armyTheaters()));
            CommanderPanels.showWings(selected);
        });
        game.setScreen(MapCursor::new);
        game.getInput().setCursorPos(size[0] - 30, size[1] / 2);
        game.waitTicks(3);
        return requests;
    }
    private static void tooltip(ClientGameTestContext game, String icon, String name) {
        var hit = game.computeOnClient(client -> only(icon));
        double scale = game.computeOnClient(client -> client.getWindow().getGuiScale());
        game.getInput().setCursorPos((hit.x() + hit.w() / 2.) * scale, (hit.y() + hit.h() / 2.) * scale);
        game.waitTicks(16);
        game.runOnClient(client -> {
            check(CommanderHud.renderedTooltip().equals(hit.tip()), "The hover text differs from the source: " + CommanderHud.renderedTooltip());
            var bounds = CommanderHud.tooltipBounds();
            check(bounds != null && bounds.x() >= 0 && bounds.y() >= 0 && bounds.x() + bounds.width() <= client.getWindow().getGuiScaledWidth()
                    && bounds.y() + bounds.height() <= client.getWindow().getGuiScaledHeight(), "The volunteer tooltip escaped the viewport: " + bounds);
        });
        game.takeScreenshot("hoi-air-volunteers-tooltip-" + icon + "-" + name);
        game.getInput().setCursorPos(client(game)[0] - 30, client(game)[1] / 2);
        game.waitTicks(1);
    }
    private static int[] client(ClientGameTestContext game) { return game.computeOnClient(client -> new int[]{client.getWindow().getWidth(), client.getWindow().getHeight()}); }
    private static View read(String name, String places) {
        try { return new Snapshot(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_VOLUNTEER_PREVIEW")), name + ".json")).replace("\"volunteer_wings\":\"1/2\"", "\"volunteer_wings\":\"" + places + "\"")).view(); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static String tip(Member wing, String key) { return wing.data().tooltips().getOrDefault(key, ""); }
    private static List<CommanderPanels.Hit> creates() { return CommanderPanels.hits().stream().filter(hit -> hit.icon().equals(CREATE)).toList(); }
    private static CommanderPanels.Hit only(String icon) {
        var hits = CommanderPanels.hits().stream().filter(hit -> hit.icon().equals(icon)).toList();
        check(hits.size() == 1, "Expected exactly one " + icon + ": " + hits);
        return hits.getFirst();
    }
    private static boolean inside(CommanderPanels.Hit inner, CommanderPanels.Hit outer) {
        return inner.x() >= outer.x() && inner.y() >= outer.y() && inner.x() + inner.w() <= outer.x() + outer.w() && inner.y() + inner.h() <= outer.y() + outer.h();
    }
    private static boolean overlap(CommanderPanels.Hit first, CommanderPanels.Hit second) {
        return first.x() < second.x() + second.w() && second.x() < first.x() + first.w() && first.y() < second.y() + second.h() && second.y() < first.y() + first.h();
    }
    private static BufferedImage pixels(Path shot) {
        try { return ImageIO.read(shot.toFile()); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static boolean red(BufferedImage image, CommanderPanels.Hit hit) {
        for (int y = Math.round(hit.y() * 2); y < (hit.y() + hit.h()) * 2; y++) for (int x = Math.round(hit.x() * 2); x < (hit.x() + hit.w()) * 2; x++) {
            int rgb = image.getRGB(x, y);
            if ((rgb >> 16 & 255) > 150 && (rgb >> 8 & 255) < 90 && (rgb & 255) < 90) return true;
        }
        return false;
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
