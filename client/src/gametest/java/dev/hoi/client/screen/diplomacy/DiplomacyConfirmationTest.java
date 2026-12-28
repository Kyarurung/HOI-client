package dev.hoi.client.screen.diplomacy;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.protocol.agency.AgencyIntelDomain;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

final class DiplomacyConfirmationTest {
    private static final String REFUSED = "§Y상대가 수락하지 않을 것입니다.§!\n\n§R기본 거부감: -50§!\n§R대한민국§f의 의견: -20§!", ACCEPTED = "§Y상대가 수락할 것입니다.§!\n\n§G기본 이유: +30§!";
    private static final List<CountryView.Action> ACTIONS = List.of(
            action("access", "군사 통행권 요청", true, false, REFUSED, "군사 통행권은 우리 군대가 저들 영토 내에서 이동할 수 있게 합니다."),
            action("air_access", "공군기지 이용권 요청", false, false, ACCEPTED, "공군기지 이용권이 있으면 우리 비행기를 해당 공군기지에 배치할 수 있습니다."),
            action("improve", "관계 개선", false, false, "", "외교 관계를 개선합니다."),
            action("pact", "불가침조약", false, true, "§Y상대 플레이어가 직접 답합니다.§!", "서로 간에 선전포고를 하지 않기로 약속합니다."),
            action("embargo", "금수 조치", false, false, "", "상대가 우리 자원을 수입하지 못하게 합니다. 우리가 상대에게 하는 수출도 취소되며, 양국 관계가 악화됩니다.\n"),
            action("leave_faction", "세력 탈퇴", false, false, "", "§H집단안보조약기구§! 탈퇴"),
            action("invite_faction", "세력에 초대", true, false, REFUSED,
                    "§H조선민주주의인민공화국§! 측을 §H집단안보조약기구§!에 초대합니다. 수락한다면 양국은 전쟁에서 서로의 도움을 요청할 수 있습니다. 세력 맹주국은 §H대한민국§!입니다.\n세력 회원국 사이에 오간 의용군은 본국으로 귀환합니다."),
            action("guarantee", "독립 보장", false, false, "", "§H조선민주주의인민공화국§! 측의 독립을 보장한다는 것은 해당 국가를 침공하는 국가를 상대로 전쟁을 치르겠다는 뜻입니다. 독립 보장은 §Y세계 긴장도§!를 §Y5%§! 낮춥니다."),
            action("justify", "전쟁 명분 정당화", false, false, "", "전쟁 명분은 정치력이 §Y0.20§! 소모되며 §Y135§!일 지속됩니다."),
            action("declare", "선전포고", false, false, "", "선전포고할 전쟁 명분을 선택하십시오."),
            action("market_access", "시장 접근권 협상", false, false, ACCEPTED, "시장 접근권이 있으면 서로의 시장에서 장비를 구매할 수 있게 됩니다."));
    private DiplomacyConfirmationTest() {}
    private static CountryView.Action action(String id, String name, boolean declined, boolean human, String prediction, String confirmation) {
        return new CountryView.Action(id, name, "툴팁 " + name, true, List.of(), declined, human, prediction, confirmation);
    }
    static void run(ClientGameTestContext context) {
        var requests = new ArrayList<CountryPayloads.Action>();
        var reports = Arrays.stream(AgencyIntelDomain.values()).map(domain -> new CountryView.Report(domain, 0, List.of())).toList();
        var view = new CountryView("KOR", CountryHud.UNKNOWN, "PRK", "조선민주주의인민공화국", false, List.of(new CountryView.Choice("PRK", "조선민주주의인민공화국")), List.of(), List.of(), reports,
                new CountryView.Actions(UUID.randomUUID().toString(), 9, "", ACTIONS), List.of());
        for (int width : List.of(2560, 1920, 1280)) {
            context.getInput().resizeWindow(width, width * 9 / 16);
            context.runOnClient(client -> client.options.guiScale().set(2));
            context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
            context.waitTicks(3);
            for (var action : ACTIONS) {
                context.getInput().setCursorPos(width - 5, 80);
                context.runOnClient(client -> open((DiplomacyCountryScreen)client.gui.screen(), action.name()));
                context.waitTicks(3);
                context.takeScreenshot("hoi-diplomacy-confirm-" + action.id() + "-" + width + "-gui2");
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
