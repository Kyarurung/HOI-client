package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.network.NetworkScreens;
import dev.hoi.client.screen.agency.AgencyScreen;
import dev.hoi.client.screen.decision.DecisionPreferences;
import dev.hoi.client.screen.decision.DecisionScreen;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreen;
import dev.hoi.client.screen.diplomacy.DiplomacyWorldTension;
import dev.hoi.client.screen.doctrine.DoctrineScreen;
import dev.hoi.client.screen.focus.FocusScreen;
import dev.hoi.client.screen.industry.IndustryConstruction;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.screen.map.MapDetail;
import dev.hoi.client.screen.occupation.OccupationScreen;
import dev.hoi.client.screen.research.ResearchScreen;
import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.agency.AgencyPayloads;
import dev.hoi.protocol.agency.AgencyView;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.commander.CommanderOverviewPayloads;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.diplomacy.DiplomacyWorldTensionPayloads;
import dev.hoi.protocol.diplomacy.DiplomacyWorldTensionView;
import dev.hoi.protocol.doctrine.DoctrinePayloads;
import dev.hoi.protocol.focus.FocusPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.industry.IndustryConstructionPayloads;
import dev.hoi.protocol.industry.IndustryPayloads;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.menu.MenuPayloads;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class HudAlertBarTest {
    private static final List<Integer> NATIVE = List.of(8, 10, 11, 12, 14, 36, 52, 39);
    private static final int LEFT = HudAlertBar.TOPBAR_LEFT + HudAlertBar.START_X, TOP = HudAlertBar.TOPBAR_TOP + HudAlertBar.START_Y;
    private static final Map<String, String> TEXTS = Map.of("alert_decision_new_delayed_more", "...그 외 $COUNT|H$개 더", "TIMEOUT_ITEM_LOC", "- $NAME|H$($DAYS|H0$§H일 남음§!)");
    private static final CountryHud.DecisionAlerts.Item EVENT = new CountryHud.DecisionAlerts.Item("event/7", "민정 이양 약속", 12, true),
            TIMED = new CountryHud.DecisionAlerts.Item("hoi-test-alert-timed", "경제개발5개년 계획 실시", 5, true),
            MUTED = new CountryHud.DecisionAlerts.Item("hoi-test-alert-muted", "대북 확성기 방송 재개", 9, true),
            MISSION = new CountryHud.DecisionAlerts.Item("hoi-test-mission@0", "공적들의 움직임", 20, false);
    private HudAlertBarTest() {}
    public static void run(ClientGameTestContext game, MenuView menu, ResearchView research) {
        String country = menu.country();
        var previous = game.computeOnClient(c -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        try {
            game.runOnClient(c -> UiGlow.hold(1000));
            order(game, country, menu.hud());
            photos(game, country, menu.hud(), 2560, 1440);
            input(game, country, menu.hud());
            mapDetail(game, country, menu.hud());
            clicks(game, country, menu.hud(), research);
        } finally {
            game.setScreen(() -> null);
            game.runOnClient(c -> { UiGlow.hold(0); HudMenuBar.clear(); ClientCampaignHud.accept(previous); });
        }
    }
    private static final Map<Integer, List<String>> SOURCE = Map.ofEntries(
            Map.entry(9, List.of("§H부대 배치§!", "§T배치할 수 있는 부대가 있습니다.§!\n§G우클릭§!하여 무시")),
            Map.entry(10, List.of("§H편제 없음§!", "§T사단 편제에 포함되지 않은 장비를 생산하고 있습니다.§!\n§G우클릭§!하여 무시")),
            Map.entry(11, List.of("§H여분의 민간공장§!", "§T무역과 건설에 사용할 수 있는 여분의 민간공장이 있습니다.§!\n§G우클릭§!하여 무시")),
            Map.entry(13, List.of("§H여분의 조선소§!", "§T함선을 생산할 수 있는 여분의 조선소가 있습니다.§!\n§G우클릭§!하여 무시")),
            Map.entry(14, List.of("§H누락된 장비 생산§!", "§T현재 생산되지 않는 장비가 필요한 군수 요청이 있습니다.§!\n§G우클릭§!하여 무시")),
            Map.entry(16, List.of("§H국가중점 지정되지 않음§!", "국가의 새로운 중점을 선택하십시오.\n§G우클릭§!하여 무시")),
            Map.entry(18, List.of("§H충족되지 않은 수입 요청§!", "§T충족되지 않은 수입 요청이 있습니다:§!\n§H오스트레일리아 연방§!(으)로부터 §H철§!(§R0§!/8)\n§G우클릭§!하여 무시")),
            Map.entry(21, List.of("§H자국 또는 동맹국에 대한 전쟁 명분 정당화가 있음§!", "§Y조선민주주의인민공화국§! 측이 §Y우리§!를 상대로 정당화 중입니다.\n§G우클릭§!하여 무시")),
            Map.entry(23, List.of("§H인력 부족!§!", "인력이 매우 부족합니다. 사단이 병력을 보충받지 못하고 전투를 지속할 수 없는 상황이 발생할 수 있습니다.\n§G우클릭§!하여 무시")),
            Map.entry(24, List.of("§H전쟁 명분을 정당화하고 있는 세력 회원국이 있음§!", "§Y미합중국§! 측이 §Y조선민주주의인민공화국§! 측을 상대로 정당화 중입니다.\n§G우클릭§!하여 무시")),
            Map.entry(31, List.of("§H비행단이 임무가 없거나 지역에 배치되지 않음§!", "공군 기지에 미사용 비행단이 있습니다.\n§G우클릭§!하여 무시")),
            Map.entry(36, List.of("§H기초 훈련 중인 사단 없음§!", "현재 훈련 중인 신규 사단이 없습니다.\n§G우클릭§!하여 무시")),
            Map.entry(47, List.of("§H구식 장비 생산 중§!", "다음과 같은 구식 장비를 생산하고 있습니다:\n§HK1 기관단총§!\n§G우클릭§!하여 무시")),
            Map.entry(58, List.of("전쟁 중입니다!", "현재 다음 국가와 전쟁 중입니다: 조선민주주의인민공화국")),
            Map.entry(63, List.of("§H주둔군을 충원할 인력이나 장비가 부족함§!", "§H1200§! 인력이 부족합니다.\n§G우클릭§!하여 무시")),
            Map.entry(64, List.of("공작원을 모집할 수 있습니다", "§G클릭§!하여 모집 창 열기\n§G우클릭§!하여 무시")));
    static CountryHud.Alerts.Alert alert(int index) {
        return switch (index) {
            case 8 -> new CountryHud.Alerts.Alert(8, "§Y연구 슬롯 사용 가능§!", "사용 가능한 연구 슬롯이 §Y1§!개 있습니다.\n§G우클릭§!하여 무시\n빈 연구 슬롯을 선택한 상태로 §GShift+클릭§!하여 연구 계통도를 여십시오.", 0);
            case 12 -> new CountryHud.Alerts.Alert(12, "§H여분의 군수공장§!", "§T군사 장비를 생산할 수 있는 여분의 군수공장이 있습니다.§!\n§G우클릭§!하여 무시", 0);
            case 55 -> new CountryHud.Alerts.Alert(55, "§H결정 사용 가능§!", "다음 결정을 내릴 수 있습니다:\n$LIST$§G우클릭§!으로 무시", 0);
            case 56 -> new CountryHud.Alerts.Alert(56, "§H사건이나 결정의 제한 시간§!", "다음 사건 또는 결정이 곧 만료됩니다:\n$LIST$§G우클릭§!으로 무시", 0);
            case 39 -> new CountryHud.Alerts.Alert(39, "§H자원 부족§!", "필요: §Y석유 (3)§!, §Y강철 (12)§!\n공장에 자원이 부족하면 장비 생산 §R속도가 감소§!합니다.\n"
                    + "§GShift + 클릭§!하여 부족한 자원을 충당할 만큼의 민간공장을 배정해 자동 수입을 활성화합니다.\n§G우클릭§!하여 무시", 2, List.of("OIL", "IRON"));
            case 52 -> unassigned(3);
            default -> new CountryHud.Alerts.Alert(index, SOURCE.getOrDefault(index, List.of("", "")).getFirst(), SOURCE.getOrDefault(index, List.of("", "")).getLast(), index == 39 || index == 23 ? 2 : index == 64 ? 1 : 0);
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
        for (int i = 1; i <= tracked; i++) available.add(new CountryHud.DecisionAlerts.Item("hoi-test-alert-decision-" + i, HudMenuGlowTest.DECISIONS.get(i - 1), 0));
        available.add(new CountryHud.DecisionAlerts.Item(MUTED.id(), MUTED.name(), 0));
        return hud.withDecisionAlerts(available.size(), new CountryHud.DecisionAlerts(available, timeouts, HudMenuGlowTest.texts()));
    }
    private static CountryHud balance(CountryHud hud) {
        var alerts = hud.decisionAlerts();
        var available = alerts.available().stream().map(item -> item.id().equals("hoi-test-alert-decision-2") ? new CountryHud.DecisionAlerts.Item(item.id(), "연정 협력 요청", item.days()) : item).toList();
        return hud.withDecisionAlerts(available.size(), new CountryHud.DecisionAlerts(available, alerts.timeouts(), alerts.texts()));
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
            check(HudAlertBar.tooltip(alert(55), listed, country).equals("§H결정 사용 가능§!" + delayed + "다음 결정을 내릴 수 있습니다:\n - 감염자 자택격리\n - 민주당과 협치\n - 한일관계 개선 시도\n"
                    + " - K2C1 교체사업\n - 돌봄 서비스 제공\n...그 외 §H7§!개 더\n§G우클릭§!으로 무시"), "The decision alert lists five tracked decisions and counts every tracked one: " + HudAlertBar.tooltip(alert(55), listed, country));
            var five = decisions(with(hud, 55), 5, List.of());
            check(HudAlertBar.tooltip(alert(55), five, country).equals("§H결정 사용 가능§!" + delayed + "다음 결정을 내릴 수 있습니다:\n - 감염자 자택격리\n - 민주당과 협치\n - 한일관계 개선 시도\n"
                    + " - K2C1 교체사업\n - 돌봄 서비스 제공\n§G우클릭§!으로 무시"), "No more line at the tooltip limit");
            check(HudAlertBar.tooltip(alert(56), listed, country).equals("§H사건이나 결정의 제한 시간§!" + delayed + "다음 사건 또는 결정이 곧 만료됩니다:\n- §H민정 이양 약속§!(§H12§!§H일 남음§!)\n"
                    + "- §H경제개발5개년 계획 실시§!(§H5§!§H일 남음§!)\n- §H공적들의 움직임§!(§H20§!§H일 남음§!)\n§G우클릭§!으로 무시"), "The timeout alert lists events, tracked decisions and missions: " + HudAlertBar.tooltip(alert(56), listed, country));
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
        game.waitTicks(2);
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
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(c -> { c.options.guiScale().set(2); HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE))); c.getSoundManager().addListener(listener); });
        try {
            game.setScreen(() -> new MapCursor());
            game.getInput().setCursorPos(960, 1000);
            game.waitTicks(3);
            check(game.computeOnClient(c -> HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList()).equals(NATIVE), "The alert button keeps the original order");
            game.waitTicks(2);
            var idle = HudMenuGlowTest.read(game, "hoi-alert-bar-screen-2560x1440-gui2");
            int[] up = game.computeOnClient(c -> sheet("")), over = game.computeOnClient(c -> sheet("_over")), down = game.computeOnClient(c -> sheet("_down"));
            int[][] red = game.computeOnClient(c -> glow("red")), yellow = game.computeOnClient(c -> glow("yellow"));
            for (int slot = 0; slot < NATIVE.size(); slot++)
                icon(idle, up, NATIVE.get(slot) == 39 ? red : yellow, NATIVE.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "alert button");
            game.waitTicks(2);
            game.waitTicks(2);
            int noise = changed(idle, HudMenuGlowTest.read(game, "hoi-alert-bar-screen-again-2560x1440-gui2"), NATIVE.size());
            heard.clear();
            game.getInput().setCursorPos(LEFT + 2 * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(25);
            game.runOnClient(c -> {
                check(HudMenuBar.suffix(HudAlertBar.control(11)).equals("_over") && HudMenuBar.suffix(HudAlertBar.control(10)).isEmpty(), "Only the alert under the cursor takes its hover frame");
                check(heard.stream().filter("ui.menu_over"::equals).count() == 1, "Hovering an alert plays the original over sound once: " + heard);
                check(HudAlertBar.covers((LEFT + 2 * HudAlertBar.STEP_X + 23) / 2.0, (TOP + 21) / 2.0) && !HudAlertBar.covers((LEFT + 8 * HudAlertBar.STEP_X + 23) / 2.0, (TOP + 21) / 2.0)
                        && !HudAlertBar.covers((LEFT + 23) / 2.0, (TOP + HudAlertBar.STEP_Y + 21) / 2.0), "The map ignores only the drawn alert icons");
            });
            game.waitTicks(2);
            var hover = HudMenuGlowTest.read(game, "hoi-alert-bar-hover-2560x1440-gui2");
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
            game.runOnClient(c -> check(HudMenuBar.suffix(HudAlertBar.control(52)).equals("_down") && DialogCoordinator.contentScreen() instanceof MapCursor, "A held alert shows its pressed frame and an alert without a view opens nothing"));
            game.waitTicks(2);
            var pressed = HudMenuGlowTest.read(game, "hoi-alert-bar-press-2560x1440-gui2");
            icon(pressed, down, yellow, 52, LEFT + 6 * HudAlertBar.STEP_X, TOP, LEFT + 6 * HudAlertBar.STEP_X + 30, "pressed");
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            game.waitTicks(2);
            check(game.computeOnClient(c -> HudMenuBar.suffix(HudAlertBar.control(52))).equals("_over"), "Releasing the alert returns it to its hover frame");
            check(heard.stream().noneMatch(path -> !path.equals("ui.menu_over")), "Alert clicks have no click sound in the original: " + heard);
            game.getInput().setCursorPos(LEFT + 3 * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(2);
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            game.waitTicks(2);
            long[] clocks = game.computeOnClient(c -> new long[]{UiGlow.shown(HudAlertBar.control(12)), UiGlow.shown(HudAlertBar.control(14))});
            game.runOnClient(c -> {
                check(HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList().equals(List.of(8, 10, 11, 14, 36, 52, 39)), "Right-clicking an alert hides it and closes the gap");
                ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE)));
            });
            game.waitTicks(2);
            game.runOnClient(c -> {
                check(!HudAlertBar.update(ClientCampaignHud.hud(), country).stream().map(CountryHud.Alerts.Alert::index).toList().contains(12), "The server repeating an active alert keeps it hidden");
                check(UiGlow.shown(HudAlertBar.control(12)) == clocks[0] && UiGlow.shown(HudAlertBar.control(14)) > clocks[1], "A hidden alert stops glowing");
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
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(c -> { HudMenuBar.clear(); ClientCampaignHud.accept(HudPayloads.State.of(country, with(hud, NATIVE))); });
        game.setScreen(() -> new MapDetail(tokyo));
        game.getInput().setCursorPos(1800, 1000);
        game.waitTicks(3);
        game.waitTicks(2);
        var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-map-detail-2560x1440-gui2");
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
                check(DialogCoordinator.contentScreen() instanceof MapCursor, "An alert without an original view opens nothing");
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
            game.takeScreenshot("hoi-alert-bar-research-free-slot-2560x1440-gui2");
            shortage(game, country, hud, requests.get("industry"));
            map(game, country, hud);
            diplomacy(game, country, hud, requests.get("industry"));
            progress(game, country, hud, requests.get("focus"));
            intelligence(game, country, hud);
            raids(game, country, hud);
            naval(game, country, hud);
        } finally {
            game.setScreen(() -> null);
            game.runOnClient(c -> {
                for (var type : List.<CustomPacketPayload.Type<?>>of(DecisionPayloads.Request.TYPE, IndustryConstructionPayloads.Request.TYPE, IndustryPayloads.Request.TYPE, FocusPayloads.Request.TYPE, ResearchPayloads.Request.TYPE,
                        HudPayloads.Alert.TYPE, CountryPayloads.Request.TYPE, DiplomacyWorldTensionPayloads.Request.TYPE, OccupationPayloads.Request.TYPE, CommanderHudPayloads.Open.TYPE, MenuPayloads.Refresh.TYPE, AgencyPayloads.Request.TYPE))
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
            game.runOnClient(c -> check(DialogCoordinator.contentScreen() instanceof MapCursor && heard.contains("ui.click"), "Shift-click opens nothing and plays the original default click: " + heard));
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
        var goals = new CountryHud.Alerts.Alert(20, "§H사용 가능한 전쟁 명분§!", "§T일본국: 합병 (선택한 주를 합병합니다.)§!\n§T조선민주주의인민공화국: 합병 (선택한 주를 합병합니다.)§!\n§G우클릭§!하여 무시", 0, List.of("JAP", "PRK"));
        var paused = new CountryHud.Alerts.Alert(42, "§H외교적 행동을 진행할 수 없음§!", "정치력이 부족하여 일부 외교적 행동을 진행할 수 없습니다.\n정치력 획득에 차질이 없도록 이 활동들을 취소하는 것을 고려하십시오.\n\n영향받은 관계:\n오스트레일리아 연방\n일본국", 0, List.of("AST", "JAP"));
        var resistance = new CountryHud.Alerts.Alert(40, "§H점령에 대한 저항!§!", "§H높은 수준의 저항:§!\n평양\n평안남도\n\n§G우클릭§!하여 무시", 2, List.of("hoi:tfr/state/1", "hoi:tfr/state/2"));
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
            check(click(24, 0) && DialogCoordinator.contentScreen() instanceof MapCursor, "A faction member's war goal opens nothing as in the original");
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
    private static final List<CountryHud.Alerts.Alert> PROGRESS = List.of(
            new CountryHud.Alerts.Alert(15, "§H정부 설정§!", "§T다음 변경 가능:§!\n - §H세법§!\n\n§T권력의 균형:§!\n$LIST$\n§G우클릭§!하여 무시", 0, List.of("ideas", "hoi-test-alert-decision-2")),
            new CountryHud.Alerts.Alert(32, "§H국가중점이 진행되지 않고 있습니다!§!", "조건이 충족되지 않아 §Y국가중점§! 진행이 멈췄습니다.\n§G우클릭§!하여 무시", 0),
            new CountryHud.Alerts.Alert(65, "§Y교리 사용 가능§!", "새로운 교리를 잠금 해제할 수 있습니다: \n특수부대 - §H대교리§!\n보병 - §H하위 교리§!\n야포 - §H하위 교리§!\n잠수함 - §H하위 교리§!\n§G우클릭§!하여 무시", 0,
                    List.of("special_forces", "land", "land", "naval")),
            new CountryHud.Alerts.Alert(66, "§Y장교단 설정§!", "고문:\n다음을 선택할 수 있습니다:\n§Y육군참모총장\n최고사령부§!\n육군 정신:\n다음을 선택할 수 있습니다:\n§Y공군의 정신\n육군의 정신§!\n§G우클릭§!하여 무시", 0),
            new CountryHud.Alerts.Alert(69, "§H군수 산업체 특성 잠금 해제§!", "다음 군수 산업체의 특성을 잠금 해제할 수 있습니다:\n현대로템\n한화에어로스페이스\n§G우클릭§!으로 무시", 0,
                    List.of("organization_a", "organization_b")),
            new CountryHud.Alerts.Alert(78, "§H연료 고갈§!", "필요 자원: §Y석유(0)§!\n석유는 차량, 항공기, 함선을 효과적으로 운용하는 데 필요합니다.\n\n"
                    + "§Y육군§!\n연료 보유량이 §Y25.0%§! 이하가 되면 전투 능력치가 떨어지기 시작합니다.\n연료 §Y0%§! 시:\n속도: §R-60.0%§!\n전투 능력치(연료 소모 장비): §R-90.0%§!\n훈련 경험치 획득량: 매일 §R0.0%§!\n\n"
                    + "§Y공군§!\n연료 고갈 시:\n임무 효율: §R-75.0%§!\n\n§Y해군§!\n연료 고갈 시:\n속도: §R-75.0%§!\n공격: §R-50.0%§!\n잠수함 어뢰 공격: §R-80.0%§!\n\n§G우클릭§!하여 무시", 0, List.of("low")),
            new CountryHud.Alerts.Alert(67, "적의 군수 공습으로 인해 열차를 잃고 있습니다!", "§G우클릭§!하여 무시", 2, List.of("north")));
    private static void progress(ClientGameTestContext game, String country, CountryHud hud, AtomicInteger focus) {
        var sent = new CopyOnWriteArrayList<HudPayloads.Alert>();
        var opened = new CopyOnWriteArrayList<CommanderHudPayloads.Open>();
        var menus = new AtomicInteger();
        game.runOnClient(c -> {
            CommanderHudPayloads.registerPayloadTypes(); DoctrinePayloads.registerPayloadTypes();
            ServerPlayNetworking.unregisterGlobalReceiver(HudPayloads.Alert.TYPE.id());
            check(ServerPlayNetworking.registerGlobalReceiver(HudPayloads.Alert.TYPE, (packet, context) -> sent.add(packet))
                    && ServerPlayNetworking.registerGlobalReceiver(CommanderHudPayloads.Open.TYPE, (packet, context) -> opened.add(packet)), "The progress alert fixture must own its temporary receivers");
            receive(MenuPayloads.Refresh.TYPE, menus);
        });
        game.waitTicks(4);
        var full = balance(decisions(of(hud, PROGRESS.toArray(CountryHud.Alerts.Alert[]::new)), 3, List.of()));
        var government = PROGRESS.getFirst();
        var order = PROGRESS.stream().map(CountryHud.Alerts.Alert::index).toList();
        game.runOnClient(c -> {
            HudMenuBar.clear();
            var made = new CountryHud.Alerts.Alert(55, alert(55).title(), alert(55).text(), 0, List.of("hoi-test-alert-decision-2"));
            var both = balance(decisions(of(hud, government, made), 3, List.of()));
            check(shown(country, both).equals(List.of(15, 55)), "Government and ordinary decision alerts show together");
            String delayed = ProtocolTooltip.DELAYED + "\n", open = "§H정부 설정§!" + delayed + "§T다음 변경 가능:§!\n - §H세법§!\n\n";
            check(HudAlertBar.tooltip(government, both, country).equals(open + "§T권력의 균형:§!\n - 연정 협력 요청\n\n§G우클릭§!하여 무시"), "Balance of power decisions are listed below the open laws: " + HudAlertBar.tooltip(government, both, country));
            check(HudAlertBar.tooltip(made, both, country).equals("§H결정 사용 가능§!" + delayed + "다음 결정을 내릴 수 있습니다:\n - 감염자 자택격리\n - 한일관계 개선 시도\n§G우클릭§!으로 무시"),
                    "The decision alert leaves balance of power decisions out: " + HudAlertBar.tooltip(made, both, country));
            var lawsOnly = decisions(of(hud, government), 1, List.of());
            check(shown(country, lawsOnly).equals(List.of(15)) && HudAlertBar.tooltip(government, lawsOnly, country).equals(open + "§G우클릭§!하여 무시"),
                    "Without a tracked balance decision only the open laws remain: " + HudAlertBar.tooltip(government, lawsOnly, country));
            var muted = new CountryHud.Alerts.Alert(15, government.title(), "§T권력의 균형:§!\n$LIST$\n§G우클릭§!하여 무시", 0, List.of(MUTED.id()));
            check(shown(country, decisions(of(hud, muted), 1, List.of())).isEmpty(), "A muted balance decision raises no alert");
            check(shown(country, decisions(of(hud, new CountryHud.Alerts.Alert(55, made.title(), made.text(), 0, List.of("hoi-test-alert-decision-1"))), 1, List.of())).isEmpty(), "Balance decisions alone raise no ordinary decision alert");
            var low = PROGRESS.get(5);
            var refilling = new CountryHud.Alerts.Alert(78, low.title(), low.text(), 0);
            check(shown(country, of(hud, refilling)).isEmpty(), "Fuel above the penalty level raises no alert");
            check(shown(country, of(hud, low)).equals(List.of(78)) && shown(country, of(hud, refilling)).equals(List.of(78)), "The fuel alert stays until the server reports a filled buffer");
            check(shown(country, of(hud)).isEmpty() && shown(country, of(hud, refilling)).isEmpty(), "A finished fuel alert needs fuel below the penalty level to return");
            check(shown(country, of(hud, low)).equals(List.of(78)), "Fuel below the penalty level raises the alert again");
            HudAlertBar.hide(low);
            check(shown(country, of(hud, refilling)).isEmpty() && shown(country, of(hud, low)).isEmpty(), "A dismissed fuel alert stays hidden while the server keeps it");
        });
        for (int hovered : List.of(15, 65, 66, 78)) {
            reset(game, country, full);
            game.getInput().setCursorPos(960, 1000);
            game.waitTicks(2);
            if (hovered == 15) {
                var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-progress-2560x1440-gui2");
                int[] icons = game.computeOnClient(c -> sheet(""));
                int[][] red = game.computeOnClient(c -> glow("red")), yellow = game.computeOnClient(c -> glow("yellow"));
                for (int slot = 0; slot < order.size(); slot++)
                    icon(shot, icons, order.get(slot) == 67 ? red : yellow, order.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "progress");
            }
            game.getInput().setCursorPos(LEFT + order.indexOf(hovered) * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(25);
            tooltip(game, "progress", PROGRESS.get(order.indexOf(hovered)));
        }
        game.getInput().setCursorPos(960, 1000);
        for (var target : Map.of(15, MenuTab.POLITICS, 66, MenuTab.OFFICER_CORPS).entrySet()) {
            reset(game, country, full);
            int before = menus.get();
            game.runOnClient(c -> check(click(target.getKey(), 0) && pendingTab() == target.getValue(), "Alert " + target.getKey() + " asks for its own menu tab: " + pendingTab()));
            game.waitTicks(3);
            check(menus.get() > before, "Alert " + target.getKey() + " asks the server for its menu");
            game.runOnClient(c -> NetworkScreens.cancelOpen());
        }
        reset(game, country, full);
        int before = focus.get();
        game.runOnClient(c -> check(click(32, 0), "The stopped focus alert takes its click"));
        game.waitFor(c -> DialogCoordinator.contentScreen() instanceof FocusScreen);
        game.waitTicks(3);
        check(focus.get() > before, "The stopped focus alert asks the server for the focus tree");
        reset(game, country, full);
        for (String folder : List.of("special_forces", "land", "land", "naval", "special_forces")) {
            game.runOnClient(c -> check(click(65, 0) && DialogCoordinator.contentScreen() instanceof DoctrineScreen screen && screen.folder().equals(folder), "Each doctrine click opens the folder of the next listed line: " + folder));
            game.waitTicks(1);
        }
        reset(game, country, full);
        game.runOnClient(c -> check(click(67, 0) && click(69, 0) && click(69, 0) && click(69, 0), "The train and organization alerts take their clicks"));
        game.waitFor(c -> opened.size() == 3 && !sent.isEmpty());
        check(sent.equals(List.of(new HudPayloads.Alert(country, 67, false, "north"))), "The train alert shows the raided region: " + sent);
        check(opened.equals(java.util.stream.Stream.of("organization_a", "organization_b", "organization_a").map(id -> new CommanderHudPayloads.Open(CommanderHudPayloads.Mode.ORGANIZATION, id)).toList()),
                "Organization clicks walk through the listed organizations: " + opened);
        reset(game, country, full);
        game.runOnClient(c -> check(click(78, 0), "The fuel alert takes its click"));
        game.waitFor(c -> DialogCoordinator.contentScreen() instanceof IndustryScreen);
        check(game.computeOnClient(c -> tab()) == MenuTab.TRADE, "The fuel alert opens the trade view");
    }
    private static final List<CountryHud.Alerts.Alert> INTELLIGENCE = List.of(
            new CountryHud.Alerts.Alert(61, "다음 국가의 암호를 해독하는 데 성공했습니다:\n\n§H중화인민공화국§!\n§H조선민주주의인민공화국§!\n", "§G클릭§!하여 암호부 창 열기", 0, List.of("PRC", "PRK")),
            new CountryHud.Alerts.Alert(62, "§R현재 해독 중인 적 암호가 없습니다.§!", "§G클릭§!하여 암호부 창 열기", 0),
            new CountryHud.Alerts.Alert(64, "공작원을 모집할 수 있습니다", "§G클릭§!하여 모집 창 열기\n§G우클릭§!하여 무시", 1));
    private static void intelligence(ClientGameTestContext game, String country, CountryHud hud) {
        var opened = new AtomicInteger();
        var ready = new AtomicBoolean(true);
        game.runOnClient(c -> {
            check(ServerPlayNetworking.registerGlobalReceiver(AgencyPayloads.Request.TYPE, (packet, context) -> {
                if (packet.kind() != AgencyPayloads.Kind.OPEN) return;
                opened.incrementAndGet();
                ServerPlayNetworking.send(context.player(), AgencyPayloads.Response.of(agency(packet.session(), country, ready.get())));
            }), "The intelligence alert fixture must own its temporary receiver");
        });
        game.waitTicks(4);
        var full = of(hud, INTELLIGENCE.toArray(CountryHud.Alerts.Alert[]::new));
        var order = INTELLIGENCE.stream().map(CountryHud.Alerts.Alert::index).toList();
        game.runOnClient(c -> {
            HudMenuBar.clear();
            check(shown(country, full).equals(order), "Intelligence alerts follow their categories: " + shown(country, full));
            INTELLIGENCE.forEach(HudAlertBar::hide);
            check(shown(country, full).isEmpty(), "Dismissed intelligence alerts stay hidden: " + shown(country, full));
            var broken = INTELLIGENCE.getFirst();
            var fewer = new CountryHud.Alerts.Alert(61, broken.title(), broken.text(), 0, List.of("PRK"));
            check(shown(country, of(hud, fewer, INTELLIGENCE.get(1), INTELLIGENCE.get(2))).isEmpty(), "A dismissed cipher alert ignores the countries it already listed");
            var more = new CountryHud.Alerts.Alert(61, broken.title(), broken.text(), 0, List.of("JAP", "PRC", "PRK"));
            check(shown(country, of(hud, more, INTELLIGENCE.get(1), INTELLIGENCE.get(2))).equals(List.of(61)), "A newly broken cipher brings only its own alert back");
        });
        for (int hovered : order) {
            reset(game, country, full);
            game.getInput().setCursorPos(960, 1000);
            game.waitTicks(2);
            if (hovered == 61) {
                var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-intelligence-2560x1440-gui2");
                int[] icons = game.computeOnClient(c -> sheet(""));
                int[][] yellow = game.computeOnClient(c -> glow("yellow"));
                for (int slot = 0; slot < order.size(); slot++) icon(shot, icons, yellow, order.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "intelligence");
            }
            game.getInput().setCursorPos(LEFT + order.indexOf(hovered) * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(25);
            tooltip(game, "intelligence", INTELLIGENCE.get(order.indexOf(hovered)));
        }
        game.getInput().setCursorPos(960, 1000);
        for (int index : List.of(61, 62)) {
            reset(game, country, full);
            int before = opened.get();
            game.runOnClient(c -> check(click(index, 0), "Alert " + index + " takes its click"));
            game.waitFor(c -> DialogCoordinator.contentScreen() instanceof AgencyScreen screen && screen.snapshot() != null);
            game.waitTicks(3);
            check(opened.get() == before + 1 && game.computeOnClient(c -> agencyGroup()).equals("cryptology"), "Alert " + index + " opens the cryptology department");
            check(game.computeOnClient(c -> c.gui.screen() == DialogCoordinator.contentScreen()), "Alert " + index + " opens no further window");
            if (index == 61) game.takeScreenshot("hoi-alert-bar-intelligence-cryptology-2560x1440-gui2");
        }
        for (boolean open : List.of(true, false)) {
            reset(game, country, full);
            ready.set(open);
            game.runOnClient(c -> check(click(64, 0), "The recruitment alert takes its click"));
            game.waitFor(c -> DialogCoordinator.contentScreen() instanceof AgencyScreen screen && screen.snapshot() != null);
            game.waitTicks(3);
            String window = game.computeOnClient(c -> c.gui.screen().getClass().getSimpleName());
            check(window.equals(open ? "AgencyCandidates" : "AgencyScreen"), "The recruitment window opens only while an operative can be hired: " + window);
            if (open) game.takeScreenshot("hoi-alert-bar-intelligence-recruit-2560x1440-gui2");
        }
        ready.set(true);
        game.setScreen(() -> null);
        game.runOnClient(c -> NetworkScreens.openAgency());
        game.waitFor(c -> DialogCoordinator.contentScreen() instanceof AgencyScreen screen && screen.snapshot() != null);
        game.waitTicks(3);
        check(game.computeOnClient(c -> agencyGroup().equals("operations") && c.gui.screen() instanceof AgencyScreen), "The menu button still opens the agency on its operations");
    }
    private static final List<CountryHud.Alerts.Alert> RAIDS = List.of(
            new CountryHud.Alerts.Alert(73, "§Y습격 가능§!", "다음 습격 생성 가능:\n  §Y유전 폭격§!", 0, List.of("hoi:tfr/province/7144", "hoi:tfr/province/7792", "hoi:tfr/province/11843")),
            new CountryHud.Alerts.Alert(74, "§Y습격 개시 준비됨§!", "다음 습격 준비 완료:\n  §Y£resources_strip|1  §H바인궈렁§! §H유전§!에 대한 유전 폭격§!", 0, List.of("hoi:tfr/province/7792")),
            new CountryHud.Alerts.Alert(76, "§Y습격 완료§!", "£resources_strip|1  §H바인궈렁§! §H유전§!에 §H유전 폭격§!(을)를 완료했습니다. 습격은 제한적인 성공(으)로 끝났습니다.\n", 0, List.of("hoi:tfr/province/7792")),
            new CountryHud.Alerts.Alert(77, "§Y적의 습격 실행§!", "£resources_strip|1  §H바인궈렁§! §H유전§!(이)가 §H유전 폭격§!(을)를 당했습니다. 습격은 제한적인 성공(으)로 끝났습니다.\n", 0, List.of("hoi:tfr/province/7792")));
    private static void raids(ClientGameTestContext game, String country, CountryHud hud) {
        var asked = new CopyOnWriteArrayList<HudPayloads.Alert>();
        game.runOnClient(c -> {
            ServerPlayNetworking.unregisterGlobalReceiver(HudPayloads.Alert.TYPE.id());
            check(ServerPlayNetworking.registerGlobalReceiver(HudPayloads.Alert.TYPE, (packet, context) -> asked.add(packet)), "The raid alert fixture must own its temporary receiver");
        });
        game.waitTicks(4);
        var full = of(hud, RAIDS.toArray(CountryHud.Alerts.Alert[]::new));
        var order = RAIDS.stream().map(CountryHud.Alerts.Alert::index).toList();
        for (var hovered : RAIDS) {
            reset(game, country, full);
            game.getInput().setCursorPos(960, 1000);
            game.waitTicks(2);
            if (hovered == RAIDS.getFirst()) {
                var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-raids-2560x1440-gui2");
                int[] icons = game.computeOnClient(c -> sheet(""));
                int[][] yellow = game.computeOnClient(c -> glow("yellow"));
                for (int slot = 0; slot < order.size(); slot++) icon(shot, icons, yellow, order.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "raids");
            }
            game.getInput().setCursorPos(LEFT + order.indexOf(hovered.index()) * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(25);
            tooltip(game, "raids", hovered);
        }
        game.getInput().setCursorPos(960, 1000);
        reset(game, country, full);
        var targets = RAIDS.getFirst().targets();
        game.runOnClient(c -> {
            for (int press = 0; press < targets.size(); press++) check(click(73, 0), "The raid alert takes its click");
            check(click(74, 0) && click(73, InputConstants.MOD_SHIFT) && click(76, 0) && click(77, 0), "Every raid alert takes its click");
            check(DialogCoordinator.contentScreen() instanceof MapCursor, "A raid alert opens no window");
        });
        game.waitTicks(4);
        check(asked.equals(List.of(new HudPayloads.Alert(country, 73, false, targets.get(0)), new HudPayloads.Alert(country, 73, false, targets.get(1)), new HudPayloads.Alert(country, 73, false, targets.get(2)),
                new HudPayloads.Alert(country, 74, false, targets.get(1)), new HudPayloads.Alert(country, 73, true, targets.get(0)), new HudPayloads.Alert(country, 76, false, targets.get(1)),
                new HudPayloads.Alert(country, 77, false, targets.get(1)))), "Each raid alert walks through its own targets: " + asked);
    }
    private static CountryHud.Alerts.Alert combats(String... targets) {
        return new CountryHud.Alerts.Alert(22, "§R해상 전투§!\n\n중요 함대로 표시한 함대에 $NUM|H$개의 새로운 해상 전투가 있습니다.", "§G클릭§!으로 전투 전환\n§G우클릭§!으로 현재 전투 무시", 2, List.of(targets));
    }
    private static CountryHud.Alerts.Alert spotted(String... targets) {
        return new CountryHud.Alerts.Alert(60, "§R적 해군 발견§!\n\n중요 함대로 표시한 함대 옆 지역에 $NUM|H$개의 새로운 탐지가 있습니다.", "§G클릭§!으로 탐지 전환\n§G우클릭§!으로 현재 탐지 무시", 2, List.of(targets));
    }
    private static CountryHud.Alerts.Alert results(int index, int count) {
        String kind = index == 33 ? "해상 전투" : index == 41 ? "수송선 습격 전투" : "항구 타격", icon = index == 33 ? "mapicon_naval_battle_result_text" : index == 41 ? "topbar_convoys" : "mapicon_port_strike_result_text";
        String list = IntStream.range(0, Math.min(count, 10)).mapToObj(i -> (i % 2 == 0 ? "§G(승리)§!" : "§R(패배)§!") + (index == 44 ? " 나진 항구 공격" : " 동해 전투") + ": £flag_KOR " + (6 - i % 3) + " - £flag_PRK " + i % 4).collect(Collectors.joining("\n"));
        return new CountryHud.Alerts.Alert(index, "§H읽지 않은 " + kind + " 결과§!", "읽지 않은 " + kind + " 결과가 있습니다:\n" + list + (count > 10 ? "\n그 외 §Y" + (count - 10) + "§!개의 보고서 더 있음" : "")
                + "\n\n§G클릭§!하여 다음 결과를 중앙에 표시합니다.\n지역의 £" + icon + " 아이콘을 §G클릭§!하여 보고서를 읽습니다.\n무시하려면 §G우클릭§!하십시오. 동일한 유형의 읽지 않은 지도상의 보고가 모두 무시됩니다.",
                0, IntStream.range(0, count).mapToObj(i -> "result-" + i).toList());
    }
    private static final List<CountryHud.Alerts.Alert> NAVAL = List.of(
            new CountryHud.Alerts.Alert(17, "§H이송 중인 의용군§!", "§H1§!개 사단을 §H조선민주주의인민공화국§!(으)로 파견하는 중\n (예상 도착일: 5 1월, 2020)\n§H2§!개 사단을 §H대한민국§!(으)로 돌려보내는 중\n (예상 도착일: 9 1월, 2020)\n", 0),
            results(33, 12), results(41, 2), results(44, 2), combats("sea_1|force-1", "sea_1|force-2", "sea_2|force-3"),
            new CountryHud.Alerts.Alert(28, "§H대형함의 §R내구도 낮음§!§!", "§H제11전투전대§! 소속 대형함 §R2§!척의 내구도가 낮습니다.\n§G우클릭§!하여 무시", 2, List.of("force-1")),
            spotted("patrol-1|enemy-1", "patrol-2|enemy-2"));
    private static CountryHud.Alerts.Alert listed(int index) {
        return HudAlertBar.update(ClientCampaignHud.hud(), ClientCampaignHud.country()).stream().filter(alert -> alert.index() == index).findFirst().orElse(null);
    }
    private static void receive(ClientGameTestContext game, String country, CountryHud hud) { game.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of(country, hud))); }
    private static void naval(ClientGameTestContext game, String country, CountryHud hud) {
        var asked = new CopyOnWriteArrayList<HudPayloads.Alert>();
        game.runOnClient(c -> {
            ServerPlayNetworking.unregisterGlobalReceiver(HudPayloads.Alert.TYPE.id());
            check(ServerPlayNetworking.registerGlobalReceiver(HudPayloads.Alert.TYPE, (packet, context) -> {
                asked.add(packet);
                if (packet.index() == 28) ServerPlayNetworking.send(context.player(), new HudPayloads.Selection("NAVY", List.of("force-1")));
            }), "The naval alert fixture must own its temporary receiver");
        });
        game.waitTicks(4);
        var full = of(hud, NAVAL.toArray(CountryHud.Alerts.Alert[]::new));
        var order = NAVAL.stream().map(CountryHud.Alerts.Alert::index).toList();
        for (var hovered : NAVAL) {
            reset(game, country, full);
            game.getInput().setCursorPos(960, 1000);
            game.waitTicks(2);
            check(game.computeOnClient(c -> shown(country, full)).equals(order), "The naval alerts keep the original category order");
            if (hovered == NAVAL.getFirst()) {
                var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-naval-2560x1440-gui2");
                int[] icons = game.computeOnClient(c -> sheet(""));
                for (int slot = 0; slot < order.size(); slot++) {
                    String color = NAVAL.get(slot).category() == CountryHud.Alerts.Alert.HIGH ? "red" : "yellow";
                    icon(shot, icons, game.computeOnClient(c -> glow(color)), order.get(slot), LEFT + slot * HudAlertBar.STEP_X, TOP, Integer.MAX_VALUE, "naval");
                }
            }
            game.getInput().setCursorPos(LEFT + order.indexOf(hovered.index()) * HudAlertBar.STEP_X + 23, TOP + 21);
            game.waitTicks(25);
            tooltip(game, "naval", game.computeOnClient(c -> listed(hovered.index())));
        }
        game.getInput().setCursorPos(960, 1000);
        reset(game, country, full);
        game.runOnClient(c -> {
            check(listed(22).title().contains("함대에 §H3§!개") && listed(60).title().contains("지역에 §H2§!개"), "The naval titles count the remaining entries");
            check(click(17, 0) && click(17, 0, InputConstants.MOUSE_BUTTON_RIGHT) && listed(17) != null, "The volunteer alert has no click and cannot be dismissed");
            for (int press = 0; press < 4; press++) check(click(22, 0), "The naval combat alert takes its click");
            check(click(22, 0, InputConstants.MOUSE_BUTTON_RIGHT) && listed(22) == null, "A right click dismisses the current combats");
            check(click(60, 0) && click(60, InputConstants.MOD_SHIFT) && click(60, 0, InputConstants.MOUSE_BUTTON_RIGHT) && listed(60) == null, "A right click dismisses the current contacts");
        });
        receive(game, country, of(hud, combats("sea_1|force-1", "sea_3|force-4"), spotted("patrol-2|enemy-2")));
        game.runOnClient(c -> {
            check(listed(22).targets().equals(List.of("sea_3|force-4")) && listed(22).title().contains("함대에 §H1§!개"), "Only a new combat brings the alert back");
            check(listed(60) == null, "A dismissed contact stays dismissed while it lasts");
        });
        receive(game, country, of(hud, spotted("patrol-1|enemy-1", "patrol-2|enemy-2")));
        game.runOnClient(c -> check(listed(60).targets().equals(List.of("patrol-1|enemy-1")), "A contact that was lost is reported again"));
        game.waitTicks(4);
        check(asked.equals(List.of(new HudPayloads.Alert(country, 22, false, "sea_1|force-1"), new HudPayloads.Alert(country, 22, false, "sea_1|force-2"), new HudPayloads.Alert(country, 22, false, "sea_2|force-3"),
                new HudPayloads.Alert(country, 22, false, "sea_1|force-1"), new HudPayloads.Alert(country, 60, false, "patrol-1|enemy-1"), new HudPayloads.Alert(country, 60, true, "patrol-2|enemy-2"))),
                "The combat and contact alerts walk through their entries: " + asked);
        asked.clear();
        reset(game, country, full);
        game.runOnClient(c -> {
            check(click(33, 0) && click(33, 0) && click(41, 0) && click(44, 0), "The result alerts take their clicks");
            var lines = HudAlertBar.tooltip(listed(33), ClientCampaignHud.hud(), country).split("\n");
            int first = IntStream.range(0, lines.length).filter(i -> lines[i].contains("£flag_KOR")).findFirst().orElseThrow();
            check(lines[first].startsWith("§H§G(승리)§!") && lines[first + 1].endsWith("£flag_PRK 1§!") && !lines[first + 2].contains("§H"), "The visited results are highlighted: " + lines[first] + " / " + lines[first + 1]);
        });
        game.getInput().setCursorPos(LEFT + order.indexOf(33) * HudAlertBar.STEP_X + 23, TOP + 21);
        game.waitTicks(25);
        game.takeScreenshot("hoi-alert-bar-naval-33-visited-2560x1440-gui2");
        game.getInput().setCursorPos(960, 1000);
        receive(game, country, of(hud, results(33, 13)));
        game.runOnClient(c -> {
            check(HudAlertBar.tooltip(listed(33), ClientCampaignHud.hud(), country).contains("\n§G(승리)§! 동해 전투"), "A new result starts the list over");
            check(click(33, 0) && click(33, 0, InputConstants.MOUSE_BUTTON_RIGHT) && listed(33) == null, "A right click dismisses every unread result of its type");
        });
        receive(game, country, of(hud, results(33, 13)));
        game.runOnClient(c -> check(listed(33) == null, "The dismissed results stay hidden until the server has read them"));
        receive(game, country, of(hud, results(33, 14)));
        game.runOnClient(c -> check(listed(33) != null, "An unread result that arrived later brings the alert back"));
        game.waitTicks(4);
        check(asked.equals(List.of(new HudPayloads.Alert(country, 33, false, "result-0"), new HudPayloads.Alert(country, 33, false, "result-1"), new HudPayloads.Alert(country, 41, false, "result-0"),
                new HudPayloads.Alert(country, 44, false, "result-0"), new HudPayloads.Alert(country, 33, false, "result-0"), new HudPayloads.Alert(country, 33, false))), "The results are visited in order and read together: " + asked);
        game.runOnClient(c -> {
            check(!CommanderHud.arrived(), "The naval view has not arrived yet");
            var force = new CommanderHudPayloads.Member("force-1", "제11전투전대", "대기 중", "unit_hud/navy_destroyer", "", 1, new CommanderHudPayloads.Open(CommanderHudPayloads.Mode.NAVAL_MISSION, "force-1"));
            var fleet = new CommanderHudPayloads.Card("fleet-1", "제1함대", "", "politics/empty/leader", "", "", 1, 10, "", CommanderHudPayloads.Mode.NAVY_FLEET, new CommanderHudPayloads.Panel("", "", null, List.of(force), 1, List.of()));
            CommanderHud.accept(new CommanderHudPayloads.View(country, c.level.dimension().identifier().toString(), CommanderHudPayloads.Mode.NAVY_HQ, List.of(fleet)));
            check(CommanderHud.arrived(), "The naval view has arrived");
        });
        reset(game, country, full);
        game.runOnClient(c -> check(click(28, 0), "The damaged capital ship alert takes its click"));
        game.waitFor(c -> CommanderHud.overviewSelection(CommanderOverviewPayloads.Tab.NAVY).equals(Set.of("force-1")));
        check(asked.getLast().equals(new HudPayloads.Alert(country, 28, false)), "The damaged capital ship alert asks for the next task force: " + asked);
        game.runOnClient(c -> CommanderHud.reset());
    }
    private static AgencyView agency(String session, String country, boolean ready) {
        var candidate = new AgencyView.Candidate("hire:candidate/0", "Kim Jihun", "gfx/leaders/KOR/spy/KOR_random_spy_male_1.png", 1, "신병", "모집할 요원을 선택", List.of(), List.of());
        var items = List.of(new AgencyView.Item("recruit", "agents", "첩보원 고용", "0 / 1", "", "agency/recruit", "고용", ready, -1, List.of()),
                new AgencyView.Item(candidate.item(), "agents", candidate.name(), "", "", "", "고용", ready, -1, List.of()));
        var ciphers = List.of(cipher("PRK", "조선민주주의인민공화국", "done", 1), cipher("JAP", "일본국", "paused", .25));
        return new AgencyView(session, 1, country, "국가정보원", "", items, "", List.of(candidate), List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of(), ciphers);
    }
    private static AgencyView.Cipher cipher(String country, String name, String state, double progress) {
        return new AgencyView.Cipher(country, name, state, progress, "", "", "", "", "", false, "", "", "", false, "");
    }
    private static String agencyGroup() {
        try {
            var field = AgencyScreen.class.getDeclaredField("group"); field.setAccessible(true);
            return (String) field.get(DialogCoordinator.contentScreen());
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static MenuTab pendingTab() {
        try {
            var field = NetworkScreens.class.getDeclaredField("pendingTab"); field.setAccessible(true);
            return (MenuTab) field.get(null);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static void country(ClientGameTestContext game, int index, String expected) {
        game.runOnClient(c -> check(click(index, 0), "Alert " + index + " takes its click"));
        game.waitTicks(3);
        check(game.computeOnClient(c -> DialogCoordinator.contentScreen() instanceof DiplomacyCountryScreen screen && screen.target().equals(expected)), "Alert " + index + " shows the diplomacy view of " + expected);
        game.runOnClient(c -> {
            var event = new MouseButtonEvent(5, c.gui.screen().height / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
            check(!c.gui.screen().mouseDragged(event, 0, 1) && !c.gui.screen().mouseReleased(event), "Dragging before the country arrives does nothing");
        });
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
        game.setScreen(() -> new MapCursor());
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
    private static void tooltip(ClientGameTestContext game, String batch, CountryHud.Alerts.Alert alert) {
        var shot = HudMenuGlowTest.read(game, "hoi-alert-bar-" + batch + "-" + alert.index() + "-2560x1440-gui2");
        String text = alert.title() + alert.text();
        for (var color : Map.of(Tooltips.GOLD, List.of("§H", "§Y"), Tooltips.GOOD, List.of("§G"), Tooltips.BAD, List.of("§R")).entrySet()) {
            int pixels = 0;
            for (int y = TOP + HudAlertBar.ICON_HEIGHT; y < shot.getHeight(); y++) for (int x = 0; x < shot.getWidth(); x++) if (shade(shot.getRGB(x, y), color.getKey())) pixels++;
            boolean expected = color.getValue().stream().anyMatch(text::contains);
            check(expected ? pixels >= 20 : pixels == 0, "Alert " + alert.index() + " draws its text in the original colours: " + Integer.toHexString(color.getKey()) + " covers " + pixels + " pixels");
        }
    }
    private static boolean shade(int rgb, int color) {
        int bright = Math.max(color >> 16 & 255, color >> 8 & 255), level = bright == (color >> 16 & 255) ? rgb >> 16 & 255 : rgb >> 8 & 255;
        return level * 5 >= bright * 3 && java.util.stream.IntStream.of(16, 8, 0).allMatch(bit -> Math.abs((rgb >> bit & 255) * bright - (color >> bit & 255) * level) <= 8 * bright);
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
            int glowing = HudMenuGlowTest.composite(to, icon);
            for (int shift = 0; shift < 24; shift += 8) {
                if (Math.abs((glowing >> shift & 0xFF) - (shown >> shift & 0xFF)) > 3) { ringWrong++; break; }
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
