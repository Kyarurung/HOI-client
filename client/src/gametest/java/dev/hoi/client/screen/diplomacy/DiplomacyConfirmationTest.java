package dev.hoi.client.screen.diplomacy;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

final class DiplomacyConfirmationTest {
    private static final CountryView SOURCE = DiplomacySourceViews.load("kor-diplomacy-PRK");
    private static final String REFUSED = source("access").orElseThrow().prediction();
    private static final String ACCEPTED = "§e상대가 수락할 것입니다.§r\n\n긍정적: §a50§r\n부정적: §c-35§r\n\n§a긍정적§r이 §c부정적§r보다 최소 §e1§r 더 높아야 받아들여질 수 있습니다. 현재 평판은 §e15§r입니다.\n\n§e대한민국§r에 대한 §e조선§r의 의견:§a50§r\n\n기본 거부감:§c-35§r";
    private static final List<CountryView.Action> ACTIONS = List.of(
            action("access", "군사 통행권 요청", true, false, REFUSED, "군사 통행권은 우리 군대가 저들 영토 내에서 이동할 수 있게 합니다."),
            action("air_access", "공군기지 이용권 요청", false, false, ACCEPTED, "공군기지 이용권이 있으면 우리 비행기를 해당 공군기지에 배치할 수 있습니다."),
            action("improve", "관계 개선", false, false, "", "외교 관계를 개선합니다."),
            action("pact", "불가침조약", false, true, "이 국가는 다른 플레이어가 지배하고 있으므로 그 플레이어의 뜻대로 반응할 것입니다.", "서로 간에 선전포고를 하지 않기로 약속합니다."),
            action("embargo", "금수 조치", false, false, "", "상대가 우리 자원을 수입하지 못하게 합니다. 우리가 상대에게 하는 수출도 취소되며, 양국 관계가 악화됩니다.\n"),
            action("leave_faction", "세력 탈퇴", false, false, "", "§e서태평양 안보 회의§r 탈퇴"),
            action("invite_faction", "세력에 초대", true, false, REFUSED,
                    "§e조선민주주의인민공화국§r 측을 §e서태평양 안보 회의§r에 초대합니다. 수락한다면 양국은 전쟁에서 서로의 도움을 요청할 수 있습니다. 세력 맹주국은 §e대한민국§r입니다.\n세력 회원국 사이에 오간 의용군은 본국으로 귀환합니다."),
            asked(action("guarantee", "독립 보장", false, false, "", "§e조선민주주의인민공화국§r 측의 독립을 보장한다는 것은 해당 국가를 침공하는 국가를 상대로 전쟁을 치르겠다는 뜻입니다."),
                    new CountryView.Question(null, "", List.of(), List.of(flag("JAP", "\n이미 §e조선민주주의인민공화국§r 상대로 유효한 전쟁 명분이 있음"), flag("KOR", "\n§e조선민주주의인민공화국§r 상대로 전쟁 명분 생성 중")))),
            asked(action("justify", "전쟁 명분 정당화", false, false, "", "전쟁 명분은 정치력이 §e50.00§r 소모되며 §e160§r일 지속됩니다."),
                    new CountryView.Question(new CountryView.Item("2%", "이 전쟁 명분 정당화는 세계 긴장도를 §e2%§r 올립니다."), "전쟁 명분 변동치\n§e대한민국§r 변동치: \n£wargoal_time_modifier_texticon 전쟁 명분 정당화 시간: §a-20%§r\n세계 긴장도: §a-0.9%§r",
                            List.of(new CountryView.Item("정복", "정복")), List.of())),
            asked(action("declare", "선전포고", false, false, "", "선전포고할 전쟁 명분을 선택하십시오."),
                    new CountryView.Question(new CountryView.Item("10%", ""), "", List.of(new CountryView.Item("정복", "정복" + ProtocolTooltip.DELAYED + "\n\n§e평양§r 지역을 §e조선민주주의인민공화국§r 측으로부터 빼앗습니다.\n\n이 전쟁 명분을 이용하면 평화 회담에서 더 저렴한 비용에 주를 선택할 수 있습니다.")),
                            SOURCE.countries().stream().limit(14).map(country -> flag(country.tag(), "")).toList())),
            action("cancel_justify", "전쟁 명분 정당화 취소", false, false, "", "§e정복§r 취소(§e5%§r)"),
            action("peace:1", "합의 평화 제안", true, false, REFUSED, ""),
            action("market_access", "시장 접근권 협상", false, false, ACCEPTED, "시장 접근권이 있으면 서로의 시장에서 장비를 구매할 수 있게 됩니다."));
    private DiplomacyConfirmationTest() {}
    private static CountryView.Action action(String id, String name, boolean declined, boolean human, String prediction, String confirmation) {
        return new CountryView.Action(id, name, source(id).map(CountryView.Action::detail).orElse(""), true, List.of(), declined, human, prediction, confirmation);
    }
    private static CountryView.Action asked(CountryView.Action action, CountryView.Question question) {
        return new CountryView.Action(action.id(), action.name(), action.detail(), true, List.of(), false, false, "", action.confirmation(), question);
    }
    private static Optional<CountryView.Action> source(String id) { return SOURCE.actions().entries().stream().filter(action -> action.id().equals(id)).findFirst(); }
    private static CountryView.Item flag(String tag, String relation) {
        return new CountryView.Item(tag, "§e" + SOURCE.countries().stream().filter(country -> country.tag().equals(tag)).findFirst().orElseThrow().name() + "§r" + relation);
    }
    static void run(ClientGameTestContext context) {
        var requests = new ArrayList<CountryPayloads.Action>();
        var view = DiplomacySourceViews.with(SOURCE, new CountryView.Actions(UUID.randomUUID().toString(), 9, "", ACTIONS), SOURCE.relations());
        for (int width : List.of(2560, 1920, 1280)) {
            context.getInput().resizeWindow(width, width * 9 / 16);
            context.runOnClient(client -> client.options.guiScale().set(2));
            context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
            context.waitTicks(3);
            for (var action : ACTIONS) {
                context.getInput().setCursorPos(width - 5, 80);
                context.runOnClient(client -> open((DiplomacyCountryScreen)client.gui.screen(), action.name()));
                context.waitTicks(3);
                context.takeScreenshot("hoi-diplomacy-confirm-" + action.id().replace(":1", "") + "-" + width + "-gui2");
                switch (action.id()) {
                    case "declare" -> {
                        hover(context, 138, 158, "declare-goal", width);
                        hover(context, 57, 371, "declare-flag", width);
                        countries(context);
                    }
                    case "justify" -> {
                        hover(context, 173, 200, "justify-modifiers", width);
                        hover(context, 264, 200, "justify-tension", width);
                    }
                    case "guarantee" -> hover(context, 62, 222, "guarantee-flag", width);
                    default -> {}
                }
                context.runOnClient(client -> {
                    var window = (DiplomacyConfirmation)client.gui.screen();
                    var cancel = button(window, "취소");
                    var send = button(window, "실행");
                    check(cancel.getY() == send.getY() && window.covers(cancel.getX(), cancel.getY()) && window.covers(send.getRight() - 1, send.getBottom() - 1) && send.getBottom() < window.height,
                            "Both buttons must stay inside the window on screen: " + action.id() + " " + width);
                    if (width == 2560 && action.id().equals("access")) check(cancel.getX() == 543 && send.getX() == 683 && cancel.getY() == 409 && cancel.getWidth() == 62 && cancel.getHeight() == 18,
                            "Buttons must keep the original 70,255 and 350,255 places: " + cancel.getX() + "," + cancel.getY() + " " + send.getX() + " " + cancel.getWidth() + "x" + cancel.getHeight());
                    click(window, send, InputConstants.MOUSE_BUTTON_RIGHT);
                    window.mouseClicked(new MouseButtonEvent(2, window.height - 2, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                    check(client.gui.screen() == window && requests.isEmpty(), "Right clicks and clicks beside the window must do nothing: " + action.id());
                    click(window, cancel, InputConstants.MOUSE_BUTTON_LEFT);
                    check(client.gui.screen() == window.parent && requests.isEmpty(), "Cancel must return without sending: " + action.id());
                });
            }
            context.runOnClient(client -> open((DiplomacyCountryScreen)client.gui.screen(), "군사 통행권 요청"));
            var strip = context.computeOnClient(client -> { var window = (DiplomacyConfirmation)client.gui.screen(); return new int[]{window.x(444), window.y(213)}; });
            context.getInput().setCursorPos(strip[0] * 2, strip[1] * 2);
            context.waitTicks(15);
            context.takeScreenshot("hoi-diplomacy-confirm-answer-tooltip-" + width + "-gui2");
            context.runOnClient(client -> {
                var window = (DiplomacyConfirmation)client.gui.screen();
                window.keyPressed(new KeyEvent(InputConstants.KEY_NUMPADENTER, 0, 0));
                check(client.gui.screen() == window.parent && requests.size() == 1 && requests.getFirst().id().equals("access") && requests.getFirst().revision() == 9,
                        "Enter must send the shown action once: " + requests);
            });
            requests.clear();
        }
    }
    private static void hover(ClientGameTestContext context, int x, int y, String name, int width) {
        var point = context.computeOnClient(client -> { var window = (DiplomacyConfirmation)client.gui.screen(); return new int[]{window.x(x), window.y(y)}; });
        context.getInput().setCursorPos(point[0] * 2, point[1] * 2);
        context.waitTicks(25);
        context.takeScreenshot("hoi-diplomacy-confirm-" + name + "-tooltip-" + width + "-gui2");
    }
    private static void countries(ClientGameTestContext context) {
        context.runOnClient(client -> {
            var window = (DiplomacyConfirmation)client.gui.screen();
            var row = button(window, "정복");
            check(row.getX() == window.x(37) && row.getY() == window.y(144) && row.getWidth() == window.s(202), "The war goal must be drawn as an original list row");
            click(window, row, InputConstants.MOUSE_BUTTON_LEFT);
            check(client.gui.screen() == window && window.maximumScroll() == 1 + 4 * 37 - 109, "Fourteen countries fill four rows of the list: " + window.maximumScroll());
            window.mouseScrolled(window.x(60), window.y(160), 0, -1);
            check(window.scroll == 0, "The wheel over the war goals must not move the countries");
            window.mouseScrolled(window.x(60), window.y(400), 0, -1);
            check(window.scroll == 37, "One wheel step moves one row of countries: " + window.scroll);
            window.mouseScrolled(window.x(60), window.y(400), 0, -1);
            check(window.scroll == window.maximumScroll(), "The list stops at its last row: " + window.scroll);
            var bar = window.bar();
            window.mouseClicked(at(bar.x() + 4, bar.top() + 3), false);
            check(window.scroll == window.maximumScroll() - 37, "The upper arrow moves one row back: " + window.scroll);
            window.mouseClicked(at(bar.x() + 4, bar.top() + 20), false);
            window.mouseDragged(at(bar.x() + 4, bar.bottom()), 0, 5);
            window.mouseReleased(at(bar.x() + 4, bar.bottom()));
            check(window.scroll == window.maximumScroll(), "Dragging the thumb down reaches the last row: " + window.scroll);
        });
    }
    private static MouseButtonEvent at(double x, double y) { return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)); }
    private static void open(DiplomacyCountryScreen screen, String name) {
        for (int direction : new int[]{50, -50})
            if (screen.children().stream().noneMatch(child -> child instanceof Button button && button.getMessage().getString().equals(name)))
                screen.mouseScrolled(screen.panelWidth() - 15, screen.height - 70, 0, direction);
        button(screen, name).onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
    }
    private static Button button(Screen screen, String name) {
        return screen.children().stream().filter(child -> child instanceof Button button && button.getMessage().getString().equals(name)).map(Button.class::cast).findFirst()
                .orElseThrow(() -> new AssertionError("Missing diplomacy button " + name));
    }
    private static void click(Screen screen, Button button, int mouse) {
        var event = new MouseButtonEvent(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(mouse, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
