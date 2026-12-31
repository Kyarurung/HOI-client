package dev.hoi.client.screen;

import com.google.gson.Gson;
import dev.hoi.client.screen.agency.AgencyScreen;
import dev.hoi.client.screen.commander.*;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreen;
import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.politics.PoliticsChoice;
import dev.hoi.client.screen.research.ResearchScreen;
import dev.hoi.client.screen.research.ResearchTextChecks;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.tooltip.TooltipProbe;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.agency.*;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.industry.*;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.research.ResearchView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;

public final class ScreenOriginalTextsTest {
    private static final List<String> FAILURES = new ArrayList<>();
    private ScreenOriginalTextsTest() {}
    public static void run(ClientGameTestContext context) {
        int scale = context.computeOnClient(client -> client.options.guiScale().get());
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        try {
            recruitment(context);
            diplomacy(context);
            agency(context);
            research(context);
            politics(context);
            periods(context);
            if (!FAILURES.isEmpty()) throw new AssertionError("Original texts expected: " + FAILURES);
        } catch (IOException error) { throw new java.io.UncheckedIOException(error); }
        finally { context.setScreen(() -> null); context.runOnClient(client -> client.options.guiScale().set(scale)); }
    }
    private static void recruitment(ClientGameTestContext context) throws IOException {
        IndustryView source;
        try (var in = ScreenOriginalTextsTest.class.getResourceAsStream("/industry-fixture.json")) {
            source = new IndustryPayloads.Response(new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8)).view();
        }
        var template = source.templates().getFirst(); var half = new TreeMap<String, Long>(); template.equipment().forEach((id, count) -> half.put(id, half.isEmpty() ? count : count / 2));
        var recruits = List.of(new IndustryView.Recruit("text-0", template.id(), "", 1, .25, template.manpower(), half, 0, 1),
                new IndustryView.Recruit("text-1", template.id(), "", 1, 1, template.manpower(), template.equipment(), 0, 1));
        var view = new IndustryView(source.session(), source.revision(), source.country(), DiplomacySourceViews.hud(), source.economy(), source.resources(), source.modifiers(), source.equipment(), source.lines(), source.partners(), source.trades(), source.templates(), source.battalions(), source.companies(), source.locations(),
                recruits, List.of(), null, "", source.navalRepairs(), source.specialForces(), source.recruitmentPolicy());
        context.setScreen(() -> new IndustryScreen(MenuTab.RECRUITMENT, view.session(), view, request -> {})); context.waitTicks(3);
        var lines = context.computeOnClient(client -> widgets(client.gui.screen(), "훈련 취소").stream().map(w -> new int[]{w.getX(), w.getY() + w.getHeight() / 2}).toList());
        for (int row = 0; row < 2; row++) {
            int[] line = lines.get(row); String state = row == 0 ? "short" : "ready";
            int left = 9, width = line[0] - left;
            String equipment = shot(context, left + width * 258 / 484, line[1], "recruitment-equipment-" + state);
            require(equipment.matches("장비: \\d+%\\n[^\\n]*인력: [\\d,.K]+/[\\d,.K]+(?:\\n[^\\n·]+: [\\d,.K]+/[\\d,.K]+)+"), equipment);
            require(context.computeOnClient(client -> TooltipProbe.shows(Tooltips.GOLD) && TooltipProbe.shows(Tooltips.GOOD)), "색: " + equipment);
            String training = shot(context, left + width * 351 / 484, line[1], "recruitment-training-" + state);
            require(training.startsWith(row == 0 ? "훈련: 25% / " : "훈련: 100%\n현재 병력 배치의 수준은 2입니다(훈련병)\n인력: ") && training.replace("\n", " ").contains("훈련이 완료되면 이 부대는 2단계로 배치될 수 있는 경험치를 획득하며(훈련병), 전투 변동치 0%를 얻습니다."), training);
        }
        String reinforcement = shot(context, 160, lines.getFirst()[1] - 228, "recruitment-reinforcement");
        require(reinforcement.startsWith("증원\n") && context.computeOnClient(client -> TooltipProbe.shows(Tooltips.GOLD)), reinforcement);
        hoverText(context, template.name() + " 모든 라인 즉시 배치", "recruitment-deploy-disabled", "배치할 준비가 된 병력이 없습니다.");
        hoverText(context, template.name() + " 모든 라인 생산 취소", "recruitment-cancel-all", "모든 배치 라인의 생산을 취소합니다.");
        hoverText(context, template.name() + " 높음 우선순위", "recruitment-reinforcement-priority", "높은 증원 우선순위");
        hoverText(context, "클릭하여 접기", "recruitment-collapse", "클릭하여 접기");
        var edit = context.computeOnClient(client -> { var w = widgets(client.gui.screen(), template.name() + " 편집").getFirst(); return new int[]{w.getX() + w.getWidth() / 2, w.getY() - 6}; });
        String needs = shot(context, edit[0], edit[1], "recruitment-template");
        require(needs.matches("[^\\n·]+: \\d+(?:\\n[^\\n·]+: \\d+)*"), needs);
    }
    private static void diplomacy(ClientGameTestContext context) {
        var view = DiplomacySourceViews.load("kor-diplomacy-PRK");
        context.setScreen(() -> new DiplomacyCountryScreen(view)); context.waitTicks(3);
        for (int index = 0; index < 2; index++) {
            int stat = index;
            var at = context.computeOnClient(client -> {
                int width = DiplomacySourceViews.width(client.gui.screen()), cell = Math.min(58, (width - 76) / 2);
                return new int[]{width - 30 - cell * 2 + stat * cell + cell / 2, HudMenuBar.height(client.gui.screen().width) + 12};
            });
            String text = shot(context, at[0], at[1], index == 0 ? "diplomacy-stability" : "diplomacy-war-support");
            require(text.startsWith((index == 0 ? "안정도" : "전쟁 지지도") + "\n현재 영향을 주는 요소:") && text.contains("\n기본값: "), text);
        }
    }
    private static void agency(ClientGameTestContext context) throws IOException {
        var view = new AgencyPayloads.Response(fixture("prc-agency-upgrade-running")).view();
        context.setScreen(() -> new AgencyScreen(null, view.session(), view, request -> {})); park(context);
        context.takeScreenshot("hoi-original-texts-agency-project-gui2");
        String value = view.items().stream().filter(i -> i.id().equals("cancel_project")).findFirst().orElseThrow().value();
        require(value.matches("\\d+일"), value);
    }
    private static void research(ClientGameTestContext context) throws IOException {
        var source = new Gson().fromJson(fixture("pak-research-cards"), ResearchView.class);
        var tech = source.technologies().stream().filter(t -> t.unlocks().stream().anyMatch(name -> name.contains("§"))).findFirst().orElseThrow();
        context.setScreen(() -> new ResearchScreen(source, request -> {})); context.waitTicks(2);
        context.runOnClient(client -> ((ResearchScreen)client.gui.screen()).showDetail(tech.id())); park(context);
        context.takeScreenshot("hoi-original-texts-research-building-gui2");
        String tooltip = context.computeOnClient(client -> ResearchTextChecks.tooltip((ResearchScreen)client.gui.screen(), tech));
        require(tooltip.matches("(?s).*건물 사용 가능: [^\\n·§]+ \\(주 등급: \\d+\\).*"), tooltip);
    }
    private static void politics(ClientGameTestContext context) {
        var choice = DiplomacySourceViews.window("politics-conditions");
        context.setScreen(() -> new PoliticsChoice(choice, null, action -> {})); context.waitTicks(3);
        var tile = choice.tiles().stream().filter(t -> t.detail().contains("£trigger_no£")).findFirst().orElseThrow();
        var at = context.computeOnClient(client -> { var w = widgets(client.gui.screen(), tile.name()).getFirst(); return new int[]{w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2}; });
        String text = shot(context, at[0], at[1], "politics-conditions");
        require(!text.contains("선택 조건을") && !text.contains("£"), text);
        for (String name : List.of("kor-advisor-confirm", "kor-advisor-promote-confirm")) {
            var confirm = DiplomacySourceViews.window(name);
            context.setScreen(() -> new CommanderConfirmation(confirm)); park(context);
            context.takeScreenshot("hoi-original-texts-" + name + "-gui2");
        }
    }
    private static void periods(ClientGameTestContext context) throws IOException {
        var tree = new DialogPayloads.Show(fixture("kor-jeon-trait-tree"), true).view();
        for (var entry : Map.of("cavalry_expert", "전투에서 속도와 기동성을 올려주는 전문가", "expert_improviser", "선행 조건이 모두 충족되지 않음").entrySet()) {
            var tile = tree.tiles().stream().filter(t -> t.section().equals(entry.getKey())).findFirst().orElseThrow();
            context.setScreen(() -> new CommanderTraits(tree, null, action -> {})); park(context);
            int[] at = context.computeOnClient(client -> {
                var screen = (CommanderTraits)client.gui.screen(); var node = tile.traitNode();
                for (int step = 0; step < 100 && !screen.visible(node); step++) screen.mouseScrolled(screen.x(180), screen.y(200), 0, -1);
                try {
                    var top = CommanderTraits.class.getDeclaredMethod("nodeY", DialogView.TraitNode.class); top.setAccessible(true);
                    return new int[]{screen.x(180 + 105 * node.column()), (int)top.invoke(screen, node) + 6};
                } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            });
            context.getInput().setCursorPos(at[0] * 2, at[1] * 2); context.waitTicks(40);
            context.takeScreenshot("hoi-original-texts-period-" + entry.getKey().replace('_', '-') + "-gui2");
            require(context.computeOnClient(client -> ((CommanderTraits)client.gui.screen()).tooltipBounds() != null), entry.getKey());
            require(tile.detail().contains(entry.getValue() + "§r"), tile.detail());
        }
        var production = new Gson().fromJson(fixture("kor-production-mio-unassigned"), IndustryView.class);
        context.setScreen(() -> new IndustryScreen(MenuTab.PRODUCTION, production.session(), production, request -> {})); context.waitTicks(3);
        var logo = context.computeOnClient(client -> client.gui.screen().children().stream().filter(w -> w instanceof AbstractWidget b && b.getMessage().getString().startsWith("군수산업체 · ")).map(w -> (AbstractWidget)w)
                .map(w -> new int[]{w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2}).findFirst().orElseThrow());
        String assign = shot(context, logo[0], logo[1], "period-manufacturer");
        require(assign.endsWith("클릭하여 할당"), assign);
        var event = new DialogPayloads.Show(Files.readString(Path.of(System.getenv("HOI_LEADER_EVENT_PREVIEW"), "event-china-98.json")), true).view();
        context.setScreen(() -> { var stack = new DialogStack(null, (view, id) -> {}); stack.add(event); return stack; }); context.waitTicks(3);
        int[] choice = context.computeOnClient(client -> {
            var w = widgets(((DialogStack)client.gui.screen()).find(event.token()), event.choices().getFirst().label()).getFirst();
            return new int[]{w.getX() * 2 + w.getWidth(), w.getY() * 2 + w.getHeight()};
        });
        context.getInput().setCursorPos(choice[0], choice[1]); context.waitTicks(4);
        context.takeScreenshot("hoi-original-texts-period-event-gui2");
        require(event.choices().getFirst().tooltip().startsWith("§C작업 중§!\n"), event.choices().getFirst().tooltip());
    }
    private static String fixture(String name) throws IOException { return Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"), name + ".json")); }
    private static List<AbstractWidget> widgets(net.minecraft.client.gui.screens.Screen screen, String name) {
        return screen.children().stream().filter(w -> w instanceof AbstractWidget widget && widget.getMessage().getString().equals(name)).map(w -> (AbstractWidget)w).toList();
    }
    private static void park(ClientGameTestContext context) { context.getInput().setCursorPos(2550, 1430); context.waitTicks(3); }
    private static void hoverText(ClientGameTestContext context, String button, String name, String expected) {
        var at = context.computeOnClient(client -> { var w = widgets(client.gui.screen(), button).getFirst(); return new int[]{w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2}; });
        String text = shot(context, at[0], at[1], name);
        require(text.equals(expected), text);
    }
    private static String shot(ClientGameTestContext context, int x, int y, String name) {
        context.getInput().setCursorPos(x * 2, y * 2); context.waitTicks(4);
        context.takeScreenshot("hoi-original-texts-" + name + "-gui2");
        return context.computeOnClient(client -> String.join("\n", TooltipProbe.hovered(client, x, y)));
    }
    private static void require(boolean value, String text) { if (!value) FAILURES.add(text); }
}
