package dev.hoi.client.ui.hud;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.tooltip.TooltipLayer;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.country.CountryDisplay;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudDetail;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

public final class HudMenuTooltipTest {
    private record Hover(String photo, String button, String summary, String detail) {}
    private static final List<Hover> HOVERS = List.of(
            new Hover("politics", "국가 정보 메뉴", "대한민국", "클릭하여 정치 화면을 보거나 숨기기\n우클릭하여 자국의 외교 화면을 보거나 숨기기"),
            new Hover("decisions", "결정 메뉴", "결정\n\n사건 혹은 결정의 시간제한 (2)\n민정 이양 약속 (12일 남음)\n공적들의 움직임 (20일 남음)\n내릴 수 있는 결정 (3)\n감염자 자택격리\n민주당과 협치\n한일관계 개선 시도",
                    "\n결정을 내리고 국가에 일어나는 사건에 대응합니다.\n\n우클릭하여 현재 내릴 수 있는 모든 결정의 알림을 끕니다"),
            new Hover("intelligence", "정보기관 메뉴", "정보기관", "국가 정보기관을 관리하고 새로운 공작원을 모집하여 정보 능력을 확장합니다."),
            new Hover("research", "연구 메뉴", "연구", "국가의 발전을 위해 기술을 연구합니다."),
            new Hover("trade", "무역 & 경제 메뉴", "무역 & 경제", "세계의 자원을 거래하고 국가 경제를 관리합니다."),
            new Hover("construction", "건설 메뉴", "건설", "건물을 건설하고 진행 중인 건설 현황을 확인합니다."),
            new Hover("production", "생산 메뉴", "생산", "육군, 해군, 공군을 위한 장비를 생산합니다."),
            new Hover("recruitment", "모병 및 배치 메뉴", "모병 및 배치", "사단과 편제를 설정하고, 지도상에 병력을 배치합니다."),
            new Hover("logistics", "군수 메뉴", "군수", "장비의 생산 및 사용 현황의 세부 사항을 확인합니다."),
            new Hover("officer-corps", "장교단 메뉴", "장교단", "군사 고문과 이론가를 관리하고, 육군, 해군 및 공군 정신을 선택하며, 군 교리를 잠금 해제합니다."),
            new Hover("army", "사단의 개요를 확인합니다.", "육군", "사단의 개요를 확인합니다."),
            new Hover("navy", "함대의 개요를 확인합니다.", "해군", "함대의 개요를 확인합니다."),
            new Hover("air", "공군의 개요를 확인합니다.", "공군", "공군의 개요를 확인합니다."),
            new Hover("world-tension", "데프콘", "우리는 2.5%(을)를 유발함\n가장 많은 세계 긴장도를 유발한 국가: 조선민주주의인민공화국 (7.5%)",
                    "\n최근 변화:\n- 조선민주주의인민공화국\n7.5% - 선전포고 (2020-01-01)\n- 대한민국\n2.5% - 선전포고 (2020-01-01)\n\n이력을 열려면 클릭하십시오"));
    private static final String TENSION = "우리는 2.5%(을)를 유발함\n가장 많은 세계 긴장도를 유발한 국가: §e조선민주주의인민공화국§f (7.5%)" + ProtocolTooltip.DELAYED
            + "\n\n§e최근 변화:§f\n§e- §f§e조선민주주의인민공화국§f\n     7.5% - 선전포고 (2020-01-01)\n§e- §f§e대한민국§f\n     2.5% - 선전포고 (2020-01-01)\n\n이력을 열려면 §a클릭§f하십시오";
    private static final String TENSION_WITHOUT_SOURCE = ProtocolTooltip.DELAYED + "\n\n§e현재 긴장도 발생 원인 없음§f\n\n이력을 열려면 §a클릭§f하십시오";
    private record Shown(String text, String green) {}
    private HudMenuTooltipTest() {}
    public static void run(ClientGameTestContext game, MenuView menu) {
        var previous = game.computeOnClient(c -> ClientCampaignHud.visible() ? HudPayloads.State.of(ClientCampaignHud.country(), ClientCampaignHud.hud()) : HudPayloads.State.HIDDEN);
        var hud = menu.hud().withDecisionAlerts(3, new CountryHud.DecisionAlerts(HudMenuGlowTest.available(3), List.of(HudMenuGlowTest.EVENT, HudMenuGlowTest.MISSION), HudMenuGlowTest.texts()));
        try {
            for (int[] size : new int[][]{{1920, 1080}, {2560, 1440}}) {
                game.getInput().resizeWindow(size[0], size[1]);
                game.runOnClient(c -> {
                    c.options.guiScale().set(2); HudMenuBar.clear();
                    CountryDisplays.accept(new CountryDisplay.Table(List.of(new CountryDisplay.Entry(menu.country(), "대한민국", menu.country(), 0x4d64af))));
                    ClientCampaignHud.accept(HudPayloads.State.of(menu.country(), tension(hud, TENSION)));
                });
                game.setScreen(MapCursor::new);
                game.getInput().setCursorPos(size[0] / 2.0, size[1] - 40); game.waitTicks(3);
                for (var hover : HOVERS) hover(game, hover, size[0] + "x" + size[1] + "-gui2");
                game.getInput().setCursorPos(size[0] / 2.0, size[1] - 40); game.waitTicks(8);
                game.runOnClient(c -> ClientCampaignHud.accept(HudPayloads.State.of(menu.country(), tension(hud, TENSION_WITHOUT_SOURCE))));
                hover(game, new Hover("world-tension-without-source", "데프콘", null, "현재 긴장도 발생 원인 없음\n\n이력을 열려면 클릭하십시오"), size[0] + "x" + size[1] + "-gui2");
            }
        } finally {
            game.setScreen(() -> null);
            game.runOnClient(c -> { HudMenuBar.clear(); CountryDisplays.clear(); ClientCampaignHud.accept(previous); });
        }
    }
    private static CountryHud tension(CountryHud hud, String text) {
        var details = new HashMap<>(hud.details());
        details.put("world_tension", new HudDetail(List.of(), text));
        return new CountryHud(hud.armyExperience(), hud.navyExperience(), hud.airExperience(), hud.gdpBillions(), hud.debtBillions(), .625,
                hud.nuclearResearched(), hud.nuclearStockpile(), hud.national(), details, hud.availableDecisions(), hud.decisionAlerts(), hud.unlockedEquipment(), hud.alerts());
    }
    private static void hover(ClientGameTestContext game, Hover hover, String size) {
        int[] point = game.computeOnClient(c -> c.gui.screen().children().stream().filter(child -> child instanceof AbstractWidget w && w.getMessage().getString().equals(hover.button()))
                .map(child -> (AbstractWidget) child).map(w -> new int[]{w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2}).findFirst().orElseThrow());
        game.getInput().setCursorPos(point[0] * 2, point[1] * 2); game.waitTicks(2);
        check(game, hover.summary(), point, hover.photo() + " " + size + " starts with the name and the current state only");
        game.takeScreenshot("hoi-menu-tooltip-" + hover.photo() + "-first-" + size);
        check(game, hover.summary(), point, hover.photo() + " " + size + " keeps the summary before one second");
        game.waitTicks(25);
        check(game, hover.summary() == null ? hover.detail() : hover.summary() + "\n" + hover.detail(), point, hover.photo() + " " + size + " adds the description after one second");
        if (hover.button().equals("데프콘")) {
            var shown = game.computeOnClient(c -> shown(c, point[0], point[1]));
            if (!shown.green().equals("클릭")) throw new AssertionError("Only the original word may be green: " + shown);
            if (shown.text().startsWith("\n")) throw new AssertionError("The delayed part must not begin with a blank line: " + shown);
        }
        game.takeScreenshot("hoi-menu-tooltip-" + hover.photo() + "-later-" + size);
    }
    private static void check(ClientGameTestContext game, String expected, int[] point, String message) {
        var shown = game.computeOnClient(c -> shown(c, point[0], point[1]));
        if (expected == null ? shown != null : shown == null || !paragraphs(shown.text()).equals(paragraphs(expected))) throw new AssertionError("The menu tooltip " + message + ": " + shown);
    }
    private static List<String> paragraphs(String text) {
        return List.of(text.replaceAll("[ \\uE000-\\uF8FF]", "").replaceAll("(?<!\n)\n(?!\n)", "").split("\n+"));
    }
    private static Shown shown(Minecraft client, int x, int y) {
        var rows = new ArrayList<String>();
        var green = new StringBuilder();
        boolean[] tooltip = {false, false};
        var graphics = new GuiGraphicsExtractor(client, new GuiRenderState(), x, y) {
            @Override public void tooltip(Font font, List<ClientTooltipComponent> components, int x, int y, ClientTooltipPositioner positioner, Identifier style, boolean focused) {
                tooltip[0] = true; tooltip[1] = true;
                super.tooltip(font, components, x, y, positioner, style, focused);
                tooltip[0] = false;
            }
            @Override public void text(Font font, FormattedCharSequence line, int x, int y, int color, boolean shadow) {
                if (tooltip[0]) {
                    var row = new StringBuilder();
                    line.accept((index, style, character) -> {
                        row.appendCodePoint(character);
                        if (style.getColor() != null && style.getColor().getValue() == Tooltips.GOOD) green.appendCodePoint(character);
                        return true;
                    });
                    rows.add(row.toString());
                }
                super.text(font, line, x, y, color, shadow);
            }
        };
        client.gui.screen().extractRenderState(graphics, x, y, 0);
        graphics.extractDeferredElements(x, y, 0);
        TooltipLayer.flush();
        return tooltip[1] ? new Shown(String.join("\n", rows), green.toString()) : null;
    }
}
