package dev.hoi.client.ui.hud;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapOccupationHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.map.commander.CommanderAirWingHud;
import dev.hoi.client.map.commander.CommanderAirWingWindowTest;
import dev.hoi.client.map.commander.CommanderBattleHud;
import dev.hoi.client.map.commander.CommanderBattleMarkers;
import dev.hoi.client.map.commander.CommanderCombatLogHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderInsigniaWindow;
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
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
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
    private record Size(int width, int height, int scale) {
        String name() { return "army-" + width + "x" + height + "-gui" + scale; }
    }
    private static final Size BASE = new Size(1920, 1080, 2);
    private static final Size LARGE = new Size(2560, 1440, 2);
    private static final Set<String> SIZED = Set.of("정치 패널 + 장관 고르기", "정치 패널 + 사건 창", "생산 패널 + 장비 고르기 창", "외교 패널 + 무기 대여 창", "장교단 패널 + 선호 전술 확인창", "지도 + 선호 전술 창", "지도 + 습격 창", "정치 패널과 사건 창 + 음악 창");
    private static final Gson GSON = new Gson();
    private static final Set<String> LIT = Set.of("commander/commands/theatre_combat_log_icon/frame_0");
    private static final List<String> problems = new ArrayList<>(), broken = new ArrayList<>();
    private static MenuView menu;
    private static Path folder;
    private static Path output;
    private static String raidSession = "";
    private static int raidRevision = 1000;
    private static boolean raidWindow;
    private HudBehindScreenTest() {}
    private record Scene(String name, Runnable base, Runnable open, boolean whole) {}
    private record Spot(String name, int x, int y, String text, String piece) {}
    private static final List<Spot> SPOTS = List.of(new Spot("안정도", 127, 8, "안정도", ""), new Spot("연구 단추", 123, 27, "연구", ""), new Spot("알림", 369, 25, "", ""), new Spot("빠르게 단추", 912, 10, "속도 빠르게", ""), new Spot("전투 표시", 726, 262, "전투", "commander/battle/map/land"), new Spot("지도 모드 목록 단추", 931, 430, "", ""));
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
    private static void dialog(String name) { dialog(new DialogPayloads.Show(read(name), true).view()); }
    private static void dialog(DialogView view) { DialogCoordinator.receive(DialogPayloads.Show.of(view.issued(UUID.randomUUID().toString(), 7), true)); }
    private static void state() {
        var tiles = new ArrayList<>(List.of(new DialogView.Tile("owner", "주 소유국", "대한민국", "country/kor/flag", ""),
                new DialogView.Tile("population", "인구", "3.41M", "hud/manpower", ""), new DialogView.Tile("terrain", "지역", "도시", "", "")));
        for (int i = 0; i < 25; i++) tiles.add(new DialogView.Tile("shared", i < 6 ? "민간공장" : "", "", i < 6 ? "construction/civilian_factory" : "construction/empty_slot", ""));
        dialog(new DialogView("", 0, DialogView.Kind.STATE, "부산", "", "", "", "map_detail/terrain/urban", "", tiles, List.of()));
    }
    private static void proposal() {
        dialog(new DialogView("", 0, DialogView.Kind.DIPLOMACY, "군사 통행권 요청", "조선민주주의인민공화국", "조선민주주의인민공화국 측은 우리 영토 내에서 그들의 군대를 이동하기를 원합니다.", "country/prk/flag", "", "",
                List.of(new DialogView.Tile("sender", "PRK", "조선민주주의인민공화국", "politics/leaders/prk_kim_jongun", ""), new DialogView.Tile("receiver", "KOR", "대한민국", "politics/leaders/kor_moon_jae_in_char", "")),
                List.of(new DialogView.Choice("reject", "거부"), new DialogView.Choice("accept", "승인"))));
    }
    private static void peace() {
        dialog(new DialogView("", 0, DialogView.Kind.GLOBAL_EVENT, "외교 알림", "전리품은 승자의 몫입니다.", "대한민국 측이 전쟁에서 조선민주주의인민공화국 측을 패배시켰습니다.", "", "", "",
                List.of(new DialogView.Tile("flag_1", "대한민국", "KOR", "country/kor/flag", ""), new DialogView.Tile("flag_2", "조선민주주의인민공화국", "PRK", "country/prk/flag", "")),
                List.of(new DialogView.Choice("ack", "닫기")), "peace_popup"));
    }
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
        var buildings = List.of("infrastructure", "air_base", "anti_air", "radar", "military_factory", "civilian_factory", "dockyard", "office_park", "fuel_silo", "nuclear_reactor", "fort", "coastal_fort", "port", "hub", "railway").stream().map(id -> new IndustryConstructionView.Building(id, dev.hoi.client.screen.industry.IndustryConstructionTest.buildingName(id), "construction/" + id, true, "")).toList();
        var projects = new ArrayList<IndustryConstructionView.Project>();
        for (int i = 0; i < 8; i++) projects.add(new IndustryConstructionView.Project("p" + i, "state" + i, i % 2 == 0 ? "civilian_factory" : "military_factory", i % 2 == 0 ? "경상북도" : "경기도", 1, i < 2 ? 15 : 0, 2500, 90, 10800, "§e민간공장§r"));
        var summary = new IndustryConstructionView.Summary(43, 7, 7, 25, 4, 0, 4, 1.31, 10, 21.86, 2, "건설 속도", "에너지", "소비재", "사용 중인 공장", 5, "국가 계획", "무역 상품", 43, 0);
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
    private static void overview() { overview(CommanderOverviewPayloads.Tab.ARMY); }
    private static void overview(CommanderOverviewPayloads.Tab tab) {
        var tokens = new ArrayList<String>();
        CommanderOverview.requestObserver = request -> tokens.add(request.token());
        var screen = new CommanderOverview(tab);
        show(screen);
        screen.open();
        var view = gson("kor-overview-" + tab.name().toLowerCase(java.util.Locale.ROOT), CommanderOverviewPayloads.View.class);
        call(screen, "accept", new CommanderOverviewPayloads.View(tokens.getLast(), view.tab(), view.country(), view.total(), view.secondary(), view.special(), view.specialTooltip(), view.modifiers(), view.types(), view.rows(), view.footer(), view.labels(), view.error()));
    }
    private static void volunteers() {
        var armies = new ArrayList<DiplomacyVolunteerView.ArmyRow>();
        for (int i = 0; i < 6; i++) armies.add(new DiplomacyVolunteerView.ArmyRow("army-" + i, (i + 1) + " 군", "", Integer.toString(i + 2), "남영신", "politics/empty/leader", "4", "", List.of(new DiplomacyVolunteerView.UnitCount("unit_hud/infantry", Integer.toString(i + 2))), true, "", null, 0xDB0B0B));
        show(new DiplomacyVolunteers(shown(), new DiplomacyVolunteerView(UUID.randomUUID().toString(), 1, "KOR", "JAP", "의용군 파견", "일본국에 의용군을 보냅니다.", "파견할 부대", armies, List.of("army-0"), "사단 2개", "최대 5개", "세계 긴장도", false, false, "", true, "")));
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
        set(screen, "draftName", "수도기계화보병사단");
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
    private static CommanderHudPayloads.View command(String name) {
        var view = new CommanderHudPayloads.Snapshot(read(name).replace("NAVAL_TASK_FORCES", "NAVAL_ORGANIZE").replace("NAVAL_SETTINGS", "NAVAL_TOOLBAR").replace("NAVAL_INVASION_PLANS", "ARMY_TOOLBAR")).view();
        return new CommanderHudPayloads.View(view.country(), client().level.dimension().identifier().toString(), view.branch(), view.cards(), view.wings(), true, view.theaters());
    }
    private static void insignia() {
        call(CommanderInsigniaWindow.class, "open", command("kor-command-panel-army-two-theaters").cards().stream().filter(card -> card.id().equals("mil_2")).findFirst().orElseThrow());
    }
    private static void wings() {
        map();
        var view = command("kor-command-panel-air");
        CommanderHud.accept(view);
        CommanderPanels.showWings(view.wings().stream().map(CommanderHudPayloads.Member::id).toList());
    }
    private static void wing() {
        var tokens = new ArrayList<String>();
        CommanderAirWingHud.requestObserver = request -> tokens.add(request.token());
        var wing = command("kor-command-panel-air").wings().stream().filter(row -> row.name().equals("제3전투비행단")).findFirst().orElseThrow();
        CommanderAirWingHud.open(wing.id());
        CommanderAirWingHud.accept(CommanderAirWingWindowTest.view(tokens.getLast(), wing));
    }
    private static IndustryView undesigned(int later) {
        var data = JsonParser.parseString(read("kor-variant-mechanized")).getAsJsonObject();
        data.remove("tankDesigner");
        data.addProperty("revision", data.get("revision").getAsLong() + later);
        return new IndustryPayloads.Response(data.toString()).view();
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
        result.add(new Scene("군수 패널", map, over(() -> industry(MenuTab.LOGISTICS, "kor-production-mio-offer")), false));
        result.add(new Scene("다른 나라의 군수 패널", map, over(() -> industry(MenuTab.LOGISTICS, "kor-logistics-PRK")), false));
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
        result.add(new Scene("장교단 패널 + 선호 전술 확인창", () -> { officers.run(); dialog("kor-leader-tactics-choices"); }, () -> dialog(Path.of(java.util.Objects.requireNonNull(System.getenv("HOI_TACTIC_PREVIEW"), "HOI_TACTIC_PREVIEW"), "leader-tactic-confirm").toString()), false));
        result.add(new Scene("생산 패널 + 장비 설계 창", over(() -> new IndustryScreen(MenuTab.PRODUCTION, undesigned(-1).session(), undesigned(-1), request -> {})), () -> ((IndustryScreen) shown()).update(industry("kor-variant-mechanized")), false));
        result.add(new Scene("화면 없음 + 사건 창", () -> show(null), () -> dialog("../leader-event-fixtures/event-korea-21"), false));
        result.add(new Scene("화면 없음 + 지휘관 특성 창", () -> show(null), () -> dialog("kor-marshal-trait-tree"), false));
        result.add(new Scene("지도 + 계급장 창", map, HudBehindScreenTest::insignia, false));
        result.add(new Scene("계급장 창 + 정치 패널", () -> { map(); insignia(); }, politics, false));
        result.add(new Scene("지도 + 습격 창", map, () -> raids(true), false));
        result.add(new Scene("습격 창 + 정치 패널", () -> { map(); raids(true); }, politics, false));
        result.add(new Scene("지도 + 비행단 창", HudBehindScreenTest::wings, HudBehindScreenTest::wing, false));
        result.add(new Scene("비행단 창 + 정치 패널", () -> { wings(); wing(); }, politics, false));
        result.add(new Scene("정치 패널과 사건 창 + 음악 창", () -> { politics.run(); dialog("../leader-event-fixtures/event-korea-21"); }, () -> show(new ScreenKoreanMusic(shown())), false));
        result.add(new Scene("주 정보 패널", map, HudBehindScreenTest::state, false));
        result.add(new Scene("정치 패널 + 외교 제안", politics, HudBehindScreenTest::proposal, false));
        result.add(new Scene("정치 패널 + 평화 회담 알림", politics, HudBehindScreenTest::peace, false));
        result.add(new Scene("정치 패널 + 교리 알림", politics, () -> dialog("kor-doctrine-reward-notification"), false));
        return result;
    }
    public static java.util.LinkedHashMap<String, Runnable> panels() {
        folder = Path.of(java.util.Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"), "HOI_COMMANDER_PREVIEW"));
        menu = new MenuPayloads.OpenScreen(read("kor-selected-menu")).view();
        var result = new java.util.LinkedHashMap<String, Runnable>();
        var names = new java.util.LinkedHashMap<String, String>();
        names.put("정치 패널", "politics"); names.put("외교 일본국", "diplomacy"); names.put("결정 패널", "decisions"); names.put("연구 패널", "research"); names.put("무역 패널", "trade"); names.put("건설 패널", "construction"); names.put("생산 패널", "production");
        names.put("모병 패널", "recruitment"); names.put("군수 패널", "logistics"); names.put("장교단 패널", "officers"); names.put("정보기관 패널", "agency"); names.put("점령지 패널", "occupation");
        for (var scene : scenes()) if (names.containsKey(scene.name())) result.put(names.get(scene.name()), scene.open());
        for (var tab : CommanderOverviewPayloads.Tab.values()) result.put("overview-" + tab.name().toLowerCase(java.util.Locale.ROOT), () -> overview(tab));
        return result;
    }
    public static java.util.LinkedHashMap<String, List<Runnable>> windows() {
        panels();
        var result = new java.util.LinkedHashMap<String, List<Runnable>>();
        for (var scene : scenes()) result.put(scene.name(), List.of(scene.base(), scene.open()));
        result.compute("모병 패널 + 사단 설계 창", (name, scene) -> List.of(scene.getFirst(), scene.getLast(), () -> press("편제 창 닫기")));
        result.compute("생산 패널 + 장비 설계 창", (name, scene) -> List.of(scene.getFirst(), scene.getLast(), () -> ((IndustryScreen) shown()).update(undesigned(1))));
        return result;
    }
    public static void closeWindows() { close(false); }
    public static java.util.LinkedHashMap<String, List<Runnable>> parts() {
        panels();
        var result = new java.util.LinkedHashMap<String, List<Runnable>>();
        Runnable cards = () -> { call(CommanderPanels.class, "closeSelection"); map(); };
        for (var bar : java.util.Map.of("command/army", "kor-command-panel-army-two-theaters", "command/navy", "kor-command-panel-navy", "command/forces", "kor-command-panel-navy").entrySet())
            result.put(bar.getKey(), List.of(() -> {
                map();
                CommanderOrders.selectionObserver = ignored -> {};
                CommanderOrders.accept(new CommanderOrderPayloads.Context(UUID.randomUUID().toString(), 1, "KOR", client().level.dimension().identifier().toString(), ""));
                CommanderHud.accept(command(bar.getValue()));
                call(CommanderPanels.class, "closeSelection");
            }, () -> call(CommanderPanels.class, "select", bar.getKey().equals("command/army") ? "mil_2" : command(bar.getValue()).cards().stream().filter(card -> card.panel() != null && !card.panel().members().isEmpty()).findFirst().orElseThrow().id(), false), cards));
        Runnable raid = () -> show(raidScreen("kor-raids-map"));
        result.put("raid/setup", List.of(raid, () -> ((dev.hoi.client.screen.raid.RaidScreen)shown()).update(raidView("kor-raids-setup")), () -> ((dev.hoi.client.screen.raid.RaidScreen)shown()).update(raidView("kor-raids-map"))));
        for (String side : List.of("peace/left", "peace/right")) result.put(side, List.of(HudBehindScreenTest::map, () -> {
            show(dev.hoi.client.screen.peace.PeaceScreenTest.screen(read("../peace-fixtures/peace-take")));
        }));
        return result;
    }
    private static dev.hoi.protocol.raid.RaidView raidView(String name) {
        var data = JsonParser.parseString(read(name)).getAsJsonObject();
        data.addProperty("session", "raid"); data.addProperty("revision", ++raidRevision);
        return new RaidPayloads.Response(data.toString()).view();
    }
    private static Screen raidScreen(String name) { var view = raidView(name); return new dev.hoi.client.screen.raid.RaidScreen(view.session(), view, request -> {}); }
    public static CountryHud hud() { return menu.hud(); }
    public static void equipmentList() { over(() -> industry(MenuTab.PRODUCTION, "kor-production-mio-offer")).run(); picker(); }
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
            rows.add(new OccupationPayloads.Row("state-" + rows.size(), List.of("평양", "평안남도", "함경남도").get(rows.size()), "KOR", "대한민국", .2, .4, 0, 0, "", "", "저항도", "순응도", List.of(), List.of(), point.x, point.y, point.z));
        }
        call(MapOccupationHud.class, "accept", new OccupationPayloads.MapView(dimension, false, rows));
    }
    private static void strategic(ClientGameTestContext game, boolean army) {
        var raids = new ArrayList<RaidPayloads.Request>();
        game.runOnClient(client -> {
            String dimension = client.level.dimension().identifier().toString();
            set(AgencyRaidHud.class, "transport", (Consumer<RaidPayloads.Request>) request -> {
                raids.add(request);
                if (request.kind() == RaidPayloads.Kind.REFRESH) raids(raidWindow);
            });
            AgencyRaidHud.reset();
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
            CommanderHud.accept(command("kor-command-panel-army-two-theaters"));
            call(CommanderPanels.class, "select", "mil_2", false);
        });
        game.setScreen(MapCursor::new);
        game.waitTicks(4);
        game.runOnClient(client -> {
            if (raids.isEmpty()) throw new AssertionError("습격 지도 화면이 자료를 요청하지 않음");
            raidSession = raids.getLast().session();
            feed(army);
            raids(false);
        });
        game.waitTicks(3);
    }
    private static void raids(boolean window) {
        raidWindow = window;
        if (raidSession.isEmpty()) return;
        var data = JsonParser.parseString(read("kor-raids-organizing")).getAsJsonObject();
        data.addProperty("session", raidSession);
        data.addProperty("revision", ++raidRevision);
        if (!window) data.remove("window");
        AgencyRaidHud.accept(new RaidPayloads.Response(data.toString()).view());
    }
    private static void close(boolean army) {
        DialogCoordinator.reset();
        CommanderBattleHud.reset();
        CommanderCombatLogHud.reset();
        CommanderShipHud.reset();
        CommanderDivisionHud.reset();
        call(CommanderInsigniaWindow.class, "close");
        CommanderAirWingHud.reset();
        raids(false);
        map();
        if (army) CommanderHud.accept(command("kor-command-panel-army-two-theaters"));
        if (army && !CommanderPanels.commandSelection().contains("mil_2")) call(CommanderPanels.class, "select", "mil_2", false);
        feed(army);
    }
    private static void size(ClientGameTestContext game, Size size) {
        game.getInput().resizeWindow(size.width(), size.height());
        game.runOnClient(client -> client.options.guiScale().set(size.scale()));
        game.waitTicks(3);
    }
    private static void rest(ClientGameTestContext game) { game.getInput().setCursorPos(game.computeOnClient(client -> client.getWindow().getScreenWidth()) - 8, 500); }
    private static void stage(ClientGameTestContext game, Scene scene) {
        game.runOnClient(client -> close(true));
        game.waitTicks(2);
        game.runOnClient(client -> scene.base().run());
        rest(game);
        game.waitTicks(3);
        game.runOnClient(client -> scene.open().run());
        rest(game);
        game.waitTicks(5);
    }
    private static void resized(ClientGameTestContext game, List<String> rows, Scene scene, int index) {
        String name = "resize\t" + scene.name();
        try {
            size(game, LARGE);
            stage(game, scene);
            var first = HudPieceChecks.capture(game);
            game.waitTicks(3);
            var fresh = HudPieceChecks.capture(game);
            size(game, BASE);
            stage(game, scene);
            size(game, LARGE);
            game.runOnClient(client -> feed(true));
            rest(game);
            game.waitTicks(5);
            var early = HudPieceChecks.capture(game);
            game.waitTicks(3);
            var after = HudPieceChecks.capture(game);
            game.takeScreenshot(String.format("window-behind-resize-%02d", index));
            rows.add(name + "\t장면\t" + fresh.size() + "\t" + after.size());
            for (var piece : HudPieceChecks.absent(first, fresh, after)) moved(rows, name, "크기를 바꾸면 없어짐", piece);
            for (var piece : HudPieceChecks.absent(early, after, fresh)) moved(rows, name, "크기를 바꾸면 더 그려짐", piece);
        } catch (AssertionError | RuntimeException failure) { fail(name, failure); }
    }
    private static void moved(List<String> rows, String name, String type, HudPieceChecks.Piece piece) {
        String line = type + "\t" + piece.kind() + "\t" + piece.name() + "\t" + piece.place();
        rows.add(name + "\t" + line);
        problems.add((name + ": " + line).replace('\t', ' '));
    }
    private static void fail(String name, Throwable failure) {
        var cause = failure.getCause() == null ? failure : failure.getCause().getCause() == null ? failure.getCause() : failure.getCause().getCause();
        broken.add(name.replace('\t', ' ') + ": " + cause + " " + Arrays.stream(cause.getStackTrace()).filter(line -> line.getClassName().startsWith("dev.hoi")).limit(3).toList());
    }
    private static void record(ClientGameTestContext game, List<String> rows, Scene scene, String state, int index, boolean army) {
        String name = state + "\t" + scene.name(), photo = String.format("window-behind-%s-%02d", state, index);
        try {
            game.runOnClient(client -> close(army));
            game.waitTicks(2);
            game.runOnClient(client -> scene.base().run());
            rest(game);
            game.waitTicks(3);
            var first = HudPieceChecks.capture(game);
            game.waitTicks(3);
            var before = HudPieceChecks.capture(game);
            boolean listed = game.computeOnClient(client -> HudVisibility.left()) > 0;
            game.takeScreenshot(photo + "-before");
            game.runOnClient(client -> scene.open().run());
            rest(game);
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
                boolean list = panel && unitList(change.piece(), scene.name().startsWith("비행단 창")), lit = LIT.contains(change.piece().name());
                rows.add(name + "\t" + change.line() + (list ? "\t부대 목록" : lit ? "\t켜진 단추" : ""));
                if (!scene.whole() && !list && !lit && !Set.of(HudPieceChecks.BURIED, HudPieceChecks.PRESSED).contains(change.type())) problems.add(name.replace('\t', ' ') + ": " + change.line().replace('\t', ' '));
            }
            if (!scene.whole() && width == BASE.width() / 2 && game.computeOnClient(client -> client.gui.screen() != null)) for (var spot : SPOTS) if (!cover.get(spot.y() * width + spot.x()) && !game.computeOnClient(client -> windowed(spot.x(), spot.y())) && (spot.piece().isEmpty() || HudPieceChecks.shown(after, spot.piece(), spot.x(), spot.y(), width))) {
                var shown = written(game, after, spot.x(), spot.y());
                rows.add(name + "\t마우스\t" + spot.name() + "\t" + shown);
                if (shown.isEmpty() || !String.join(" ", shown).contains(spot.text())) problems.add(name.replace('\t', ' ') + ": " + spot.name() + " 툴팁이 나오지 않음 " + shown);
            }
        } catch (AssertionError | RuntimeException failure) { fail(name, failure); }
    }
    private static boolean unitList(HudPieceChecks.Piece piece, boolean air) {
        int right = !air ? 228 : piece.y() < 94 ? 356 : 292, bottom = air ? 370 : 202;
        return piece.x() + piece.w() <= right && piece.y() >= 36 && piece.y() + piece.h() <= bottom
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
    private static boolean windowed(int x, int y) { return HudVisibility.windowed(x, y); }
    private static List<String> texts(ClientGameTestContext game) { return texts(HudPieceChecks.capture(game)); }
    private static List<String> texts(List<HudPieceChecks.Piece> pieces) { return pieces.stream().filter(piece -> piece.kind().equals(HudPieceChecks.TEXT)).map(HudPieceChecks.Piece::name).toList(); }
    private static List<String> written(ClientGameTestContext game, double x, double y) {
        game.getInput().setCursorPos(1912, 500);
        game.waitTicks(2);
        return written(game, HudPieceChecks.capture(game), x, y);
    }
    private static List<String> written(ClientGameTestContext game, List<HudPieceChecks.Piece> still, double x, double y) {
        game.getInput().setCursorPos(x * 2, y * 2);
        game.waitTicks(2);
        var shown = new ArrayList<>(texts(game));
        texts(still).forEach(shown::remove);
        return shown;
    }
    private static void press(ClientGameTestContext game, double x, double y) {
        game.getInput().setCursorPos(x * 2, y * 2);
        game.waitTicks(1);
        game.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTicks(3);
    }
    private static void expect(boolean held, String message) { if (!held) problems.add("마우스: " + message); }
    private static void pointer(ClientGameTestContext game) {
        var commands = new ArrayList<String>();
        game.runOnClient(client -> close(true));
        game.runOnClient(client -> map());
        game.waitTicks(3);
        var marker = written(game, 427, 208);
        expect(marker.contains("전투"), "창이 없을 때 전투 표시의 툴팁이 나옴 " + marker);
        game.runOnClient(client -> {
            show(politics());
            dialog("../leader-event-fixtures/event-korea-21");
            HudTimeControls.commandObserver = commands::add;
            ClientCampaignHud.accept(new HudPayloads.Clock("17:00, 26 12월, 2022", "X3", true));
        });
        game.waitTicks(3);
        var window = game.computeOnClient(client -> client.gui.screen());
        var covered = written(game, 427, 208);
        var open = written(game, 726, 262);
        game.takeScreenshot("window-behind-pointer");
        expect(!covered.contains("전투"), "사건 창이 덮은 전투 표시는 툴팁을 내지 않음 " + covered);
        expect(open.contains("전투"), "덮이지 않은 전투 표시의 툴팁이 나옴 " + open);
        press(game, HudTimeControls.x(BASE.width() / 2, 267.5), HudTimeControls.y(BASE.width() / 2, 23.5));
        expect(commands.equals(List.of("속도 4")), "시간 단추가 한 번 눌림 " + commands);
        int closed = texts(game).size();
        press(game, 931, 430);
        int listed = texts(game).size();
        press(game, 931, 430);
        expect(listed > closed + 5 && texts(game).size() == closed, "지도 모드 목록이 열리고 닫힘 " + closed + " " + listed + " " + texts(game).size());
        expect(game.computeOnClient(client -> client.gui.screen() == window), "누른 뒤에도 사건 창이 그대로 있음");
        game.runOnClient(client -> { HudTimeControls.commandObserver = null; close(true); });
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
        size(game, BASE);
        try {
            travel(game, "army");
            strategic(game, true);
            game.getInput().setCursorPos(1912, 500);
            game.waitTicks(3);
            map(game, "army");
            var scenes = scenes();
            for (int i = 0; i < scenes.size(); i++) record(game, rows, scenes.get(i), "army", i, true);
            for (var spot : SPOTS) {
                long seen = rows.stream().filter(row -> row.contains("\t마우스\t" + spot.name() + "\t")).count();
                if (seen * 2 < scenes.size()) problems.add(spot.name() + ": 툴팁을 본 장면이 " + scenes.size() + "개 가운데 " + seen + "개뿐임");
            }
            pointer(game);
            size(game, LARGE);
            for (int i = 0; i < scenes.size(); i++) if (SIZED.contains(scenes.get(i).name())) record(game, rows, scenes.get(i), LARGE.name(), i, true);
            for (int i = 0; i < scenes.size(); i++) if (SIZED.contains(scenes.get(i).name()) && !scenes.get(i).name().equals("지도 + 습격 창")) resized(game, rows, scenes.get(i), i);
            size(game, BASE);
            game.runOnClient(client -> close(true));
            travel(game, "operatives");
            strategic(game, false);
            game.getInput().setCursorPos(1912, 500);
            game.waitTicks(3);
            map(game, "operatives");
            for (int i = 0; i < scenes.size(); i++) if (Set.of("정치 패널", "정보기관 패널", "정치 패널 + 사건 창", "외교 패널 + 무기 대여 창").contains(scenes.get(i).name())) record(game, rows, scenes.get(i), "operatives", i, false);
        } finally {
            write("window-behind.tsv", rows);
            write("window-behind-problems.txt", java.util.stream.Stream.concat(broken.stream().map(line -> "못 엶 " + line), problems.stream()).toList());
            game.runOnClient(client -> {
                close(false);
                CommanderBattleHud.requestObserver = null;
                CommanderCombatLogHud.requestObserver = null;
                CommanderShipHud.requestObserver = null;
                CommanderAirWingHud.requestObserver = null;
                CommanderDivisionWindow.requestObserver = null;
                CommanderOverview.requestObserver = null;
                CommanderOrders.selectionObserver = null;
                HudTimeControls.commandObserver = null;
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
