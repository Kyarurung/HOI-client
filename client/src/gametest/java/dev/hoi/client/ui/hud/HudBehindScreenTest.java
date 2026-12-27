package dev.hoi.client.ui.hud;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapOccupationHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.map.commander.CommanderBattleHud;
import dev.hoi.client.map.commander.CommanderBattleMarkers;
import dev.hoi.client.map.commander.CommanderCombatLogHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.commander.CommanderShipHud;
import dev.hoi.client.map.commander.CommanderUnitHud;
import dev.hoi.client.screen.ScreenKoreanMusic;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.agency.AgencyCandidates;
import dev.hoi.client.screen.agency.AgencyScreen;
import dev.hoi.client.screen.army.ArmyHeadquarters;
import dev.hoi.client.screen.commander.CommanderCaptivity;
import dev.hoi.client.screen.commander.CommanderDivisionHud;
import dev.hoi.client.screen.commander.CommanderDivisionWindow;
import dev.hoi.client.screen.commander.CommanderOverview;
import dev.hoi.client.screen.decision.DecisionScreen;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreen;
import dev.hoi.client.screen.diplomacy.DiplomacyLease;
import dev.hoi.client.screen.diplomacy.DiplomacyTargets;
import dev.hoi.client.screen.diplomacy.DiplomacyVolunteers;
import dev.hoi.client.screen.diplomacy.DiplomacyWorldTension;
import dev.hoi.client.screen.industry.IndustryConstruction;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.screen.occupation.OccupationScreen;
import dev.hoi.client.screen.research.ResearchScreen;
import dev.hoi.client.ui.hud.HudPieceChecks.Piece;
import dev.hoi.protocol.agency.AgencyPayloads;
import dev.hoi.protocol.agency.AgencyView;
import dev.hoi.protocol.commander.CommanderBattlePayloads;
import dev.hoi.protocol.commander.CommanderDivisionPayloads;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.commander.CommanderOverviewPayloads;
import dev.hoi.protocol.commander.CommanderRecordPayloads;
import dev.hoi.protocol.commander.CommanderShipPayloads;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.diplomacy.DiplomacyView;
import dev.hoi.protocol.diplomacy.DiplomacyVolunteerView;
import dev.hoi.protocol.diplomacy.DiplomacyWorldTensionPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.industry.IndustryConstructionView;
import dev.hoi.protocol.industry.IndustryPayloads;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.map.MapModePayloads;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import dev.hoi.protocol.occupation.OccupationPayloads;
import dev.hoi.protocol.raid.RaidPayloads;
import dev.hoi.protocol.research.ResearchView;
import dev.hoi.protocol.unit.UnitHud;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class HudBehindScreenTest {
    private static final int WIDTH = 1920, HEIGHT = 1080;
    private static final Gson GSON = new Gson();
    private static final Set<String> LIT = Set.of("commander/commands/theatre_combat_log_icon/frame_0");
    private static final List<String> problems = new ArrayList<>(), broken = new ArrayList<>();
    private static MenuView menu;
    private static Path folder;
    private static Path output;
    private HudBehindScreenTest() {}
    private record Scene(String name, Runnable base, Runnable open, boolean whole) {}
    private static String read(String name) {
        try { return Files.readString(folder.resolve(name + ".json")); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static <T> T gson(String name, Class<T> type) { return GSON.fromJson(read(name), type); }
    private static IndustryView industry(String name) { return new IndustryPayloads.Response(read(name)).view(); }
    private static AgencyView agency(String name) { return new AgencyPayloads.Response(read(name)).view(); }
    @SuppressWarnings("unchecked")
    private static <T> T make(Class<T> type, Object... values) {
        for (var constructor : type.getDeclaredConstructors()) if (fits(constructor.getParameterTypes(), values))
            try { constructor.setAccessible(true); return (T) constructor.newInstance(values); }
            catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        throw new AssertionError(type + " has no constructor for " + Arrays.toString(values));
    }
    private static boolean fits(Class<?>[] types, Object[] values) {
        if (types.length != values.length) return false;
        for (int i = 0; i < types.length; i++) if (values[i] != null && !types[i].isInstance(values[i]) && !(types[i] == boolean.class && values[i] instanceof Boolean) && !(types[i] == int.class && values[i] instanceof Integer)) return false;
        return true;
    }
    private static void set(Object target, String name, Object value) {
        for (Class<?> type = target instanceof Class<?> owner ? owner : target.getClass(); type != null; type = type.getSuperclass())
            try {
                var field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(Modifier.isStatic(field.getModifiers()) ? null : target, value);
                return;
            } catch (NoSuchFieldException next) { continue; }
            catch (IllegalAccessException failure) { throw new AssertionError(failure); }
        throw new AssertionError(target + " has no field " + name);
    }
    private static void call(Object target, String name, Object... values) {
        for (Class<?> type = target instanceof Class<?> owner ? owner : target.getClass(); type != null; type = type.getSuperclass())
            for (var method : type.getDeclaredMethods()) if (method.getName().equals(name) && fits(method.getParameterTypes(), values))
                try { method.setAccessible(true); method.invoke(Modifier.isStatic(method.getModifiers()) ? null : target, values); return; }
                catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        throw new AssertionError(target + " has no method " + name);
    }
    private static Minecraft client() { return Minecraft.getInstance(); }
    private static void show(Screen screen) { client().gui.setScreen(screen); }
    private static Screen shown() { return client().gui.screen() instanceof DialogStack stack ? stack.backdrop() : client().gui.screen(); }
    private static void resize(Screen screen) { screen.init(client().getWindow().getGuiScaledWidth(), client().getWindow().getGuiScaledHeight()); }
    private static void press(String label) {
        var button = shown().children().stream().filter(Button.class::isInstance).map(Button.class::cast).filter(value -> value.visible && value.getMessage().getString().equals(label)).findFirst().orElseThrow(() -> new AssertionError("No button " + label));
        shown().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX() + 2, button.getY() + 2, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
    }
    private static void dialog(String name) { DialogCoordinator.receive(DialogPayloads.Show.of(new DialogPayloads.Show(read(name), true).view().issued(UUID.randomUUID().toString(), 7), true)); }
    private static ScreenMenu politics() { return new ScreenMenu(menu, MenuTab.POLITICS, () -> {}); }
    private static IndustryScreen industry(MenuTab tab, String name) {
        var view = industry(name);
        return new IndustryScreen(tab, view.session(), view, request -> {});
    }
    private static DiplomacyCountryScreen diplomacy() { return new DiplomacyCountryScreen(new CountryPayloads.Response(UUID.randomUUID().toString(), read("kor-diplomacy-JAP")).view(), action -> {}); }
    private static AgencyScreen agencyScreen(String name) {
        var view = agency(name);
        return new AgencyScreen(null, view.session(), view, request -> {});
    }
    private static Screen construction() {
        var buildings = List.of("infrastructure", "air_base", "anti_air", "radar", "military_factory", "civilian_factory", "dockyard", "office_park", "fuel_silo", "nuclear_reactor", "fort", "coastal_fort", "port", "hub", "railway").stream().map(id -> new IndustryConstructionView.Building(id, id, "construction/" + id, true, "")).toList();
        var projects = new ArrayList<IndustryConstructionView.Project>();
        for (int i = 0; i < 8; i++) projects.add(new IndustryConstructionView.Project("p" + i, "state" + i, i % 2 == 0 ? "civilian_factory" : "military_factory", i % 2 == 0 ? "경상북도" : "서울", 1, i < 2 ? 15 : 0, 2500, 90, 10800, "§e민간공장§r"));
        var summary = new IndustryConstructionView.Summary(43, 7, 7, 25, 4, 0, 4, 1.31, 10, 21.86, 2, "건설 속도", "에너지", "소비재", "사용 중인 공장", 5, "국가 계획", "무역 상품");
        String token = UUID.randomUUID().toString();
        Consumer<Object> sink = request -> {};
        return make(IndustryConstruction.class, token, new IndustryConstructionView(token, 1, "KOR", menu.hud(), "civilian_factory", summary, buildings, projects, ""), sink);
    }
    private static Screen occupation() {
        var view = gson("occupation-return-view-before", OccupationPayloads.View.class);
        Consumer<Object> sink = request -> {};
        return make(OccupationScreen.class, view.token(), view, sink);
    }
    private static DecisionScreen decisions() {
        return new DecisionScreen(new DecisionPayloads.View("KOR", UUID.randomUUID().toString(), 1, "", 0, 0, menu.hud(), List.of()), request -> {});
    }
    private static void overview() {
        var tokens = new ArrayList<String>();
        CommanderOverview.requestObserver = request -> tokens.add(request.token());
        var screen = new CommanderOverview(CommanderOverviewPayloads.Tab.ARMY);
        show(screen);
        screen.open();
        var view = gson("kor-overview-army", CommanderOverviewPayloads.View.class);
        call(screen, "accept", new CommanderOverviewPayloads.View(tokens.getLast(), view.tab(), view.country(), view.total(), view.secondary(), view.special(), view.specialTooltip(), view.modifiers(), view.types(), view.rows(), view.footer(), view.labels(), view.error()));
    }
    private static void volunteers() {
        var armies = new ArrayList<DiplomacyVolunteerView.ArmyRow>();
        for (int i = 0; i < 6; i++) armies.add(new DiplomacyVolunteerView.ArmyRow("army-" + i, (i + 1) + " 군", "unit_hud/infantry", "사단 " + (i + 2) + "개", "남영신", "politics/empty/leader", "4", "", List.of(new DiplomacyVolunteerView.UnitCount("unit_hud/infantry", "3")), true, ""));
        show(new DiplomacyVolunteers(shown(), new DiplomacyVolunteerView(UUID.randomUUID().toString(), 1, "KOR", "JAP", "의용군 파견", "일본국에 의용군을 보냅니다.", "파견할 부대", "없음", armies, List.of("army-0"), "사단 2개", "최대 5개", "세계 긴장도", false, false, "", true, "")));
    }
    private static void targets() {
        var rows = new ArrayList<CountryView.Action>();
        for (int i = 0; i < 12; i++) rows.add(new CountryView.Action("transfer:" + i, "이양 대상 " + (i + 1), "", true));
        show(make(DiplomacyTargets.class, shown(), new CountryView.Action("transfer", "주 통제권 이양", "", true), rows));
    }
    private static void candidates() {
        Consumer<String> sink = candidate -> {};
        show(make(AgencyCandidates.class, shown(), agency("kor-agency-recruit"), sink));
    }
    private static void picker() {
        var screen = (IndustryScreen) shown();
        set(screen, "group", industry("kor-production-mio-offer").equipment().getFirst().group());
        set(screen, "picker", "equipment");
        resize(screen);
    }
    private static void divisionDesigner() {
        var screen = (IndustryScreen) shown();
        set(screen, "designer", true);
        set(screen, "draftName", "시험 사단");
        resize(screen);
    }
    private static void battle() {
        var tokens = new ArrayList<String>();
        CommanderBattleHud.requestObserver = request -> tokens.add(request.token());
        CommanderBattleHud.open(CommanderBattlePayloads.Kind.LAND, "battle_1");
        CommanderBattleHud.accept(new CommanderBattlePayloads.Snapshot(CommanderBattlePayloads.Kind.LAND, token(read("kor-land-battle"), tokens.getLast())));
    }
    private static void log() {
        var tokens = new ArrayList<String>();
        CommanderCombatLogHud.requestObserver = request -> tokens.add(request.token());
        CommanderCombatLogHud.open("theater/1");
        CommanderCombatLogHud.accept(new CommanderRecordPayloads.LogSnapshot(token(read("kor-combat-log"), tokens.getLast())).log());
    }
    private static void ship() {
        var tokens = new ArrayList<String>();
        CommanderShipHud.requestObserver = request -> tokens.add(request.token());
        String ship = JsonParser.parseString(read("kor-ship")).getAsJsonObject().get("ship").getAsString();
        CommanderShipHud.open(ship);
        CommanderShipHud.accept(new CommanderShipPayloads.Snapshot(token(read("kor-ship"), tokens.getLast())).view());
    }
    private static void division() {
        var tokens = new ArrayList<String>();
        CommanderDivisionWindow.requestObserver = request -> tokens.add(request.token());
        String division = JsonParser.parseString(read("kor-division")).getAsJsonObject().get("division").getAsString();
        CommanderDivisionHud.open(division);
        CommanderDivisionHud.accept(new CommanderDivisionPayloads.Snapshot(token(read("kor-division"), tokens.getLast())).view());
    }
    private static String token(String json, String token) {
        var data = JsonParser.parseString(json).getAsJsonObject();
        data.addProperty("token", token);
        return data.toString();
    }
    private static Runnable over(Supplier<Screen> screen) { return () -> show(screen.get()); }
    private static void map() { show(new MapCursor()); }
    private static List<Scene> scenes() {
        Runnable map = HudBehindScreenTest::map, politics = over(HudBehindScreenTest::politics), diplomacy = over(HudBehindScreenTest::diplomacy), agency = over(() -> agencyScreen("kor-agency-operatives"));
        Runnable production = over(() -> industry(MenuTab.PRODUCTION, "kor-production-mio-offer")), officers = over(() -> new ScreenMenu(menu, MenuTab.OFFICER_CORPS, () -> {}));
        Runnable research = over(() -> new ResearchScreen(gson("kor-research-design-team-before", ResearchView.class), request -> {}));
        var result = new ArrayList<Scene>();
        result.add(new Scene("화면 없음", map, () -> show(null), false));
        result.add(new Scene("정치 패널", map, politics, false));
        result.add(new Scene("외교 국가 목록", map, () -> { diplomacy.run(); press("국가 목록 열기"); }, false));
        result.add(new Scene("외교 일본국", map, diplomacy, false));
        result.add(new Scene("결정 패널", map, over(HudBehindScreenTest::decisions), false));
        result.add(new Scene("연구 패널", map, research, false));
        result.add(new Scene("무역 패널", map, over(() -> industry(MenuTab.TRADE, "kor-production-mio-offer")), false));
        result.add(new Scene("건설 패널", map, over(HudBehindScreenTest::construction), false));
        result.add(new Scene("생산 패널", map, production, false));
        result.add(new Scene("모병 패널", map, over(() -> industry(MenuTab.RECRUITMENT, "kor-division-designer")), false));
        result.add(new Scene("군수 패널", map, over(() -> industry(MenuTab.LOGISTICS, "kor-logistics-PRK")), false));
        result.add(new Scene("장교단 패널", map, officers, false));
        result.add(new Scene("정보기관 패널", map, agency, false));
        result.add(new Scene("점령지 패널", map, over(HudBehindScreenTest::occupation), false));
        result.add(new Scene("해역 정보 패널", map, () -> dialog("kor-sea-region"), false));
        result.add(new Scene("공역 정보 패널", map, () -> dialog("kor-air-region"), false));
        result.add(new Scene("육군 개요 패널", map, HudBehindScreenTest::overview, false));
        result.add(new Scene("정치 패널 + 장관 고르기", politics, () -> dialog("../politics-choice-fixtures/kor-minister-ready"), false));
        result.add(new Scene("정치 패널 + 법률 고르기", politics, () -> dialog("../politics-choice-fixtures/law-ready"), false));
        result.add(new Scene("정치 패널 + 사건 창", politics, () -> dialog("../leader-event-fixtures/event-korea-21"), false));
        result.add(new Scene("정치 패널 + 연구 완료 알림", politics, () -> dialog("kor-research-complete-design-team"), false));
        result.add(new Scene("정치 패널 + 무기 대여 요청 알림", politics, () -> dialog("jap-lease-request-dialog"), false));
        result.add(new Scene("정치 패널 + 음악 창", politics, () -> show(new ScreenKoreanMusic(shown())), false));
        result.add(new Scene("정치 패널 + 사단 해산 확인", politics, () -> dialog("kor-disband-confirm"), false));
        result.add(new Scene("외교 패널 + 무기 대여 창", diplomacy, () -> show(new DiplomacyLease(shown(), gson("kor-lease-request-active", DiplomacyView.class), request -> {})), false));
        result.add(new Scene("외교 패널 + 의용군 창", diplomacy, HudBehindScreenTest::volunteers, false));
        result.add(new Scene("외교 패널 + 대상 고르기 창", diplomacy, HudBehindScreenTest::targets, false));
        result.add(new Scene("연구 패널 + 군산복합체 창", research, () -> dialog("kor-mio-detail-lig"), false));
        result.add(new Scene("생산 패널 + 장비 고르기 창", production, HudBehindScreenTest::picker, false));
        result.add(new Scene("생산 패널 + 군산복합체 창", production, () -> dialog("kor-mio-detail-lig"), false));
        result.add(new Scene("모병 패널 + 사단 설계 창", over(() -> industry(MenuTab.RECRUITMENT, "kor-division-designer")), HudBehindScreenTest::divisionDesigner, false));
        result.add(new Scene("장교단 패널 + 지휘관 명단", officers, () -> dialog("kor-army-appointment"), false));
        result.add(new Scene("장교단 패널 + 사령부 편제 창", officers, () -> { var view = industry("../headquarters-source-fixtures/headquarters-list"); show(new ArmyHeadquarters(shown(), view.session(), view, request -> {})); }, false));
        result.add(new Scene("장교단 패널 + 포획된 지휘관 창", officers, () -> { var view = industry("../captivity-source-fixtures/captivity-ours"); show(new CommanderCaptivity(shown(), view.session(), view.captivity().ours(), view, request -> {})); }, false));
        result.add(new Scene("정보기관 패널 + 작전 창", agency, () -> ((AgencyScreen) shown()).showMapItem("operation:operation_infiltrate_armed_forces_airforce:PRK"), false));
        result.add(new Scene("정보기관 패널 + 공작원 모집 창", over(() -> agencyScreen("kor-agency-recruit")), HudBehindScreenTest::candidates, false));
        result.add(new Scene("지도 + 사건 창", map, () -> dialog("../leader-event-fixtures/event-korea-21"), false));
        result.add(new Scene("지도 + 지휘관 명단", map, () -> dialog("kor-army-appointment"), false));
        result.add(new Scene("지도 + 지휘관 특성 창", map, () -> dialog("kor-marshal-trait-tree"), false));
        result.add(new Scene("지도 + 선호 전술 창", map, () -> dialog("kor-leader-tactics-choices"), false));
        result.add(new Scene("지도 + 야전장교 명단", map, () -> dialog("kor-field-officers"), false));
        result.add(new Scene("지도 + 사단 편제 변경 창", map, () -> dialog("kor-template-list"), false));
        result.add(new Scene("지도 + 사단 해산 확인", map, () -> dialog("kor-disband-confirm"), false));
        result.add(new Scene("지도 + 지휘관 진급 확인", map, () -> dialog("kor-promote-confirm"), false));
        result.add(new Scene("지도 + 군함 개장 확인", map, () -> dialog("kor-navy-refit-confirm-dialog"), false));
        result.add(new Scene("지도 + 군산복합체 창", map, () -> dialog("kor-mio-detail-lig"), false));
        result.add(new Scene("지도 + 세계 긴장도 창", map, () -> show(new DiplomacyWorldTension(new DiplomacyWorldTensionPayloads.Response(UUID.randomUUID().toString(), read("kor-world-tension-history")).view())), false));
        result.add(new Scene("지도 + 음악 창", map, () -> show(new ScreenKoreanMusic(null)), false));
        result.add(new Scene("지도 + 전투 창", map, HudBehindScreenTest::battle, false));
        result.add(new Scene("지도 + 전투 기록 창", map, HudBehindScreenTest::log, false));
        result.add(new Scene("지도 + 함선 창", map, HudBehindScreenTest::ship, false));
        result.add(new Scene("지도 + 사단 창", map, HudBehindScreenTest::division, false));
        result.add(new Scene("전투 창 + 정치 패널", () -> { map(); battle(); }, politics, false));
        result.add(new Scene("전투 기록 창 + 정치 패널", () -> { map(); log(); }, politics, false));
        result.add(new Scene("함선 창 + 정치 패널", () -> { map(); ship(); }, politics, false));
        result.add(new Scene("사단 창 + 정치 패널", () -> { map(); division(); }, politics, false));
        return result;
    }
    private static Vec3 at(double x, double y) {
        var camera = client().gameRenderer.mainCamera();
        var window = client().getWindow();
        double side = (x - window.getGuiScaledWidth() / 2.) / 12.857, up = (window.getGuiScaledHeight() / 2. - y) / 12.857;
        return camera.position().add(new Vec3(camera.forwardVector()).scale(30)).add(new Vec3(camera.leftVector()).scale(-side)).add(new Vec3(camera.upVector()).scale(up)).add(0, -3.1, 0);
    }
    private static void feed(boolean army) {
        String dimension = client().level.dimension().identifier().toString();
        if (!army) return;
        var counters = new ArrayList<UnitHud.Counter>();
        for (int[] spot : new int[][]{{380, 120}, {700, 120}, {820, 200}, {300, 420}, {620, 430}, {480, 270}, {100, 300}, {840, 330}}) {
            var point = at(spot[0], spot[1]);
            counters.add(new UnitHud.Counter("stack-" + counters.size(), "KOR", counters.size() % 2 == 0 ? "infantry" : "mechanized_infantry", counters.size() + 1, point.x, point.y, point.z, .77, .94, 0, UnitHud.Status.OPERATING).withAllegiance(UnitHud.Allegiance.OURS));
        }
        CommanderUnitHud.accept(new UnitHud.Snapshot(dimension, counters));
        var markers = new ArrayList<CommanderBattlePayloads.Marker>();
        for (int[] spot : new int[][]{{420, 200}, {760, 260}}) {
            var point = at(spot[0], spot[1]);
            markers.add(new CommanderBattlePayloads.Marker("battle_" + markers.size(), CommanderBattlePayloads.Kind.LAND, point.x, point.y, point.z, 0, 0, "93", CommanderBattlePayloads.Tone.WINNING, false, 0, "전투"));
        }
        CommanderBattleMarkers.accept(new CommanderBattlePayloads.Markers(dimension, markers));
        var rows = new ArrayList<OccupationPayloads.Row>();
        for (int[] spot : new int[][]{{560, 110}, {350, 330}, {880, 420}}) {
            var point = at(spot[0], spot[1]);
            rows.add(new OccupationPayloads.Row("state-" + rows.size(), "점령지 " + rows.size(), "KOR", "대한민국", .2, .4, 0, 0, "", "", "저항도", "순응도", List.of(), List.of(), point.x, point.y, point.z));
        }
        call(MapOccupationHud.class, "accept", new OccupationPayloads.MapView(dimension, false, rows));
    }
    private static void strategic(ClientGameTestContext game, boolean army) {
        var raids = new ArrayList<RaidPayloads.Request>();
        game.runOnClient(client -> {
            String dimension = client.level.dimension().identifier().toString();
            set(AgencyRaidHud.class, "transport", (Consumer<RaidPayloads.Request>) raids::add);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", HudAlertBarTest.with(menu.hud(), 8, 12, 39)));
            MapModeHud.accept(new MapModePayloads.State(true));
            if (!army) {
                var view = agency("kor-agency-operatives");
                AgencyHud.reset();
                set(AgencyHud.class, "session", view.session());
                set(AgencyHud.class, "country", view.country());
                set(AgencyHud.class, "dimension", dimension);
                AgencyHud.accept(view);
                return;
            }
            CommanderOrders.selectionObserver = ignored -> {};
            CommanderOrders.accept(new CommanderOrderPayloads.Context(UUID.randomUUID().toString(), 1, "KOR", dimension, ""));
            var view = new CommanderHudPayloads.Snapshot(read("kor-command-panel-army-two-theaters")).view();
            CommanderHud.accept(new CommanderHudPayloads.View(view.country(), dimension, view.branch(), view.cards(), view.wings(), true, view.theaters()));
            call(CommanderPanels.class, "select", "mil_2", false);
        });
        game.setScreen(MapCursor::new);
        game.waitTicks(4);
        game.runOnClient(client -> {
            feed(army);
            if (raids.isEmpty()) return;
            var data = JsonParser.parseString(read("kor-raids-map")).getAsJsonObject();
            data.addProperty("session", raids.getLast().session());
            AgencyRaidHud.accept(new RaidPayloads.Response(data.toString()).view());
        });
        game.waitTicks(3);
    }
    private static void close(boolean army) {
        DialogCoordinator.reset();
        CommanderBattleHud.reset();
        CommanderCombatLogHud.reset();
        CommanderShipHud.reset();
        CommanderDivisionHud.reset();
        map();
        if (army && !CommanderPanels.commandSelection().contains("mil_2")) call(CommanderPanels.class, "select", "mil_2", false);
        feed(army);
    }
    private static void record(ClientGameTestContext game, List<String> rows, Scene scene, String state, int index, boolean army) {
        String name = state + "\t" + scene.name(), photo = String.format("window-behind-%s-%02d", state, index);
        try {
            game.runOnClient(client -> close(army));
            game.waitTicks(2);
            game.runOnClient(client -> scene.base().run());
            game.getInput().setCursorPos(1912, 500);
            game.waitTicks(3);
            var first = HudPieceChecks.capture(game);
            game.waitTicks(3);
            var before = HudPieceChecks.capture(game);
            boolean listed = game.computeOnClient(client -> HudVisibility.left()) > 0;
            game.takeScreenshot(photo + "-before");
            game.runOnClient(client -> scene.open().run());
            game.getInput().setCursorPos(1912, 500);
            game.waitTicks(5);
            var after = HudPieceChecks.capture(game);
            game.takeScreenshot(photo + "-after");
            var cover = new BitSet();
            boolean panel = !listed && game.computeOnClient(client -> HudVisibility.left()) > 0;
            int width = game.computeOnClient(client -> client.getWindow().getGuiScaledWidth()), height = game.computeOnClient(client -> client.getWindow().getGuiScaledHeight());
            var changes = HudPieceChecks.changes(first, before, after, cover, width, height);
            picture(photo + "-cover", cover, width, height);
            rows.add(name + "\t장면\t" + photo + "\t" + first.size() + "\t" + before.size() + "\t" + after.size());
            for (var change : changes) {
                boolean list = panel && unitList(change.piece()), lit = LIT.contains(change.piece().name());
                rows.add(name + "\t" + change.line() + (list ? "\t부대 목록" : lit ? "\t켜진 단추" : ""));
                if (!scene.whole() && !list && !lit && !Set.of(HudPieceChecks.BURIED, HudPieceChecks.PRESSED).contains(change.type())) problems.add(name.replace('\t', ' ') + ": " + change.line().replace('\t', ' '));
            }
        } catch (AssertionError | RuntimeException failure) {
            var cause = failure.getCause() == null ? failure : failure.getCause().getCause() == null ? failure.getCause() : failure.getCause().getCause();
            broken.add(name.replace('\t', ' ') + ": " + cause + " " + Arrays.stream(cause.getStackTrace()).filter(line -> line.getClassName().startsWith("dev.hoi")).limit(3).toList());
        }
    }
    private static boolean unitList(HudPieceChecks.Piece piece) {
        return piece.x() + piece.w() <= 228 && piece.y() >= 36 && piece.y() + piece.h() <= 202
                && (piece.name().contains("commander/") || !piece.kind().equals(HudPieceChecks.IMAGE));
    }
    private static void picture(String name, BitSet cover, int width, int height) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_BINARY);
        for (int i = cover.nextSetBit(0); i >= 0; i = cover.nextSetBit(i + 1)) image.setRGB(i % width, i / width, 0xFFFFFFFF);
        try { ImageIO.write(image, "png", output.resolve(name + ".png").toFile()); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static void map(ClientGameTestContext game, String state) {
        write("window-behind-" + state + "-map.tsv", HudPieceChecks.capture(game).stream().map(piece -> piece.kind() + "\t" + piece.name() + "\t" + piece.place() + "\t" + Integer.toHexString(piece.color())).toList());
        game.takeScreenshot("window-behind-" + state + "-map");
    }
    private static void write(String name, List<String> lines) {
        try { Files.createDirectories(output); Files.write(output.resolve(name), lines); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static ResourceKey<Level> key(String mode) { return ResourceKey.create(Registries.DIMENSION, Identifier.parse("hoi:atlas_" + mode + "_test")); }
    private static <T> T onServer(ClientGameTestContext game, Supplier<T> action) {
        var server = game.computeOnClient(client -> client.getSingleplayerServer());
        var pending = server.submit(action);
        game.waitFor(client -> pending.isDone());
        return pending.join();
    }
    private static void travel(ClientGameTestContext game, String mode) {
        onServer(game, () -> {
            var server = client().getSingleplayerServer();
            var player = server.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.SPECTATOR);
            return player.teleportTo(server.getLevel(key(mode)), .5, 90, .5, Set.of(), 0, 70, false);
        });
        game.waitFor(client -> mode.equals(MapModeHud.mode()) && !(client.gui.screen() instanceof LevelLoadingScreen));
        game.waitTicks(5);
    }
    public static void run(ClientGameTestContext game, MenuView start) {
        folder = Path.of(java.util.Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"), "HOI_COMMANDER_PREVIEW"));
        output = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        menu = new MenuPayloads.OpenScreen(read("kor-selected-menu")).view();
        problems.clear();
        broken.clear();
        var rows = new ArrayList<String>();
        var home = onServer(game, () -> client().getSingleplayerServer().getPlayerList().getPlayers().getFirst().level().dimension());
        var position = onServer(game, () -> client().getSingleplayerServer().getPlayerList().getPlayers().getFirst().position());
        var gameMode = onServer(game, () -> client().getSingleplayerServer().getPlayerList().getPlayers().getFirst().gameMode.getGameModeForPlayer());
        game.getInput().resizeWindow(WIDTH, HEIGHT);
        game.runOnClient(client -> client.options.guiScale().set(2));
        try {
            travel(game, "army");
            strategic(game, true);
            game.getInput().setCursorPos(1912, 500);
            game.waitTicks(3);
            map(game, "army");
            var scenes = scenes();
            for (int i = 0; i < scenes.size(); i++) record(game, rows, scenes.get(i), "army", i, true);
            game.runOnClient(client -> close(true));
            travel(game, "operatives");
            strategic(game, false);
            game.getInput().setCursorPos(1912, 500);
            game.waitTicks(3);
            map(game, "operatives");
            for (int i = 0; i < scenes.size(); i++) if (Set.of("정치 패널", "정치 패널 + 사건 창", "외교 패널 + 무기 대여 창").contains(scenes.get(i).name())) record(game, rows, scenes.get(i), "operatives", i, false);
        } finally {
            write("window-behind.tsv", rows);
            write("window-behind-problems.txt", java.util.stream.Stream.concat(broken.stream().map(line -> "못 엶 " + line), problems.stream()).toList());
            game.runOnClient(client -> {
                close(false);
                CommanderBattleHud.requestObserver = null;
                CommanderCombatLogHud.requestObserver = null;
                CommanderShipHud.requestObserver = null;
                CommanderDivisionWindow.requestObserver = null;
                CommanderOverview.requestObserver = null;
                CommanderOrders.selectionObserver = null;
                MapModeHud.reset();
                AgencyHud.reset();
                AgencyRaidHud.reset();
                CommanderHud.reset();
                CommanderUnitHud.reset();
                CommanderBattleMarkers.accept((CommanderBattlePayloads.Markers) null);
                MapOccupationHud.reset();
                ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
            });
            game.setScreen(() -> null);
            onServer(game, () -> {
                var server = client().getSingleplayerServer();
                var player = server.getPlayerList().getPlayers().getFirst();
                player.setGameMode(gameMode);
                return player.teleportTo(server.getLevel(home), position.x, position.y, position.z, Set.of(), 0, 0, false);
            });
            game.waitFor(client -> client.level.dimension().equals(home) && !(client.gui.screen() instanceof LevelLoadingScreen));
        }
        if (!broken.isEmpty()) throw new AssertionError("These windows did not open:\n" + String.join("\n", broken));
        if (!problems.isEmpty()) throw new AssertionError(problems.size() + " texts or pictures outside the opened window change:\n" + String.join("\n", problems.subList(0, Math.min(60, problems.size()))));
    }
}
