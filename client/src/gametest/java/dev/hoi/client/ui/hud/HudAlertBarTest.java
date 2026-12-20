package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.screen.decision.DecisionPreferences;
import dev.hoi.client.screen.decision.DecisionScreen;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreen;
import dev.hoi.client.screen.diplomacy.DiplomacyWorldTension;
import dev.hoi.client.screen.focus.FocusScreen;
import dev.hoi.client.screen.industry.IndustryConstruction;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.map.MapDetail;
import dev.hoi.client.screen.occupation.OccupationScreen;
import dev.hoi.client.screen.research.ResearchScreen;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.CommanderOverviewPayloads;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.diplomacy.DiplomacyWorldTensionPayloads;
import dev.hoi.protocol.diplomacy.DiplomacyWorldTensionView;
import dev.hoi.protocol.focus.FocusPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.industry.IndustryConstructionPayloads;
import dev.hoi.protocol.industry.IndustryPayloads;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import dev.hoi.protocol.occupation.OccupationPayloads;
import dev.hoi.protocol.research.ResearchPayloads;
import dev.hoi.protocol.research.ResearchView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class HudAlertBarTest {
    private static final List<Integer> NATIVE = List.of(8, 10, 11, 12, 14, 36, 52, 39);
    private static final int LEFT = HudAlertBar.TOPBAR_LEFT + HudAlertBar.START_X, TOP = HudAlertBar.TOPBAR_TOP + HudAlertBar.START_Y;
    private static final Map<String, String> TEXTS = Map.of("alert_decision_new_delayed_more", "...그 외 $COUNT|H$개 더.", "TIMEOUT_ITEM_LOC", "- $NAME|H$($DAYS|H0$§H일 남음§!)");
    private static final CountryHud.DecisionAlerts.Item EVENT = new CountryHud.DecisionAlerts.Item("event/7", "민정 이양 약속", 12, true),
            TIMED = new CountryHud.DecisionAlerts.Item("hoi-test-alert-timed", "검증용 시한 결정", 5, true),
            MUTED = new CountryHud.DecisionAlerts.Item("hoi-test-alert-muted", "검증용 꺼진 결정", 9, true),
            MISSION = new CountryHud.DecisionAlerts.Item("hoi-test-mission@0", "공적들의 움직임", 20, false);
    private HudAlertBarTest() {}
    public static void run(ClientGameTestContext game, MenuView menu, ResearchView research) {
        String country = menu.country();
        var previous = game.computeOnClient(c -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        try {
            order(game, country, menu.hud());
            for (int[] size : new int[][]{{1920, 1080}, {2560, 1440}}) photos(game, country, menu.hud(), size[0], size[1]);
            input(game, country, menu.hud());
            mapDetail(game, country, menu.hud());
            clicks(game, country, menu.hud(), research);
        } finally {
            game.setScreen(() -> null);
            game.runOnClient(c -> { HudMenuBar.clear(); ClientCampaignHud.accept(previous); });
        }
    }
    static CountryHud.Alerts.Alert alert(int index) {
        return switch (index) {
            case 8 -> new CountryHud.Alerts.Alert(8, "§Y연구 슬롯 사용 가능§!", "사용 가능한 연구 슬롯이 §Y1§!개 있습니다.\n§G우클릭§!하여 무시\n빈 연구 슬롯을 선택한 상태로 §GShift+클릭§!하여 연구 계통도를 여십시오.", 0);
            case 12 -> new CountryHud.Alerts.Alert(12, "§H여분의 군수공장§!", "§T군사 장비를 생산할 수 있는 여분의 군수공장이 있습니다.§!\n§G우클릭§!하여 무시", 0);
            case 55 -> new CountryHud.Alerts.Alert(55, "§H결정 사용 가능§!", "다음 결정을 내릴 수 있습니다:\n$LIST$§G우클릭§!으로 무시", 0);
            case 56 -> new CountryHud.Alerts.Alert(56, "§H사건이나 결정의 제한 시간§!", "다음 사건 또는 결정이 곧 만료됩니다:\n$LIST$§G우클릭§!으로 무시", 0);
            case 39 -> new CountryHud.Alerts.Alert(39, "§H자원 부족§!", "필요: §Y석유 (3)§!, §Y강철 (12)§!.\n공장에 자원이 부족하면 장비 생산 §R속도가 감소§!합니다.\n"
                    + "§GShift + 클릭§!하여 부족한 자원을 충당할 만큼의 민간공장을 배정해 자동 수입을 활성화합니다.\n§G우클릭§!하여 무시", 2, List.of("OIL", "IRON"));
            case 52 -> unassigned(3);
            default -> new CountryHud.Alerts.Alert(index, "§H검증용 알림 " + index + "§!", "§T검증용 설명§!\n§G우클릭§!하여 무시", index == 39 || index == 23 ? 2 : index == 64 ? 1 : 0);
        };
    }
    private static CountryHud.Alerts.Alert unassigned(int count) {
        return new CountryHud.Alerts.Alert(52, "§H미지정 사단§!", "어느 지휘부에도 지정되지 않은 사단이 있습니다.\n\n§G클릭§!으로 다음 미지정 사단 선택\n§GShift+클릭§!으로 모든 미지정 사단 선택\n§G우클릭§!하여 무시", 0, List.of(Integer.toString(count)));
    }
    private static CountryHud.Alerts.Alert reserves(String... types) {
        return new CountryHud.Alerts.Alert(30, "§H예비대에 사용 가능한 비행기가 있음§!", "예비대에 미사용 항공기가 있습니다.\n§G우클릭§!하여 무시", 0, List.of(types));
    }
    private static CountryHud of(CountryHud hud, CountryHud.Alerts.Alert... alerts) { return hud.withAlerts(new CountryHud.Alerts(List.of(alerts), TEXTS, 5)); }
    static CountryHud with(CountryHud hud, List<Integer> indices) {
        return hud.withAlerts(new CountryHud.Alerts(indices.stream().map(HudAlertBarTest::alert).toList(), TEXTS, 5));
    }
    public static CountryHud with(CountryHud hud, Integer... indices) { return with(hud, List.of(indices)); }
    static CountryHud decisions(CountryHud hud, int tracked, List<CountryHud.DecisionAlerts.Item> timeouts) {
        var available = new ArrayList<CountryHud.DecisionAlerts.Item>();
        for (int i = 1; i <= tracked; i++) available.add(new CountryHud.DecisionAlerts.Item("hoi-test-alert-decision-" + i, "검증용 결정 " + i, 0));
        available.add(new CountryHud.DecisionAlerts.Item(MUTED.id(), MUTED.name(), 0));
        return hud.withDecisionAlerts(available.size(), new CountryHud.DecisionAlerts(available, timeouts, HudMenuGlowTest.texts()));
    }
    private static List<Integer> shown(String country, CountryHud hud) {
        ClientCampaignHud.accept(HudPayloads.State.of(country, hud));
        return HudAlertBar.update(hud, country).stream().map(CountryHud.Alerts.Alert::index).toList();
    }
    private static void order(ClientGameTestContext game, String country, CountryHud hud) {
        game.setScreen(() -> null);
        game.runOnClient(c -> {
            HudMenuBar.clear();
            check(shown(country, with(hud, 39)).equals(List.of(39)), "A lone high alert takes the first slot");
            check(shown(country, with(hud, NATIVE)).equals(NATIVE), "Low alerts added after a high alert sit before it as in the original screenshot");
            check(shown(country, with(hud, 39, 8, 10, 12, 14, 36, 52)).equals(List.of(8, 10, 12, 14, 36, 52, 39)), "A removed alert closes its gap");
            check(shown(country, with(hud, NATIVE)).equals(List.of(8, 10, 12, 14, 36, 52, 11, 39)), "A returning low alert follows the last low alert");
            check(shown(country, with(hud, 39, 8, 23)).equals(List.of(8, 39, 23)), "A new high alert follows the last high alert");
            check(shown(country, with(hud, 39, 8, 23, 64)).equals(List.of(8, 64, 39, 23)), "A medium alert sits between the low and high alerts");
            check(shown(country, with(hud, 3, 5, 19, 43, 45, 46, 8)).equals(List.of(8)), "Map-located alerts stay off the alert bar");
            DecisionPreferences.current().mute(country, List.of(MUTED.id()));
            check(shown(country, decisions(with(hud, 55, 56), 0, List.of(MUTED))).isEmpty(), "Decision alerts need a tracked decision or a listed timeout");
            var listed = decisions(with(hud, 8, 12, 55, 56), 7, List.of(EVENT, TIMED, MUTED, MISSION));
            check(shown(country, listed).equals(List.of(8, 12, 55, 56)), "Tracked decisions and timeouts show both decision alerts");
            String delayed = ProtocolTooltip.DELAYED + "\n";
            check(HudAlertBar.tooltip(alert(8), listed, country).equals("§Y연구 슬롯 사용 가능§!" + delayed
                    + "사용 가능한 연구 슬롯이 §Y1§!개 있습니다.\n§G우클릭§!하여 무시\n빈 연구 슬롯을 선택한 상태로 §GShift+클릭§!하여 연구 계통도를 여십시오."), "The research alert keeps the server title and delayed text");
            check(HudAlertBar.tooltip(alert(55), listed, country).equals("§H결정 사용 가능§!" + delayed + "다음 결정을 내릴 수 있습니다:\n - 검증용 결정 1\n - 검증용 결정 2\n - 검증용 결정 3\n"
                    + " - 검증용 결정 4\n - 검증용 결정 5\n...그 외 §H7§!개 더.\n§G우클릭§!으로 무시"), "The decision alert lists five tracked decisions and counts every tracked one: " + HudAlertBar.tooltip(alert(55), listed, country));
            var five = decisions(with(hud, 55), 5, List.of());
            check(HudAlertBar.tooltip(alert(55), five, country).equals("§H결정 사용 가능§!" + delayed + "다음 결정을 내릴 수 있습니다:\n - 검증용 결정 1\n - 검증용 결정 2\n - 검증용 결정 3\n"
                    + " - 검증용 결정 4\n - 검증용 결정 5\n§G우클릭§!으로 무시"), "No more line at the tooltip limit");
            check(HudAlertBar.tooltip(alert(56), listed, country).equals("§H사건이나 결정의 제한 시간§!" + delayed + "다음 사건 또는 결정이 곧 만료됩니다:\n- §H민정 이양 약속§!(§H12§!§H일 남음§!)\n"
                    + "- §H검증용 시한 결정§!(§H5§!§H일 남음§!)\n- §H공적들의 움직임§!(§H20§!§H일 남음§!)\n§G우클릭§!으로 무시"), "The timeout alert lists events, tracked decisions and missions: " + HudAlertBar.tooltip(alert(56), listed, country));
            check(HudAlertBar.perRow(960) == 18 && HudAlertBar.perRow(1280) == 31 && HudAlertBar.x(18, 18) == LEFT && HudAlertBar.y(18, 18) == TOP + HudAlertBar.STEP_Y,
                    "Rows wrap like the original at 1920 and 2560 pixels");
            HudAlertBar.hide(alert(12));
            check(!shown(country, listed).contains(12), "A hidden alert stays hidden while it is active");
            check(shown("JAP", listed).equals(List.of(8, 12, 55, 56)), "Switching country forgets hidden alerts");
            check(shown(country, of(hud, reserves("a", "b"), unassigned(3))).equals(List.of(30, 52)), "Reserve aircraft and unassigned divisions take their slots");
            HudAlertBar.hide(reserves("a", "b")); HudAlertBar.hide(unassigned(3));
            check(shown(country, of(hud, reserves("b"), unassigned(2))).isEmpty() && shown(country, of(hud, reserves("b", "a"), unassigned(3))).isEmpty(), "Dismissed aircraft types and divisions stay hidden");
            check(shown(country, of(hud, reserves("a", "c"), unassigned(3))).equals(List.of(30)), "A new aircraft type brings the reserve alert back");
            check(shown(country, of(hud, reserves("a", "c"), unassigned(4))).equals(List.of(30, 52)), "One more unassigned division brings its alert back");
        });
    }
    private static boolean peak(List<Integer> indices) { return indices.stream().allMatch(index -> HudMenuBar.blend(HudAlertBar.control(index)) > .97f); }
    private static void synchronize(ClientGameTestContext game, List<Integer> indices) {
        game.runOnClient(c -> indices.forEach(index -> { HudMenuBar.showGlow(HudAlertBar.control(index), false); HudMenuBar.showGlow(HudAlertBar.control(index), true); }));
        game.waitFor(c -> peak(indices));
    }
    private static void photos(ClientGameTestContext game, String country, CountryHud hud, int width, int height) {
        String size = width + "x" + height + "-gui2";
        game.getInput().resizeWindow(width, height);
        game.runOnClient(c -> { c.options.guiScale().set(2); HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, hud)); });
        game.setScreen(() -> null);
        game.getInput().setCursorPos(width / 2.0, height - 40);
        game.waitTicks(3);
        check(game.computeOnClient(c -> HudMenuBar.scale(c.getWindow().getGuiScaledWidth())) == 1f, "The alert bar is drawn at its native size at GUI scale 2: " + size);
        var off = HudMenuGlowTest.read(game, "hoi-alert-bar-off-" + size);
        game.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, 39))));
        game.waitTicks(2);
        game.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE))));
        game.waitTicks(2);
        check(game.computeOnClient(c -> HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList()).equals(NATIVE), "The map HUD keeps the original order: " + size);
        synchronize(game, NATIVE);
        var on = HudMenuGlowTest.read(game, "hoi-alert-bar-" + size);
        int[] icons = game.computeOnClient(c -> sheet(""));
        int[][] red = game.computeOnClient(c -> glow("red")), yellow = game.computeOnClient(c -> glow("yellow"));
        for (int slot = 0; slot < NATIVE.size(); slot++)
            icon(on, icons, NATIVE.get(slot) == 39 ? red : yellow, NATIVE.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, size);
        int empty = 0, moved = 0;
        for (int y = TOP; y < TOP + HudAlertBar.ICON_HEIGHT; y++) for (int x = LEFT + 8 * HudAlertBar.STEP_X; x < LEFT + 8 * HudAlertBar.STEP_X + HudAlertBar.ICON_WIDTH; x++) {
            empty++;
            if (HudMenuGlowTest.difference(off.getRGB(x, y), on.getRGB(x, y)) > 24) moved++;
        }
        check(moved * 50 <= empty, "Nothing is drawn after the last alert: " + moved + " of " + empty + " " + size);
    }
    private static void input(ClientGameTestContext game, String country, CountryHud hud) {
        var heard = new CopyOnWriteArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> { if (sound.getIdentifier().getNamespace().equals("hoi")) heard.add(sound.getIdentifier().getPath()); };
        game.getInput().resizeWindow(1920, 1080);
        game.runOnClient(c -> { c.options.guiScale().set(2); HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE))); c.getSoundManager().addListener(listener); });
        try {
            game.setScreen(() -> new AlertScreen(country));
            game.getInput().setCursorPos(960, 1000);
            game.waitTicks(3);
            check(game.computeOnClient(c -> HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList()).equals(NATIVE), "The alert button keeps the original order");
            synchronize(game, NATIVE);
            var idle = HudMenuGlowTest.read(game, "hoi-alert-bar-screen-1920x1080-gui2");
            int[] up = game.computeOnClient(c -> sheet("")), over = game.computeOnClient(c -> sheet("_over")), down = game.computeOnClient(c -> sheet("_down"));
            int[][] red = game.computeOnClient(c -> glow("red")), yellow = game.computeOnClient(c -> glow("yellow"));
            for (int slot = 0; slot < NATIVE.size(); slot++)
                icon(idle, up, NATIVE.get(slot) == 39 ? red : yellow, NATIVE.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "alert button");
            game.waitTicks(2);
            synchronize(game, NATIVE);
            int noise = changed(idle, HudMenuGlowTest.read(game, "hoi-alert-bar-screen-again-1920x1080-gui2"), NATIVE.size());
            heard.clear();
            game.getInput().setCursorPos(LEFT + 2 * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(25);
            game.runOnClient(c -> {
                check(HudMenuBar.suffix(HudAlertBar.control(11)).equals("_over") && HudMenuBar.suffix(HudAlertBar.control(10)).isEmpty(), "Only the alert under the cursor takes its hover frame");
                check(heard.stream().filter("ui.menu_over"::equals).count() == 1, "Hovering an alert plays the original over sound once: " + heard);
                check(HudAlertBar.covers((LEFT + 2 * HudAlertBar.STEP_X + 23) / 2.0, (TOP + 21) / 2.0) && !HudAlertBar.covers((LEFT + 8 * HudAlertBar.STEP_X + 23) / 2.0, (TOP + 21) / 2.0)
                        && !HudAlertBar.covers((LEFT + 23) / 2.0, (TOP + HudAlertBar.STEP_Y + 21) / 2.0), "The map ignores only the drawn alert icons");
            });
            synchronize(game, NATIVE);
            var hover = HudMenuGlowTest.read(game, "hoi-alert-bar-hover-1920x1080-gui2");
            icon(hover, up, yellow, 8, LEFT, TOP, Integer.MAX_VALUE, "idle beside hover");
            icon(hover, up, yellow, 10, LEFT + HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "idle beside hover");
            icon(hover, over, yellow, 11, LEFT + 2 * HudAlertBar.STEP_X, TOP, LEFT + 2 * HudAlertBar.STEP_X + 30, "hovered");
            int tooltip = changed(idle, hover, NATIVE.size());
            check(noise < 500 && tooltip > 3000, "Hovering an alert draws its tooltip: " + tooltip + " changed pixels, " + noise + " between idle frames");
            game.getInput().setCursorPos(LEFT + 6 * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(2);
            check(heard.stream().filter("ui.menu_over"::equals).count() == 2, "Moving to another alert plays the over sound again: " + heard);
            game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            game.waitTicks(2);
            game.runOnClient(c -> check(HudMenuBar.suffix(HudAlertBar.control(52)).equals("_down") && DialogCoordinator.contentScreen() instanceof AlertScreen, "A held alert shows its pressed frame and an alert without a view opens nothing"));
            synchronize(game, NATIVE);
            var pressed = HudMenuGlowTest.read(game, "hoi-alert-bar-press-1920x1080-gui2");
            icon(pressed, down, yellow, 52, LEFT + 6 * HudAlertBar.STEP_X, TOP, LEFT + 6 * HudAlertBar.STEP_X + 30, "pressed");
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            game.waitTicks(2);
            check(game.computeOnClient(c -> HudMenuBar.suffix(HudAlertBar.control(52))).equals("_over"), "Releasing the alert returns it to its hover frame");
            check(heard.stream().noneMatch(path -> !path.equals("ui.menu_over")), "Alert clicks have no click sound in the original: " + heard);
            game.getInput().setCursorPos(LEFT + 3 * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(2);
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            game.waitTicks(2);
            game.runOnClient(c -> {
                check(HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList().equals(List.of(8, 10, 11, 14, 36, 52, 39)), "Right-clicking an alert hides it and closes the gap");
                check(HudMenuBar.blend(HudAlertBar.control(12)) == 0, "A hidden alert stops glowing");
                ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE)));
            });
            game.waitTicks(2);
            game.runOnClient(c -> {
                check(!HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList().contains(12), "The server repeating an active alert keeps it hidden");
                ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, 39, 8, 10, 11, 14, 36, 52)));
            });
            game.waitTicks(2);
            game.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE))));
            game.waitTicks(2);
            check(game.computeOnClient(c -> HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList()).equals(List.of(8, 10, 11, 14, 36, 52, 12, 39)),
                    "A hidden alert returns after the server clears and raises it again");
        } finally {
            game.getInput().setCursorPos(960, 1000);
            game.runOnClient(c -> c.getSoundManager().removeListener(listener));
        }
    }
    private static void mapDetail(ClientGameTestContext game, String country, CountryHud hud) {
        DialogView tokyo;
        try (var input = HudAlertBarTest.class.getResourceAsStream("/tokyo-slots-fixture.json")) {
            tokyo = new com.google.gson.Gson().fromJson(new java.io.InputStreamReader(java.util.Objects.requireNonNull(input), java.nio.charset.StandardCharsets.UTF_8), DialogView.class);
        } catch (IOException failure) { throw new java.io.UncheckedIOException(failure); }
        game.getInput().resizeWindow(1920, 1080);
        game.runOnClient(c -> { HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE))); });
        game.setScreen(() -> new MapDetail(tokyo));
        game.getInput().setCursorPos(1800, 1000);
        game.waitTicks(3);
        synchronize(game, NATIVE);
        var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-map-detail-1920x1080-gui2");
        int[] icons = game.computeOnClient(c -> sheet(""));
        int[][] red = game.computeOnClient(c -> glow("red")), yellow = game.computeOnClient(c -> glow("yellow"));
        for (int slot = 0; slot < NATIVE.size(); slot++)
            icon(shot, icons, NATIVE.get(slot) == 39 ? red : yellow, NATIVE.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "map detail");
    }
    private record Target(int index, Class<? extends Screen> screen, String request) {}
    private static void clicks(ClientGameTestContext game, String country, CountryHud hud, ResearchView research) {
        var requests = Map.of("decision", new AtomicInteger(), "construction", new AtomicInteger(), "industry", new AtomicInteger(), "focus", new AtomicInteger(), "research", new AtomicInteger());
        game.runOnClient(c -> {
            DecisionPayloads.registerPayloadTypes(); IndustryConstructionPayloads.registerPayloadTypes(); IndustryPayloads.registerPayloadTypes(); FocusPayloads.registerPayloadTypes(); ResearchPayloads.registerPayloadTypes();
            receive(DecisionPayloads.Request.TYPE, requests.get("decision"));
            receive(IndustryConstructionPayloads.Request.TYPE, requests.get("construction"));
            receive(IndustryPayloads.Request.TYPE, requests.get("industry"));
            receive(FocusPayloads.Request.TYPE, requests.get("focus"));
            check(ServerPlayNetworking.registerGlobalReceiver(ResearchPayloads.Request.TYPE, (packet, context) -> {
                if (packet.action() != ResearchPayloads.Action.OPEN) return;
                requests.get("research").incrementAndGet();
                ServerPlayNetworking.send(context.player(), ResearchPayloads.Response.of(new ResearchView(packet.session(), research.revision(), country, research.countryName(), research.day(), research.date(), research.speed(),
                        List.of(new ResearchView.Slot(0, "hoi:test/active", 0), new ResearchView.Slot(1, "", 0)), research.technologies(), research.message(), research.hud())));
            }), "The alert fixture must own its temporary research receiver");
        });
        game.waitTicks(4);
        try {
            game.runOnClient(c -> check(ClientPlayNetworking.canSend(DecisionPayloads.Request.TYPE) && ClientPlayNetworking.canSend(IndustryConstructionPayloads.Request.TYPE) && ClientPlayNetworking.canSend(IndustryPayloads.Request.TYPE)
                    && ClientPlayNetworking.canSend(FocusPayloads.Request.TYPE) && ClientPlayNetworking.canSend(ResearchPayloads.Request.TYPE), "Temporary receivers were advertised"));
            var full = decisions(with(hud, 8, 9, 10, 11, 12, 13, 14, 16, 23, 36, 47, 55, 56), 7, List.of(EVENT, TIMED, MISSION));
            for (var target : List.of(new Target(11, IndustryConstruction.class, "construction"), new Target(12, IndustryScreen.class, "industry"), new Target(13, IndustryScreen.class, "industry"),
                    new Target(9, IndustryScreen.class, "industry"), new Target(10, IndustryScreen.class, "industry"), new Target(14, IndustryScreen.class, "industry"), new Target(36, IndustryScreen.class, "industry"),
                    new Target(47, IndustryScreen.class, "industry"),
                    new Target(16, FocusScreen.class, "focus"), new Target(55, DecisionScreen.class, "decision"), new Target(56, DecisionScreen.class, "decision"), new Target(8, ResearchScreen.class, "research"))) {
                reset(game, country, full);
                int before = requests.get(target.request()).get();
                game.runOnClient(c -> check(click(target.index(), 0), "Alert " + target.index() + " takes its click"));
                game.waitFor(c -> target.screen().isInstance(DialogCoordinator.contentScreen()));
                game.waitTicks(3);
                check(requests.get(target.request()).get() > before, "Alert " + target.index() + " asks the server for its view");
                if (target.screen() == IndustryScreen.class) check(game.computeOnClient(c -> tab()) == (target.index() == 9 || target.index() == 36 ? MenuTab.RECRUITMENT : MenuTab.PRODUCTION), "Alert " + target.index() + " opens its own tab");
            }
            check(game.computeOnClient(c -> DialogCoordinator.contentScreen() instanceof ResearchScreen screen && screen.allowsMovement()), "A plain click opens the research overview");
            reset(game, country, full);
            int opened = requests.get("research").get();
            game.runOnClient(c -> {
                check(click(23, 0), "An alert without an original view still takes its click");
                check(DialogCoordinator.contentScreen() instanceof AlertScreen, "An alert without an original view opens nothing");
                check(click(8, InputConstants.MOD_SHIFT), "Shift-clicking the research alert takes its click");
            });
            game.waitFor(c -> DialogCoordinator.contentScreen() instanceof ResearchScreen);
            game.runOnClient(c -> {
                var screen = (ResearchScreen) DialogCoordinator.contentScreen();
                check(!screen.allowsMovement() && selectedSlot(screen) == 1, "Shift-click opens the research tree for the first free slot");
            });
            check(requests.get("research").get() == opened + 1, "Shift-click asks for the research view once");
            reset(game, country, full);
            game.runOnClient(c -> check(click(8, 0), "The research alert takes its click"));
            game.waitFor(c -> DialogCoordinator.contentScreen() instanceof ResearchScreen screen && screen.allowsMovement());
            int open = requests.get("research").get();
            game.runOnClient(c -> {
                check(click(8, InputConstants.MOD_SHIFT), "The research alert stays clickable over the research view");
                var screen = (ResearchScreen) DialogCoordinator.contentScreen();
                check(!screen.allowsMovement() && selectedSlot(screen) == 1, "Shift-click over the open research view selects its first free slot");
            });
            game.waitTicks(3);
            check(requests.get("research").get() == open, "The open research view is reused without a new request");
            game.takeScreenshot("hoi-alert-bar-research-free-slot-1920x1080-gui2");
            shortage(game, country, hud, requests.get("industry"));
            map(game, country, hud);
            diplomacy(game, country, hud, requests.get("industry"));
        } finally {
            game.setScreen(() -> null);
            game.runOnClient(c -> {
                for (var type : List.<CustomPacketPayload.Type<?>>of(DecisionPayloads.Request.TYPE, IndustryConstructionPayloads.Request.TYPE, IndustryPayloads.Request.TYPE, FocusPayloads.Request.TYPE, ResearchPayloads.Request.TYPE,
                        HudPayloads.Alert.TYPE, CountryPayloads.Request.TYPE, DiplomacyWorldTensionPayloads.Request.TYPE, OccupationPayloads.Request.TYPE))
                    ServerPlayNetworking.unregisterGlobalReceiver(type.id());
            });
        }
    }
    private static void shortage(ClientGameTestContext game, String country, CountryHud hud, AtomicInteger industry) {
        var sent = new CopyOnWriteArrayList<HudPayloads.Alert>();
        var heard = new CopyOnWriteArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> { if (sound.getIdentifier().getNamespace().equals("hoi")) heard.add(sound.getIdentifier().getPath()); };
        game.runOnClient(c -> {
            check(ServerPlayNetworking.registerGlobalReceiver(HudPayloads.Alert.TYPE, (packet, context) -> sent.add(packet)), "The alert fixture must own its temporary alert receiver");
            c.getSoundManager().addListener(listener);
        });
        game.waitTicks(4);
        try {
            check(game.computeOnClient(c -> ClientPlayNetworking.canSend(HudPayloads.Alert.TYPE)), "The temporary alert receiver was advertised");
            var short39 = with(hud, 8, 39);
            reset(game, country, short39);
            int before = industry.get();
            game.runOnClient(c -> check(click(39, 0), "The resource alert takes its click"));
            game.waitFor(c -> DialogCoordinator.contentScreen() instanceof IndustryScreen screen && screen.trading());
            game.waitTicks(3);
            check(industry.get() > before, "The resource alert asks the server for the trade view");
            IndustryView trade;
            try (var input = HudAlertBarTest.class.getResourceAsStream("/industry-fixture.json")) {
                trade = new IndustryPayloads.Response(new String(java.util.Objects.requireNonNull(input).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).view();
            } catch (IOException failure) { throw new java.io.UncheckedIOException(failure); }
            var view = trade;
            game.setScreen(() -> new IndustryScreen(MenuTab.TRADE, view.session(), view, request -> {}));
            game.waitTicks(2);
            game.runOnClient(c -> {
                check(tradeResource().equals("IRON"), "The trade view starts on its own resource");
                for (String expected : List.of("OIL", "IRON", "OIL")) {
                    check(click(39, 0), "The resource alert stays clickable over the trade view");
                    check(DialogCoordinator.contentScreen() instanceof IndustryScreen && tradeResource().equals(expected), "Each click selects the next short resource after the shown one: " + tradeResource());
                }
            });
            reset(game, country, short39);
            heard.clear();
            game.runOnClient(c -> check(click(39, InputConstants.MOD_SHIFT), "Shift-clicking the resource alert takes its click"));
            game.waitFor(c -> !sent.isEmpty());
            game.waitTicks(2);
            check(sent.equals(List.of(new HudPayloads.Alert(country, 39, true))), "Shift-click asks the server once to cover the shortage with automatic import: " + sent);
            game.runOnClient(c -> check(DialogCoordinator.contentScreen() instanceof AlertScreen && heard.contains("ui.click"), "Shift-click opens nothing and plays the original default click: " + heard));
        } finally {
            game.runOnClient(c -> c.getSoundManager().removeListener(listener));
        }
    }
    private static void map(ClientGameTestContext game, String country, CountryHud hud) {
        var sent = new CopyOnWriteArrayList<HudPayloads.Alert>();
        game.runOnClient(c -> {
            ServerPlayNetworking.unregisterGlobalReceiver(HudPayloads.Alert.TYPE.id());
            check(ServerPlayNetworking.registerGlobalReceiver(HudPayloads.Alert.TYPE, (packet, context) -> {
                sent.add(packet);
                if (packet.index() == 52) ServerPlayNetworking.send(context.player(), new HudPayloads.Selection("ARMY", packet.shift() ? List.of("hoi-test-a", "hoi-test-b") : List.of("hoi-test-a")));
            }), "The map alert fixture must own its temporary alert receiver");
        });
        game.waitTicks(4);
        reset(game, country, with(hud, 30, 31, 52));
        game.runOnClient(c -> check(click(30, 0) && click(31, 0) && click(52, 0), "The map alerts take their clicks"));
        game.waitFor(c -> CommanderHud.overviewSelection(CommanderOverviewPayloads.Tab.ARMY).equals(Set.of("hoi-test-a")));
        game.runOnClient(c -> check(click(52, InputConstants.MOD_SHIFT), "Shift-clicking the unassigned divisions takes its click"));
        game.waitFor(c -> CommanderHud.overviewSelection(CommanderOverviewPayloads.Tab.ARMY).equals(Set.of("hoi-test-a", "hoi-test-b")));
        check(sent.equals(List.of(new HudPayloads.Alert(country, 30, false), new HudPayloads.Alert(country, 52, false), new HudPayloads.Alert(country, 52, true))), "The map alerts ask the server which base or divisions to show: " + sent);
        game.runOnClient(c -> CommanderHud.closeSelection());
    }
    private static void diplomacy(ClientGameTestContext game, String country, CountryHud hud, AtomicInteger industry) {
        var sent = new CopyOnWriteArrayList<HudPayloads.Alert>();
        var countries = new CopyOnWriteArrayList<String>();
        var sorts = new CopyOnWriteArrayList<DiplomacyWorldTensionView.Sort>();
        var occupations = new AtomicInteger();
        game.runOnClient(c -> {
            CountryPayloads.registerPayloadTypes(); DiplomacyWorldTensionPayloads.registerPayloadTypes(); OccupationPayloads.registerPayloadTypes();
            ServerPlayNetworking.unregisterGlobalReceiver(HudPayloads.Alert.TYPE.id());
            check(ServerPlayNetworking.registerGlobalReceiver(HudPayloads.Alert.TYPE, (packet, context) -> sent.add(packet))
                    && ServerPlayNetworking.registerGlobalReceiver(CountryPayloads.Request.TYPE, (packet, context) -> countries.add(packet.target()))
                    && ServerPlayNetworking.registerGlobalReceiver(DiplomacyWorldTensionPayloads.Request.TYPE, (packet, context) -> sorts.add(packet.sort())), "The diplomacy alert fixture must own its temporary receivers");
            receive(OccupationPayloads.Request.TYPE, occupations);
        });
        game.waitTicks(4);
        var goals = new CountryHud.Alerts.Alert(20, "§H사용 가능한 전쟁 명분§!", "검증용\n§G우클릭§!하여 무시", 0, List.of("JAP", "PRK"));
        var paused = new CountryHud.Alerts.Alert(42, "§H외교적 행동을 진행할 수 없음§!", "검증용", 0, List.of("AST", "JAP"));
        var resistance = new CountryHud.Alerts.Alert(40, "§H점령에 대한 저항!§!", "검증용\n§G우클릭§!하여 무시", 2, List.of("hoi:tfr/state/1", "hoi:tfr/state/2"));
        var countriesOnly = new CountryHud.Alerts.Alert(40, resistance.title(), resistance.text(), 2);
        var full = of(hud, alert(18), goals, alert(21), alert(24), resistance, paused, alert(58), alert(63));
        reset(game, country, full);
        for (String expected : List.of("JAP", "PRK", "JAP")) country(game, 20, expected);
        check(sent.equals(List.of(new HudPayloads.Alert(country, 20, false, "JAP"), new HudPayloads.Alert(country, 20, false, "PRK"), new HudPayloads.Alert(country, 20, false, "JAP"))), "Each war goal click also shows the capital of its target: " + sent);
        reset(game, country, full);
        for (String expected : List.of("AST", "JAP", "AST")) country(game, 42, expected);
        reset(game, country, full);
        country(game, 21, country);
        game.waitTicks(3);
        check(sent.size() == 3 && countries.containsAll(List.of("JAP", "PRK", "AST", country)), "The country views ask for their own country without moving the camera: " + sent + countries);
        reset(game, country, full);
        game.runOnClient(c -> {
            check(click(24, 0) && DialogCoordinator.contentScreen() instanceof AlertScreen, "A faction member's war goal opens nothing as in the original");
            check(click(40, 0) && click(40, 0) && click(40, 0), "The resistance alert takes its clicks");
        });
        game.waitTicks(3);
        check(sent.subList(3, sent.size()).stream().map(HudPayloads.Alert::target).toList().equals(List.of("hoi:tfr/state/1", "hoi:tfr/state/2", "hoi:tfr/state/1")), "Resistance clicks walk through the listed states: " + sent);
        reset(game, country, of(hud, countriesOnly));
        game.runOnClient(c -> check(click(40, 0), "A resistance alert without a listed state still takes its click"));
        game.waitTicks(3);
        check(sent.size() == 6, "Without a listed state nothing is shown: " + sent);
        for (var target : List.of(new Target(18, IndustryScreen.class, ""), new Target(58, DiplomacyWorldTension.class, ""), new Target(63, OccupationScreen.class, ""))) {
            reset(game, country, full);
            game.runOnClient(c -> check(click(target.index(), 0), "Alert " + target.index() + " takes its click"));
            game.waitFor(c -> target.screen().isInstance(DialogCoordinator.contentScreen()));
            game.waitTicks(3);
            if (target.index() == 18) check(game.computeOnClient(c -> tab()) == MenuTab.TRADE && industry.get() > 0, "Unfulfilled imports open the trade view");
        }
        reset(game, country, full);
        game.runOnClient(c -> {
            check(click(58, 0, InputConstants.MOUSE_BUTTON_RIGHT) && click(42, 0, InputConstants.MOUSE_BUTTON_RIGHT), "Both alerts take the right click");
            check(shown(country, full).equals(List.of(18, 20, 21, 24, 58, 63, 40)), "Only the war alert ignores the right click: " + shown(country, full));
        });
        check(!sorts.isEmpty() && sorts.stream().allMatch(DiplomacyWorldTensionView.Sort.WARS::equals), "The war alert opens the list of wars: " + sorts);
        check(occupations.get() > 0, "The garrison alert asks for the occupied territories");
    }
    private static void country(ClientGameTestContext game, int index, String expected) {
        game.runOnClient(c -> check(click(index, 0), "Alert " + index + " takes its click"));
        game.waitTicks(3);
        check(game.computeOnClient(c -> DialogCoordinator.contentScreen() instanceof DiplomacyCountryScreen screen && screen.target().equals(expected)), "Alert " + index + " shows the diplomacy view of " + expected);
    }
    private static MenuTab tab() {
        try {
            var field = IndustryScreen.class.getDeclaredField("tab"); field.setAccessible(true);
            return (MenuTab) field.get(DialogCoordinator.contentScreen());
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static String tradeResource() {
        try {
            var field = IndustryScreen.class.getDeclaredField("resource"); field.setAccessible(true);
            return (String) field.get(DialogCoordinator.contentScreen());
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static <T extends CustomPacketPayload> void receive(CustomPacketPayload.Type<T> type, AtomicInteger requests) {
        check(ServerPlayNetworking.registerGlobalReceiver(type, (packet, context) -> requests.incrementAndGet()), "The alert fixture must own its temporary receiver: " + type.id());
    }
    private static void reset(ClientGameTestContext game, String country, CountryHud hud) {
        game.setScreen(() -> null);
        game.runOnClient(c -> { HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, hud)); });
        game.setScreen(() -> new AlertScreen(country));
        game.waitTicks(2);
    }
    private static boolean click(int index, int modifiers) { return click(index, modifiers, InputConstants.MOUSE_BUTTON_LEFT); }
    private static boolean click(int index, int modifiers, int button) {
        var screen = Minecraft.getInstance().gui.screen();
        var shown = HudAlertBar.update(ClientCampaignHud.hud(), ClientCampaignHud.country()).stream().map(CountryHud.Alerts.Alert::index).toList();
        int slot = shown.indexOf(index), perRow = HudAlertBar.perRow(screen.width);
        check(slot >= 0, "Alert " + index + " is shown: " + shown);
        float k = HudMenuBar.scale(screen.width) / 2;
        var event = new MouseButtonEvent((HudAlertBar.x(slot, perRow) + HudAlertBar.ICON_WIDTH / 2.0) * k, (HudAlertBar.y(slot, perRow) + HudAlertBar.ICON_HEIGHT / 2.0) * k, new MouseButtonInfo(button, modifiers));
        boolean handled = screen.mouseClicked(event, false);
        screen.mouseReleased(event);
        return handled;
    }
    private static int selectedSlot(ResearchScreen screen) {
        try {
            var field = ResearchScreen.class.getDeclaredField("selectedSlot"); field.setAccessible(true);
            return field.getInt(screen);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static final class AlertScreen extends Screen {
        private final String country;
        AlertScreen(String country) { super(Component.literal("HOI alert test")); this.country = country; }
        @Override protected void init() { HudMenuBar.buttons(width, country, null, tab -> {}).forEach(this::addRenderableWidget); }
    }
    private static int[] sheet(String suffix) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.parse("hoi:textures/gui/alerts/global_alert_icons" + suffix + ".png")).orElseThrow();
        try (var input = resource.open(); var image = NativeImage.read(input)) {
            check(image.getWidth() == HudAlertBar.SHEET_WIDTH && image.getHeight() == HudAlertBar.ICON_HEIGHT, "The alert sheet keeps the original 70 frames: " + suffix);
            int[] pixels = new int[image.getWidth() * image.getHeight()];
            for (int i = 0; i < pixels.length; i++) pixels[i] = image.getPixel(i % image.getWidth(), i / image.getWidth());
            return pixels;
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }
    private static int[][] glow(String color) {
        int[][] frames = new int[2][];
        for (int frame = 0; frame < 2; frame++) {
            var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.parse("hoi:textures/gui/alerts/glow/" + color + "/frame_" + frame + ".png")).orElseThrow();
            try (var input = resource.open(); var image = NativeImage.read(input)) {
                check(image.getWidth() == HudAlertBar.ICON_WIDTH && image.getHeight() == HudAlertBar.ICON_HEIGHT - 1, "The alert glow keeps its original size: " + color);
                frames[frame] = new int[image.getWidth() * image.getHeight()];
                for (int i = 0; i < frames[frame].length; i++) frames[frame][i] = image.getPixel(i % image.getWidth(), i / image.getWidth());
            } catch (IOException failure) {
                throw new AssertionError(failure);
            }
        }
        return frames;
    }
    private static void icon(BufferedImage shot, int[] sheet, int[][] glow, int index, int left, int top, int right, String label) {
        int frame = HudAlertBar.FRAMES[index] - 1, exact = 0, exactWrong = 0, ring = 0, ringWrong = 0;
        for (int y = 0; y < HudAlertBar.ICON_HEIGHT; y++) for (int x = 0; x < HudAlertBar.ICON_WIDTH && left + x < right; x++) {
            int icon = sheet[y * HudAlertBar.SHEET_WIDTH + frame * HudAlertBar.ICON_WIDTH + x];
            if (icon >>> 24 != 255) continue;
            int shown = shot.getRGB(left + x, top + y);
            int from = y < HudAlertBar.ICON_HEIGHT - 1 ? glow[0][y * HudAlertBar.ICON_WIDTH + x] : 0, to = y < HudAlertBar.ICON_HEIGHT - 1 ? glow[1][y * HudAlertBar.ICON_WIDTH + x] : 0;
            if (from >>> 24 == 0 && to >>> 24 == 0) {
                exact++;
                if (HudMenuGlowTest.difference(icon, shown) > 2) exactWrong++;
                continue;
            }
            ring++;
            int low = HudMenuGlowTest.composite(HudMenuBar.blendTexel(from, to, 230), icon), high = HudMenuGlowTest.composite(to, icon);
            for (int shift = 0; shift < 24; shift += 8) {
                int a = low >> shift & 0xFF, b = high >> shift & 0xFF, c = shown >> shift & 0xFF;
                if (c < Math.min(a, b) - 3 || c > Math.max(a, b) + 3) { ringWrong++; break; }
            }
        }
        check(exact > 400 && exactWrong * 200 <= exact, "Alert " + index + " is drawn at its original place (" + label + "): " + exactWrong + " of " + exact + " interior pixels differ");
        check(ring > 60 && ringWrong * 100 <= ring, "Alert " + index + " glows once in its category colour (" + label + "): " + ringWrong + " of " + ring + " ring pixels differ");
    }
    private static int changed(BufferedImage a, BufferedImage b, int slots) {
        int count = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
            if (y >= TOP && y < TOP + HudAlertBar.ICON_HEIGHT && x >= LEFT && x < LEFT + slots * HudAlertBar.STEP_X) continue;
            if (HudMenuGlowTest.difference(a.getRGB(x, y), b.getRGB(x, y)) > 24) count++;
        }
        return count;
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
