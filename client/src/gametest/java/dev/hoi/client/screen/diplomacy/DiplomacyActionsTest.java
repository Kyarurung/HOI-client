package dev.hoi.client.screen.diplomacy;

import dev.hoi.protocol.agency.*;
import dev.hoi.protocol.country.*;
import dev.hoi.protocol.hud.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import java.util.*;

public final class DiplomacyActionsTest {
    private DiplomacyActionsTest() {}
    public static void run(ClientGameTestContext context) {
        DiplomacyTitleRowTest.run(context);
        source(context);
        leased(context);
        targets(context);
        proposal(context);
        scrollbars(context);
        DiplomacySubjectRelationTest.run(context);
        DiplomacyConfirmationTest.run(context);
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(c -> c.options.guiScale().set(2));
        String session = UUID.randomUUID().toString();
        var requests = new ArrayList<CountryPayloads.Action>();
        var view = fixture(session, 3);
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-actions-gui2");
        context.runOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            var drawn = screen.children().stream().filter(w -> w instanceof Button).map(w -> ((Button)w).getMessage().getString())
                    .filter(name -> LISTED.contains(name) || name.equals("무기대여 요청 응답")).toList();
            if (drawn.contains("무기대여 요청 응답") || drawn.isEmpty() || !LISTED.subList(0, drawn.size()).equals(drawn))
                throw new AssertionError("Only the source diplomacy actions are listed, in source order: " + drawn);
            var disabled = button(screen, "독립 보장");
            if (disabled.active) throw new AssertionError("Authoritative disabled action became enabled");
            var accept = button(screen, "군사 통행권 요청");
            int x = accept.getX() + accept.getWidth() / 2, y = accept.getY() + accept.getHeight() / 2;
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y,
                    new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0)), false);
            if (c.gui.screen() != screen || !requests.isEmpty()) throw new AssertionError("Right click opened a diplomatic action");
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y,
                    new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            if (!(c.gui.screen() instanceof DiplomacyConfirmation window) || window.allowsMovement()) throw new AssertionError("Confirmation failed to capture movement input");
            if (!requests.isEmpty()) throw new AssertionError("Opening confirmation sent an action");
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-proposal-confirm-gui2");
        context.runOnClient(c -> {
            var window = (DiplomacyConfirmation)c.gui.screen();
            window.mouseScrolled(window.width / 2.0, window.height / 2.0, 0, -20);
            if (!requests.isEmpty()) throw new AssertionError("Scrolling confirmation sent an action");
            window.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0));
            var screen = window.parent;
            if (c.gui.screen() != screen || !screen.allowsMovement() || !requests.isEmpty()) throw new AssertionError("Escape cancellation mutated diplomacy");
            press(button(screen, "군사 통행권 요청"));
            var send = button(c.gui.screen(), "실행");
            press(send);
            press(send);
            if (c.gui.screen() != screen || button(screen, "군사 통행권 요청").active) throw new AssertionError("Sending must return to the diplomacy screen and lock its rows until the server answers");
            if (requests.size() != 1 || !requests.getFirst().session().equals(session) || requests.getFirst().revision() != 3
                    || !requests.getFirst().id().equals("access")) throw new AssertionError("Request did not retain its authoritative session and action");
            for (int tick = 0; tick < 100; tick++) screen.tick();
            if (!button(screen, "군사 통행권 요청").active) throw new AssertionError("Lost response left diplomacy permanently pending");
            if (requests.size() != 1) throw new AssertionError("Timeout retransmitted a mutation");
            screen.update(CountryPayloads.Response.of(screen.token(), fixture(session, 4)));
            screen.update(CountryPayloads.Response.of(screen.token(), view));
            if (screen.view().actions().revision() != 4) throw new AssertionError("Stale revision replaced current diplomacy");
        });
        var point = context.computeOnClient(c -> {
            var button = button((DiplomacyCountryScreen)c.gui.screen(), "독립 보장");
            return new double[]{(button.getX() + button.getWidth() / 2.0) * c.getWindow().getGuiScale(), (button.getY() + button.getHeight() / 2.0) * c.getWindow().getGuiScale()};
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(15);
        context.takeScreenshot("hoi-diplomacy-disabled-condition-gui2");
        context.runOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            screen.mouseScrolled(screen.panelWidth() - 15, screen.height - 70, 0, -50);
            press(button(screen, "시장 접근권 협상"));
            press(button(c.gui.screen(), "실행"));
            if (requests.size() != 2 || !requests.getLast().id().equals("market_access")) throw new AssertionError("Final diplomacy action was unreachable");
            String old = screen.token();
            screen.select("JAP");
            screen.update(CountryPayloads.Response.of(old, view));
            if (screen.view() != null) throw new AssertionError("Previous country response crossed target selection");
            var reopened = new DiplomacyCountryScreen(view, requests::add);
            c.gui.setScreen(reopened);
            reopened.update(CountryPayloads.Response.of(old, fixture(session, 7)));
            if (reopened.view().actions().revision() != 3) throw new AssertionError("Old session response crossed reopen");
        });
        context.getInput().resizeWindow(1600, 1000);
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-actions-compact-gui2");
        context.runOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            for (var child : screen.children()) if (child instanceof Button b && (b.getX() < 0 || b.getY() < 0 || b.getRight() > screen.width || b.getBottom() > screen.height))
                throw new AssertionError("Diplomacy action escaped compact screen bounds");
        });
    }
    private static void proposal(ClientGameTestContext context) {
        var tiles = List.of(new dev.hoi.protocol.dialog.DialogView.Tile("sender", "PRK", "조선민주주의인민공화국", "politics/leaders/prk_kim_jongun", ""),
                new dev.hoi.protocol.dialog.DialogView.Tile("receiver", "KOR", "대한민국", "politics/leaders/kor_moon_jae_in_char", ""));
        var choices = List.of(new dev.hoi.protocol.dialog.DialogView.Choice("reject", "거부"), new dev.hoi.protocol.dialog.DialogView.Choice("accept", "승인"));
        String token = UUID.randomUUID().toString();
        var view = new dev.hoi.protocol.dialog.DialogView(token, 1, dev.hoi.protocol.dialog.DialogView.Kind.DIPLOMACY, "군사 통행권 요청", "조선민주주의인민공화국",
                "§e조선민주주의인민공화국§r 측은 우리 영토 내에서 그들의 군대를 이동하기를 원합니다.", "country/prk/flag", "", "", tiles, choices);
        var chosen = new ArrayList<String>();
        for (int[] size : new int[][]{{1920, 1080}, {2560, 1440}}) {
            context.getInput().resizeWindow(size[0], size[1]);
            context.runOnClient(c -> c.options.guiScale().set(2));
            context.setScreen(() -> new dev.hoi.client.screen.dialog.DialogProposal(view, (shown, choice) -> chosen.add(choice)));
            context.waitTicks(3);
            context.takeScreenshot("hoi-diplomacy-proposal-popup-gui2-" + size[0]);
        }
        context.runOnClient(c -> {
            var screen = (dev.hoi.client.screen.dialog.DialogProposal)c.gui.screen();
            if (!dev.hoi.client.screen.dialog.DialogProposal.matches(view)) throw new AssertionError("Decline and accept diplomacy views must use the original proposal window");
            var labels = screen.children().stream().filter(w -> w instanceof Button).map(w -> ((Button)w).getMessage().getString()).toList();
            if (!labels.equals(List.of("거부", "승인"))) throw new AssertionError("Proposal popup must offer only decline and accept: " + labels);
            if (screen.panelLeft() != 527 || screen.panelTop() != 280 || screen.panelWidth() != 292 || screen.panelHeight() != 163)
                throw new AssertionError("Popup must keep the source 584x320 window at position -225,-160 from the centre at GUI 2: " + screen.panelLeft() + "," + screen.panelTop() + " " + screen.panelWidth() + "x" + screen.panelHeight());
            var decline = button(screen, "거부");
            var accept = button(screen, "승인");
            if (decline.getX() != 566 || decline.getY() != 413 || accept.getX() != 720 || accept.getY() != 413 || decline.getWidth() != 62 || decline.getHeight() != 18)
                throw new AssertionError("Buttons must use the source 77,265 and 386,265 positions: " + decline.getX() + "," + decline.getY() + " " + accept.getX() + "," + accept.getY() + " " + decline.getWidth() + "x" + decline.getHeight());
            var left = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(677, 300, left), false);
            screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(697, 310, left), 20, 10);
            screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(697, 310, left));
            if (screen.panelLeft() != 547 || screen.panelTop() != 290 || button(screen, "거부").getX() != 586 || !chosen.isEmpty())
                throw new AssertionError("Dragging the background must move the moveable popup without choosing: " + screen.panelLeft() + "," + screen.panelTop() + " " + chosen);
            screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0));
            screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
            if (!chosen.equals(List.of("reject")) || button(screen, "승인").active) throw new AssertionError("Escape must decline once and lock the popup until the server answers: " + chosen);
            screen.update(new dev.hoi.protocol.dialog.DialogView(token, 2, view.kind(), view.title(), view.subtitle(), view.body(), view.flag(), "", "", tiles, choices));
            screen.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
            if (!chosen.equals(List.of("reject", "accept"))) throw new AssertionError("Enter must accept after the next revision: " + chosen);
        });
        var states = String.join(", ", java.util.Collections.nCopies(24, "평안남도"));
        var transfer = new dev.hoi.protocol.dialog.DialogView(UUID.randomUUID().toString(), 1, dev.hoi.protocol.dialog.DialogView.Kind.DIPLOMACY, "주 통제권 이양", "대한민국",
                "§e대한민국§r 측이 우리에게 " + states + "의 통제권을 이양하려 합니다.", "country/kor/flag", "", "",
                List.of(new dev.hoi.protocol.dialog.DialogView.Tile("sender", "KOR", "대한민국", "politics/leaders/kor_moon_jae_in_char", ""),
                        new dev.hoi.protocol.dialog.DialogView.Tile("receiver", "PRK", "조선민주주의인민공화국", "politics/leaders/prk_kim_jongun", "")), choices);
        context.setScreen(() -> new dev.hoi.client.screen.dialog.DialogProposal(transfer, (shown, choice) -> chosen.add(choice)));
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-proposal-states-gui2");
        context.runOnClient(c -> {
            var screen = (dev.hoi.client.screen.dialog.DialogProposal)c.gui.screen();
            screen.mouseScrolled(677, 330, 0, -3);
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-proposal-states-scrolled-gui2");
    }
    private static void scrollbars(ClientGameTestContext context) {
        var left = new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0);
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(c -> c.options.guiScale().set(2));
        var requests = new ArrayList<CountryPayloads.Action>();
        var view = fixture(UUID.randomUUID().toString(), 3);
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-actions-scrollbar-gui2");
        context.runOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            int pane = Math.min(screen.width - 20, Math.max(210, screen.width * 550 / 2560)), barX = Math.round(508 * pane / 550f) + 4;
            if (!names(screen).contains("선전포고") || names(screen).contains("해상 봉쇄 실시")) throw new AssertionError("The action list must overflow at 1280x720 GUI 2: " + names(screen));
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(barX, screen.height - 35, left), false);
            screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(barX, screen.height - 35, left));
            if (names(screen).contains("선전포고")) throw new AssertionError("The lower scroll arrow must move the action list by one row");
            int track = screen.children().stream().filter(w -> w instanceof Button b && LISTED.contains(b.getMessage().getString())).mapToInt(w -> ((Button)w).getY()).min().orElseThrow() + 2;
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(barX, track, left), false);
            screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(barX, screen.height - 40, left), 0, screen.height - 40 - track);
            screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(barX, screen.height - 40, left));
            if (!names(screen).contains("해상 봉쇄 실시") || !requests.isEmpty()) throw new AssertionError("Dragging the slider must reach the last action without sending: " + names(screen));
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-actions-scrollbar-end-gui2");
        context.getInput().resizeWindow(2560, 1440);
        var actions = new ArrayList<CountryView.Action>();
        actions.add(new CountryView.Action("transfer", "주 통제권 이양", "", true, List.of(), false, false, "", " 점령지 통제권을 이양하면 해당 지역의 관리 책임도 함께 넘어갑니다."));
        for (int index = 0; index < 12; index++) actions.add(new CountryView.Action("transfer:state-" + index, "주 " + index, "", true));
        var reports = Arrays.stream(AgencyIntelDomain.values()).map(d -> new CountryView.Report(d, 0, List.of())).toList();
        var states = new CountryView("KOR", CountryHud.UNKNOWN, "PRK", "조선민주주의인민공화국", false,
                List.of(new CountryView.Choice("PRK", "조선민주주의인민공화국")), List.of(), List.of(), reports,
                new CountryView.Actions(UUID.randomUUID().toString(), 2, "", actions), List.of());
        context.setScreen(() -> new DiplomacyCountryScreen(states, requests::add));
        context.waitTicks(3);
        context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), "주 통제권 이양")));
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-state-control-scrollbar-gui2");
        context.runOnClient(c -> {
            var window = (DiplomacyTargets)c.gui.screen();
            int toolbar = dev.hoi.client.ui.hud.HudMenuBar.height(window.width);
            double scale = Math.max(.1, Math.min(.5, Math.min((window.width - 12) / 527.0, (window.height - toolbar - 12) / 532.0)));
            int x = (window.width - (int)Math.round(527 * scale)) / 2 + (int)Math.round(244 * scale) + 4;
            int top = Math.max(toolbar + 4, (window.height - (int)Math.round(532 * scale)) / 2);
            if (!names(window).contains("주 0") || names(window).contains("주 11")) throw new AssertionError("Twelve states must overflow the source list: " + names(window));
            window.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, top + (int)Math.round(465 * scale) - 4, left), false);
            window.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x, top + (int)Math.round(465 * scale) - 4, left));
            if (names(window).contains("주 0")) throw new AssertionError("The lower scroll arrow must move the state list by one row: " + names(window));
            window.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, top + (int)Math.round(300 * scale), left), false);
            window.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x, top + (int)Math.round(460 * scale), left), 0, 80);
            window.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x, top + (int)Math.round(460 * scale), left));
            if (!names(window).contains("주 11") || !window.selected().isEmpty() || !requests.isEmpty()) throw new AssertionError("Dragging the slider must reach the last state without selecting: " + names(window));
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-state-control-scrollbar-end-gui2");
    }
    private static List<String> names(net.minecraft.client.gui.screens.Screen screen) {
        return screen.children().stream().filter(w -> w instanceof Button).map(w -> ((Button)w).getMessage().getString()).toList();
    }
    private static void targets(ClientGameTestContext context) {
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(c -> c.options.guiScale().set(2));
        String session = UUID.randomUUID().toString();
        var requests = new ArrayList<CountryPayloads.Action>();
        var actions = new ArrayList<CountryView.Action>();
        actions.add(new CountryView.Action("improve", "관계 개선", "", true));
        actions.add(new CountryView.Action("join", "참전", "", true, List.of(), false, false, "", "우리도 §Y조선민주주의인민공화국§!의 전쟁에 참전하겠다고 제안합니다."));
        actions.add(new CountryView.Action("join:war-1", "중국-조선 전쟁", "", true));
        actions.add(new CountryView.Action("join:war-2", "일본-조선 전쟁", "휴전 중인 전쟁에는 참전할 수 없습니다.", false));
        actions.add(new CountryView.Action("transfer", "주 통제권 이양", "", true, List.of(), false, false, "", " 점령지 통제권을 이양하면 해당 지역의 관리 책임도 함께 넘어갑니다."));
        actions.add(new CountryView.Action("transfer:state-1", "평안남도", "", true));
        actions.add(new CountryView.Action("transfer:state-2", "평안북도", "", true));
        actions.add(new CountryView.Action("transfer:state-3", "자강도", "", true));
        var reports = Arrays.stream(AgencyIntelDomain.values()).map(d -> new CountryView.Report(d, 0, List.of())).toList();
        var view = new CountryView("KOR", CountryHud.UNKNOWN, "PRK", "조선민주주의인민공화국", false,
                List.of(new CountryView.Choice("PRK", "조선민주주의인민공화국")), List.of(), List.of(), reports,
                new CountryView.Actions(session, 5, "", actions), List.of());
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-target-rows-gui2");
        context.runOnClient(c -> {
            var screen = (DiplomacyCountryScreen)c.gui.screen();
            var names = screen.children().stream().filter(w -> w instanceof Button).map(w -> ((Button)w).getMessage().getString()).toList();
            if (names.contains("중국-조선 전쟁") || names.contains("평안남도") || names.contains("평안북도") || !names.contains("참전") || !names.contains("주 통제권 이양"))
                throw new AssertionError("Join and state-control targets must stay out of the action list: " + names);
            var first = button(screen, "관계 개선");
            var second = button(screen, "참전");
            if (first.getWidth() != 114 || first.getHeight() != 14 || first.getX() != 139 || second.getY() - first.getY() < 14 || second.getY() - first.getY() > 15)
                throw new AssertionError("Action rows must use the original 228x28 entry on a 29 px pitch at GUI 2: " + first.getX() + "," + first.getY() + " " + first.getWidth() + "x" + first.getHeight() + " next " + second.getY());
            press(second);
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-join-window-gui2");
        context.runOnClient(c -> {
            if (!(c.gui.screen() instanceof DiplomacyTargets window)) throw new AssertionError("Join row must open the original target window");
            if (!requests.isEmpty()) throw new AssertionError("Opening the join window sent an action");
            var send = button(window, "실행");
            if (send.active) throw new AssertionError("Send must stay disabled until a war is selected");
            var blocked = button(window, "일본-조선 전쟁");
            if (blocked.active) throw new AssertionError("Unavailable war must not be selectable");
            press(button(window, "중국-조선 전쟁"));
            if (!window.selected().equals("join:war-1") || !button(window, "실행").active) throw new AssertionError("War selection must enable sending");
            window.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
            if (requests.size() != 1 || !requests.getFirst().id().equals("join:war-1") || requests.getFirst().amount() != 0
                    || !requests.getFirst().session().equals(session) || requests.getFirst().revision() != 5)
                throw new AssertionError("Join window must send the selected war through the authoritative action session");
            if (!(c.gui.screen() instanceof DiplomacyCountryScreen)) throw new AssertionError("Sending must return to the diplomacy screen");
        });
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
        context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), "주 통제권 이양")));
        context.waitTicks(3);
        context.runOnClient(c -> press(button((DiplomacyTargets)c.gui.screen(), "평안남도")));
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-state-control-window-gui2");
        context.runOnClient(c -> {
            var window = (DiplomacyTargets)c.gui.screen();
            if (!window.selected().equals("transfer:state-1")) throw new AssertionError("State selection was lost");
            window.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE, 0, 0));
            if (requests.size() != 1 || !(c.gui.screen() instanceof DiplomacyCountryScreen)) throw new AssertionError("Escape must close the state window without sending");
            press(button((DiplomacyCountryScreen)c.gui.screen(), "주 통제권 이양"));
            var reopened = (DiplomacyTargets)c.gui.screen();
            press(button(reopened, "평안남도"));
            press(button(reopened, "실행"));
            if (requests.size() != 2 || !requests.getLast().id().equals("transfer:state-1")) throw new AssertionError("State window must send the selected state");
        });
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
        context.runOnClient(c -> {
            press(button((DiplomacyCountryScreen)c.gui.screen(), "주 통제권 이양"));
            var several = (DiplomacyTargets)c.gui.screen();
            for (String state : List.of("평안남도", "평안북도", "자강도")) press(button(several, state));
            if (!several.selected().equals("transfer:state-1,state-2,state-3")) throw new AssertionError("Each clicked state must join the selection in click order: " + several.selected());
            press(button(several, "평안남도"));
            if (!several.selected().equals("transfer:state-3,state-2")) throw new AssertionError("Deselecting must move the last selected state into the freed place like the source: " + several.selected());
            press(button(several, "평안남도"));
            if (!several.selected().equals("transfer:state-3,state-2,state-1") || !button(several, "실행").active) throw new AssertionError("Reselecting must append the state: " + several.selected());
        });
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-state-control-multi-gui2");
        context.runOnClient(c -> {
            var several = (DiplomacyTargets)c.gui.screen();
            for (String state : List.of("평안남도", "평안북도", "자강도")) press(button(several, state));
            if (!several.selected().isEmpty() || button(several, "실행").active) throw new AssertionError("Deselecting every state must disable sending: " + several.selected());
            press(button(several, "자강도"));
            press(button(several, "평안남도"));
            several.keyPressed(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
            if (requests.size() != 3 || !requests.getLast().id().equals("transfer:state-3,state-1") || requests.getLast().amount() != 0 || requests.getLast().revision() != 5)
                throw new AssertionError("State window must send every selected state in one request: " + requests.getLast());
            if (!(c.gui.screen() instanceof DiplomacyCountryScreen)) throw new AssertionError("Sending must return to the diplomacy screen");
        });
    }
    private static final List<String> LISTED = List.of("선전포고", "전쟁 명분 정당화", "독립 보장", "군사 통행권 요청", "군사 통행권 제안", "정박권 요청",
            "정박권 제공", "공군기지 이용권 요청", "공군기지 이용권 제안", "관계 개선", "주재무관 파견", "불가침조약", "면허 협상", "무기대여 시작",
            "무기대여 요청", "금수 조치 해제", "의용군 파병", "의용군 소환", "원정군", "원정군 귀환", "정당 인기도 증가", "쿠데타 준비",
            "시장 접근권 협상", "해상 봉쇄 실시");
    private static CountryView fixture(String session, long revision) {
        var actions = new ArrayList<CountryView.Action>();
        var ids = List.of("declare", "justify", "guarantee", "access", "offer_access", "docking", "offer_docking", "air_access", "offer_air_access",
                "improve", "attache", "pact", "license", "lend_lease", "request_lend_lease", "stop_embargo", "volunteers", "recall_volunteers",
                "expeditionary", "return_expeditionary", "boost_party", "coup", "market_access", "naval_blockade");
        actions.add(new CountryView.Action("answer_lease:foreign_1", "무기대여 요청 응답", "", true));
        for (int index = 0; index < ids.size(); index++) {
            String id = ids.get(index);
            String detail = id.equals("guarantee") ? "정치력 15\n\n§c같은 이념이 필요하며 중복 보장할 수 없습니다.§r"
                    : id.equals("access") ? "상대 국가가 수락하면 우리 군대가 상대 영토에서 이동할 수 있습니다." : "";
            actions.add(new CountryView.Action(id, LISTED.get(index), detail, id.equals("access") || id.equals("market_access")));
        }
        actions.add(new CountryView.Action("open_logistics", "군수 열기", "", true));
        var reports = Arrays.stream(AgencyIntelDomain.values()).map(d -> new CountryView.Report(d, 0, List.of())).toList();
        return new CountryView("KOR", CountryHud.UNKNOWN, "PRK", "조선민주주의인민공화국", false,
                List.of(new CountryView.Choice("PRK", "조선민주주의인민공화국")), List.of(), List.of(), reports,
                new CountryView.Actions(session, revision, "", actions), List.of());
    }
    private static void source(ClientGameTestContext context) {
        String directory=System.getenv("HOI_DIPLOMACY_ACTION_PREVIEW");
        if(directory==null)directory=System.getenv("HOI_AGENCY_OPERATION_PREVIEW");
        if(directory==null)directory=System.getenv("HOI_COMMANDER_PREVIEW");if(directory==null)return;
        try {
            var view=new CountryPayloads.Response(UUID.randomUUID().toString(),java.nio.file.Files.readString(java.nio.file.Path.of(directory,"kor-diplomacy-PRK.json"))).view();
            if(!view.viewer().equals("KOR")||!view.target().equals("PRK")||view.actions().entries().size()!=25||!view.actions().entries().getLast().id().equals("open_logistics"))throw new AssertionError("Actual KOR to PRK response must retain the source action order in one list");
            DiplomacyVolunteerActionsTest.run(context, view);
            DiplomacyInputTest.run(context, view);
            var spirit=view.diplomacy().stream().filter(e->e.name().equals("자립경제")).findFirst().orElseThrow();
            var access=view.actions().entries().stream().filter(action->action.id().equals("access")).findFirst().orElseThrow();
            if(!access.declined()||access.human()||!access.prediction().contains("기본 거부감")||!access.prediction().contains("의 의견:"))throw new AssertionError("Actual AI receiver rows must carry the source acceptance evaluation");
            for(int[] size:List.of(new int[]{1920,1080},new int[]{2560,1440},new int[]{1280,720})) {
                context.getInput().resizeWindow(size[0],size[1]);context.runOnClient(c->{c.options.guiScale().set(2);dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of(view.viewer(),view.hud()));});
                context.setScreen(()->new DiplomacyCountryScreen(view,a->{}));context.getInput().setCursorPos(size[0]-5,80);context.waitTicks(3);
                if(size[0]==1920)context.takeScreenshot("hoi-diplomacy-source-PRK-1920x1080-gui2");
                var icon=context.computeOnClient(c->{var row=button((DiplomacyCountryScreen)c.gui.screen(),access.name());float s=(row.getWidth()-1)/228f;return new int[]{Math.round(row.getX()+214*s),Math.round(row.getY()+14.5f*s)};});
                context.getInput().setCursorPos(icon[0]*2,icon[1]*2);context.waitTicks(15);context.takeScreenshot("hoi-diplomacy-source-PRK-access-acceptance-"+size[0]+"x"+size[1]+"-gui2");
            }
            var north=new CountryPayloads.Response(UUID.randomUUID().toString(),java.nio.file.Files.readString(java.nio.file.Path.of(directory,"prk-diplomacy-KOR.json"))).view();
            var request=north.actions().entries().stream().filter(action->action.id().equals("access")).findFirst().orElseThrow();
            if(!north.viewer().equals("PRK")||!north.target().equals("KOR")||!request.declined()||request.human()||!request.prediction().contains("중립을 유지할 전략적 이유가 있습니다:§c-110§r"))throw new AssertionError("Actual PRK to KOR access must carry the source strategic line");
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1920,1080},new int[]{1280,720})) {
                context.getInput().resizeWindow(size[0],size[1]);context.runOnClient(c->{c.options.guiScale().set(2);dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of(north.viewer(),north.hud()));});
                context.setScreen(()->new DiplomacyCountryScreen(north,a->{}));context.getInput().setCursorPos(size[0]-5,80);context.waitTicks(3);
                context.takeScreenshot("hoi-diplomacy-source-KOR-"+size[0]+"x"+size[1]+"-gui2");
                var icon=context.computeOnClient(c->{var row=button((DiplomacyCountryScreen)c.gui.screen(),request.name());float s=(row.getWidth()-1)/228f;return new int[]{Math.round(row.getX()+214*s),Math.round(row.getY()+14.5f*s)};});
                context.getInput().setCursorPos(icon[0]*2,icon[1]*2);context.waitTicks(15);context.takeScreenshot("hoi-diplomacy-source-KOR-access-acceptance-"+size[0]+"x"+size[1]+"-gui2");
            }
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})) {
                context.getInput().resizeWindow(size[0],size[1]);context.runOnClient(c->{c.options.guiScale().set(2);dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of(view.viewer(),view.hud()));if(dev.hoi.client.ui.UiAssets.imageHeight(spirit.icon(),30)<=0)throw new AssertionError("Actual self-reliance spirit must resolve to its original image");});
                context.setScreen(()->new DiplomacyCountryScreen(view,a->{}));context.getInput().setCursorPos(size[0]-5,80);context.waitTicks(3);context.takeScreenshot("hoi-diplomacy-source-PRK-"+size[0]+"x"+size[1]+"-gui2");
                context.runOnClient(c->button((DiplomacyCountryScreen)c.gui.screen(),"국가 목록 열기").onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0)));context.waitTicks(3);
                headerFlags(context,context.takeScreenshot("hoi-diplomacy-country-list-"+size[0]+"x"+size[1]+"-gui2"));
                context.runOnClient(c->{var screen=(DiplomacyCountryScreen)c.gui.screen();if(!screen.choosing()||!screen.listed().containsAll(view.countries().stream().filter(row->row.listing()!=null).map(CountryView.Choice::tag).toList()))throw new AssertionError("Country list shows issued countries");if(screen.children().stream().anyMatch(w->w instanceof Button b&&b.getMessage().getString().equals("국가 목록 열기")))throw new AssertionError("The original list mode has no country list button");});context.setScreen(()->new DiplomacyCountryScreen(view,a->{}));context.waitTicks(2);
                context.runOnClient(c->{var screen=(DiplomacyCountryScreen)c.gui.screen();if(screen.children().stream().anyMatch(w->w instanceof Button b&&b.getMessage().getString().contains("다음 외교 행동")))throw new AssertionError("Source list must not insert an extra page action");screen.mouseScrolled(screen.panelWidth()-15,screen.height-70,0,-50);});context.waitTicks(3);
                context.runOnClient(c->{var screen=(DiplomacyCountryScreen)c.gui.screen();var market=view.actions().entries().stream().filter(action -> action.id().equals("naval_blockade")).findFirst().orElseThrow();var control=button(screen,market.name());if(control.getY()<0||control.getBottom()>screen.height||control.active!=market.enabled())throw new AssertionError("Market access must remain reachable with authoritative availability");});
                context.takeScreenshot("hoi-diplomacy-source-market-"+size[0]+"x"+size[1]+"-gui2");
                DiplomacyArtTest.run(context, view, size[0]);
                var requests = new ArrayList<CountryPayloads.Action>();
                context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
                context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), "첩보 장부")));
                for (var domain : AgencyIntelDomain.values()) {
                    context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), domain.label + " 정보")));
                    context.getInput().setCursorPos(size[0] - 2, 80); context.waitTicks(2);
                    context.takeScreenshot("hoi-intel-ledger-" + domain.name().toLowerCase(Locale.ROOT) + "-" + size[0] + "-gui2");
                    if (domain == AgencyIntelDomain.ARMY) {
                        context.runOnClient(c -> {
                            var text = view.report(domain).entries().stream().filter(entry -> entry.name().equals("총 사단 수")).findFirst().orElseThrow().value();
                            var bounds = c.font.prepareText(net.minecraft.network.chat.Component.literal(text).getVisualOrderText(), 0, 0, -1, false, false, 0).bounds();
                            var metrics = Map.of("value", text, "advance", c.font.width(text), "bounds", String.valueOf(bounds), "cellWidth", Math.round(70 * ((DiplomacyCountryScreen)c.gui.screen()).panelWidth() / 550f));
                            try { java.nio.file.Files.writeString(java.nio.file.Path.of("army-value-" + size[0] + ".json"), new com.google.gson.Gson().toJson(metrics)); }
                            catch (java.io.IOException error) { throw new AssertionError(error); }
                        });
                        context.waitTicks(35);
                        context.takeScreenshot("hoi-intel-ledger-army-value-end-" + size[0] + "-gui2");
                    }
                    if (domain == AgencyIntelDomain.CIVILIAN) {
                        if (size[0] == 1280) {
                            context.waitTicks(30);
                            context.takeScreenshot("hoi-intel-ledger-civilian-values-end-1280-gui2");
                        }
                        context.runOnClient(c -> {
                            var screen = (DiplomacyCountryScreen)c.gui.screen();
                            for (var entry : view.report(domain).entries()) {
                                if (entry.name().startsWith("period_")) continue;
                                if (screen.children().stream().noneMatch(child -> child instanceof dev.hoi.client.ui.UiHoverRegion region && region.getMessage().getString().equals(entry.name()))) throw new AssertionError("Issued civilian field is missing: " + entry.name());
                            }
                            screen.mouseScrolled(30, screen.height - 90, 0, -100);
                            var period = button(screen, "3년");
                            if (!period.visible || period.getY() < 0 || period.getBottom() > screen.height - 33) throw new AssertionError("Civilian graph period is unreachable");
                            press(period);
                            if (size[0] == 1280) {
                                var oil = screen.children().stream().filter(child -> child instanceof dev.hoi.client.ui.UiHoverRegion region && dev.hoi.client.ui.tooltip.TooltipKeywordIcons.plain(region.getMessage().getString()).equals("석유")).map(dev.hoi.client.ui.UiHoverRegion.class::cast).findFirst().orElseThrow();
                                int oldY = oil.getY(), x = Math.round(screen.panelWidth() * 532f / 550) + 4;
                                int y = screen.height - 50, targetY = DiplomacyHeader.tabs(dev.hoi.client.ui.hud.HudMenuBar.height(screen.width)) + 67;
                                var right = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0));
                                screen.mouseClicked(right, false);
                                screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x, targetY, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0)), 0, targetY - y);
                                screen.mouseReleased(right);
                                if (oil.getY() != oldY) throw new AssertionError("Right drag moved the civilian ledger");
                                var left = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                                screen.mouseClicked(left, false);
                                screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x, targetY, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), 0, targetY - y);
                                screen.mouseReleased(left);
                                if (!oil.visible || oil.getY() <= oldY) throw new AssertionError("Civilian scrollbar drag did not restore the resource row");
                                screen.mouseScrolled(30, screen.height - 90, 0, -100);
                            }
                            for (var section : view.report(domain).sections()) {
                                if (!section.id().startsWith("graph_")) continue;
                                var graph = button(screen, section.id());
                                var click = new net.minecraft.client.input.MouseButtonEvent(graph.getX() + 5, graph.getY() + 5, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                                screen.mouseClicked(click, false); screen.mouseReleased(click);
                                if (!screen.ledgerDetailAt(graph.getX() + 5, graph.getY() + 5).equals(section.tooltip())) throw new AssertionError("Civilian graph selection lost its issued tooltip: " + section.id());
                            }
                            press(button(screen, "graph_industry"));
                        });
                        context.getInput().setCursorPos(size[0] - 2, 80); context.waitTicks(3);
                        context.takeScreenshot("hoi-intel-ledger-civilian-bottom-" + size[0] + "-gui2");
                    }
                    if (domain == AgencyIntelDomain.ARMY && !view.report(domain).sections().isEmpty()) {
                        context.runOnClient(client -> {
                            var screen = (DiplomacyCountryScreen)client.gui.screen();
                            var tab = button(screen, "비축량");
                            var event = new net.minecraft.client.input.MouseButtonEvent(tab.getX() + 5, tab.getY() + 5, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                            screen.mouseClicked(event, false); screen.mouseReleased(event);
                            String expected = view.report(domain).sections().stream().filter(section -> section.id().equals("stockpiles")).findFirst().orElseThrow().tooltip();
                            if (!screen.ledgerDetailAt(tab.getX() + 5, tab.getY() + 5).equals(expected)) throw new AssertionError("Stockpile tab did not retain issued section tooltip");
                            if (screen.ledgerDetailAt(tab.getX() + 5, tab.getBottom() + 15).equals(expected)) throw new AssertionError("The stockpile list area must not repeat the tab tooltip");
                        });
                        context.getInput().setCursorPos(size[0] - 2, 80); context.waitTicks(2);
                        context.takeScreenshot("hoi-intel-ledger-stockpiles-" + size[0] + "-gui2");
                    }
                    if (view.report(domain).sections().stream().anyMatch(section -> section.id().equals("ideas"))) {
                        context.runOnClient(c -> ((DiplomacyCountryScreen)c.gui.screen()).mouseScrolled(5, c.gui.screen().height - 90, 0, -100));
                        context.getInput().setCursorPos(size[0] - 2, 80); context.waitTicks(2);
                        context.takeScreenshot("hoi-intel-ledger-" + domain.name().toLowerCase(Locale.ROOT) + "-footer-" + size[0] + "-gui2");
                        var ideaPoint = context.computeOnClient(c -> {
                            var screen = (DiplomacyCountryScreen)c.gui.screen();
                            float scale = screen.panelWidth() / 550f;
                            int x = Math.round(45 * scale), y = screen.height - 33 - Math.round((domain == AgencyIntelDomain.CIVILIAN ? 115 : 155) * scale);
                            var section = view.report(domain).sections().stream().filter(s -> s.id().equals("ideas")).findFirst().orElseThrow();
                            if (!screen.ledgerDetailAt(x, y).equals(section.rows().getFirst().detail()) || !screen.ledgerDetailAt(x, y).startsWith("§H" + section.rows().getFirst().name() + "§!")) throw new AssertionError("Advisor tooltip lost its original name and effects: " + screen.ledgerDetailAt(x, y));
                            return new int[]{x, y};
                        });
                        context.getInput().setCursorPos(ideaPoint[0] * 2, ideaPoint[1] * 2); context.waitTicks(15);
                        context.takeScreenshot("hoi-intel-ledger-" + domain.name().toLowerCase(Locale.ROOT) + "-idea-tooltip-" + size[0] + "-gui2");
                        if (domain == AgencyIntelDomain.CIVILIAN) {
                            context.runOnClient(c -> {
                                var screen = (DiplomacyCountryScreen)c.gui.screen();
                                screen.mouseScrolled(ideaPoint[0], ideaPoint[1], 0, -100);
                                float scale = screen.panelWidth() / 550f;
                                var section = view.report(domain).sections().stream().filter(s -> s.id().equals("ideas")).findFirst().orElseThrow();
                                if (!screen.ledgerDetailAt(Math.round(480 * scale), ideaPoint[1]).contains(section.rows().getLast().name())) throw new AssertionError("Final civilian advisor is unreachable");
                            });
                            context.getInput().setCursorPos(size[0] - 2, 80); context.waitTicks(2);
                            context.takeScreenshot("hoi-intel-ledger-civilian-ideas-end-" + size[0] + "-gui2");
                        } else {
                            var doctrinePoint = context.computeOnClient(c -> {
                                var screen = (DiplomacyCountryScreen)c.gui.screen();
                                float scale = screen.panelWidth() / 550f;
                                int x = Math.round(460 * scale), y = screen.height - 33 - Math.round(120 * scale);
                                var section = view.report(domain).sections().stream().filter(s -> s.id().equals("doctrine")).findFirst().orElseThrow();
                                if (!screen.ledgerDetailAt(x, y).equals(section.tooltip())) throw new AssertionError("Doctrine tooltip changed source wording or thresholds");
                                if (c.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/" + section.rows().getFirst().icon() + ".png")).isEmpty()) throw new AssertionError("Missing original doctrine folder icon");
                                return new int[]{x, y};
                            });
                            context.getInput().setCursorPos(doctrinePoint[0] * 2, doctrinePoint[1] * 2); context.waitTicks(15);
                            context.takeScreenshot("hoi-intel-ledger-" + domain.name().toLowerCase(Locale.ROOT) + "-doctrine-tooltip-" + size[0] + "-gui2");
                            String folder = switch (domain) { case NAVY -> "naval"; case AIR -> "air"; default -> "land"; };
                            context.runOnClient(c -> {
                                var screen = (DiplomacyCountryScreen)c.gui.screen();
                                var section = view.report(domain).sections().stream().filter(s -> s.id().equals("doctrine")).findFirst().orElseThrow();
                                if (!section.rows().getFirst().icon().equals("doctrine/gfx_" + folder + "_doctrine_folder_icon")) throw new AssertionError("Ledger doctrine button must use its own doctrine folder art: " + section.rows().getFirst().icon());
                                if (section.state().equals("shown") != section.tooltip().contains("하여 교리 정보 보기")) throw new AssertionError("Doctrine tooltip click line follows the intel threshold");
                                screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(doctrinePoint[0], doctrinePoint[1], new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                                if (section.state().equals("shown") == (c.gui.screen() == screen)) throw new AssertionError("Doctrine button opens the target doctrine only with enough intel");
                            });
                            var tree = com.google.gson.JsonParser.parseString(new com.google.gson.Gson().toJson(view)).getAsJsonObject();
                            for (var report : tree.getAsJsonArray("reports")) if (report.getAsJsonObject().get("domain").getAsString().equals(domain.name()))
                                for (var section : report.getAsJsonObject().getAsJsonArray("sections")) if (section.getAsJsonObject().get("id").getAsString().equals("doctrine")) section.getAsJsonObject().addProperty("state", "shown");
                            var shown = new CountryPayloads.Response(UUID.randomUUID().toString(), tree.toString()).view();
                            context.setScreen(() -> new DiplomacyCountryScreen(shown, requests::add));
                            context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), "첩보 장부")));
                            context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), domain.label + " 정보")));
                            context.runOnClient(c -> ((DiplomacyCountryScreen)c.gui.screen()).mouseScrolled(5, c.gui.screen().height - 90, 0, -100));
                            context.runOnClient(c -> {
                                c.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(doctrinePoint[0], doctrinePoint[1], new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                                if (!(c.gui.screen() instanceof dev.hoi.client.screen.doctrine.DoctrineScreen doctrine) || !doctrine.target().equals(shown.target()) || !doctrine.folder().equals(folder))
                                    throw new AssertionError("Shown ledger doctrine opens the target's " + folder + " doctrine: " + c.gui.screen());
                            });
                            context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
                            context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), "첩보 장부")));
                            context.runOnClient(c -> press(button((DiplomacyCountryScreen)c.gui.screen(), domain.label + " 정보")));
                            context.runOnClient(c -> ((DiplomacyCountryScreen)c.gui.screen()).mouseScrolled(5, c.gui.screen().height - 90, 0, -100));
                        }
                    }
                    var point = context.computeOnClient(c -> {
                        var tab = button((DiplomacyCountryScreen)c.gui.screen(), domain.label + " 정보");
                        return new int[]{tab.getX() + tab.getWidth() / 2, tab.getY() + tab.getHeight() / 2};
                    });
                    context.getInput().setCursorPos(point[0] * 2, point[1] * 2); context.waitTicks(15);
                    context.takeScreenshot("hoi-intel-ledger-" + domain.name().toLowerCase(Locale.ROOT) + "-report-tooltip-" + size[0] + "-gui2");
                    var research = view.report(domain).entries().stream().filter(entry -> entry.detail().contains("계통도")).findFirst().orElse(null);
                    if (research != null) {
                        var at = context.computeOnClient(c -> {
                            var screen = (DiplomacyCountryScreen)c.gui.screen();
                            var hover = screen.children().stream().filter(child -> child instanceof dev.hoi.client.ui.UiHoverRegion widget
                                && widget.getMessage().getString().equals(research.name())).map(dev.hoi.client.ui.UiHoverRegion.class::cast).findFirst().orElseThrow();
                            int x = hover.getX() + hover.getWidth() / 2, y = hover.getY() + hover.getHeight() / 2;
                            if (!screen.ledgerDetailAt(x, y).equals(research.detail())) throw new AssertionError("Research tooltip changed authoritative wording or line breaks");
                            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT, 0)), false);
                            return new int[]{x, y};
                        });
                        context.getInput().setCursorPos(at[0] * 2, at[1] * 2); context.waitTicks(15);
                        context.takeScreenshot("hoi-intel-ledger-" + domain.name().toLowerCase(Locale.ROOT) + "-research-tooltip-" + size[0] + "-gui2");
                    }
                }
                if (!requests.isEmpty()) throw new AssertionError("Intel ledger inspection must not send diplomatic actions");
            }
            var knownPath=java.nio.file.Path.of(directory,"kor-diplomacy-JAP.json");
            if(java.nio.file.Files.exists(knownPath)) {
                var known=new CountryPayloads.Response(UUID.randomUUID().toString(),java.nio.file.Files.readString(knownPath)).view();
                context.getInput().resizeWindow(2560,1440);
                context.runOnClient(c->{c.options.guiScale().set(2);dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of(known.viewer(),known.hud()));});
                context.setScreen(()->new DiplomacyCountryScreen(known,a->{}));
                context.runOnClient(c->press(button((DiplomacyCountryScreen)c.gui.screen(),"첩보 장부")));
                for(var domain:AgencyIntelDomain.values()) {
                    context.runOnClient(c->press(button((DiplomacyCountryScreen)c.gui.screen(),domain.label+" 정보")));
                    context.getInput().setCursorPos(2558,80);context.waitTicks(2);
                    context.takeScreenshot("hoi-intel-ledger-known-"+domain.name().toLowerCase(Locale.ROOT)+"-2560-gui2");
                    var research=known.report(domain).entries().stream().filter(entry->entry.detail().contains("계통도")).findFirst().orElseThrow();
                    if(!research.value().contains("/"))throw new AssertionError("A known country shows its research count: "+research.value());
                    context.runOnClient(c->((DiplomacyCountryScreen)c.gui.screen()).mouseScrolled(5,c.gui.screen().height-90,0,-100));context.waitTicks(2);
                    var at=context.computeOnClient(c->{
                        var screen=(DiplomacyCountryScreen)c.gui.screen();
                        var hover=screen.children().stream().filter(child->child instanceof dev.hoi.client.ui.UiHoverRegion widget&&widget.getMessage().getString().equals(research.name())).map(dev.hoi.client.ui.UiHoverRegion.class::cast).findFirst().orElseThrow();
                        int x=hover.getX()+hover.getWidth()/2,y=hover.getY()+hover.getHeight()/2;
                        if(!screen.ledgerDetailAt(x,y).equals(research.detail()))throw new AssertionError("Known research tooltip keeps the server wording");
                        if(!colors(c.font,research.detail()).contains(dev.hoi.client.ui.tooltip.Tooltips.GOLD)||!colors(c.font,known.report(domain).tooltip()).contains(dev.hoi.client.ui.tooltip.Tooltips.GOLD))throw new AssertionError("Ledger tooltips keep the original highlight colour");
                        var wide=dev.hoi.client.ui.tooltip.Tooltips.sourceLines(c.font,research.detail(),dev.hoi.client.ui.tooltip.Tooltips.wideWidth(screen.width)+24);
                        if(wide.stream().anyMatch(line->c.font.width(line)>dev.hoi.client.ui.tooltip.Tooltips.wideWidth(screen.width)))throw new AssertionError("Ledger research tooltips stay inside the common width: "+wide.size());
                        var unknown=view.report(domain).entries().stream().filter(entry->entry.detail().contains("계통도")).findFirst().orElseThrow();
                        if(unknown.detail().contains("§R")&&!colors(c.font,unknown.detail()).contains(dev.hoi.client.ui.tooltip.Tooltips.BAD))throw new AssertionError("Ledger tooltips keep the original red warning colour");
                        return new int[]{x,y};
                    });
                    context.getInput().setCursorPos(at[0]*2,at[1]*2);context.waitTicks(15);
                    context.takeScreenshot("hoi-intel-ledger-known-"+domain.name().toLowerCase(Locale.ROOT)+"-research-tooltip-2560-gui2");
                }
            }
        }catch(java.io.IOException error){throw new AssertionError("Actual KOR to PRK fixture unavailable",error);}
    }
    private static void leased(ClientGameTestContext context) {
        String directory = System.getenv("HOI_LEASE_REQUEST_FIELDS");
        if (directory == null) return;
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(c -> c.options.guiScale().set(2));
        for (String pair : List.of("kor-diplomacy-JAP", "jap-diplomacy-KOR")) {
            var drawn = new ArrayList<List<String>>();
            for (String stage : List.of("at-war", "lend-leased")) {
                var view = read(directory, pair + "-" + stage);
                context.runOnClient(c -> dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of(view.viewer(), view.hud())));
                context.getInput().setCursorPos(2555, 80);
                context.setScreen(() -> new DiplomacyCountryScreen(view, a -> {}));
                context.waitTicks(3);
                context.takeScreenshot("hoi-diplomacy-" + pair + "-" + stage + "-gui2");
                var seen = new ArrayList<>(rows(context, view));
                context.runOnClient(c -> { var screen = (DiplomacyCountryScreen)c.gui.screen(); screen.mouseScrolled(screen.panelWidth() - 15, screen.height - 70, 0, -50); });
                context.waitTicks(3);
                context.takeScreenshot("hoi-diplomacy-" + pair + "-" + stage + "-end-gui2");
                seen.addAll(rows(context, view));
                drawn.add(seen);
            }
            var restored = drawn.getLast().stream().map(row -> row.replace("제공받는 무기대여 변경", "무기대여 요청").replace("무기대여 변경", "무기대여 시작")).toList();
            if (drawn.getFirst().isEmpty() || !drawn.getFirst().equals(restored) || drawn.getFirst().equals(drawn.getLast()))
                throw new AssertionError("Lend-lease must keep one row per action and switch only its row to the original existing-contract title for " + pair + ":\n" + drawn.getFirst() + "\n" + drawn.getLast());
        }
    }
    private static CountryView read(String directory, String name) {
        try { return new CountryPayloads.Response(UUID.randomUUID().toString(), java.nio.file.Files.readString(java.nio.file.Path.of(directory, name + ".json"))).view(); }
        catch (java.io.IOException error) { throw new AssertionError("Actual lend-lease diplomacy fixture unavailable: " + name, error); }
    }
    private static List<String> rows(ClientGameTestContext context, CountryView view) {
        var names = view.actions().entries().stream().map(CountryView.Action::name).collect(java.util.stream.Collectors.toSet());
        return context.computeOnClient(c -> c.gui.screen().children().stream().filter(w -> w instanceof Button b && names.contains(b.getMessage().getString()))
                .map(w -> (Button)w).map(b -> b.getMessage().getString() + "@" + b.getX() + "," + b.getY() + "," + b.getWidth() + "x" + b.getHeight()).toList());
    }
    private static Set<Integer> colors(net.minecraft.client.gui.Font font, String text) {
        var result = new HashSet<Integer>();
        for (var line : dev.hoi.client.ui.tooltip.Tooltips.sourceLines(font, text, 400)) line.accept((index, style, code) -> { if (style.getColor() != null) result.add(style.getColor().getValue()); return true; });
        return result;
    }
    private static void headerFlags(ClientGameTestContext context, java.nio.file.Path photo) {
        var place = context.computeOnClient(client -> { var screen = (DiplomacyCountryScreen)client.gui.screen(); return new float[]{screen.panelWidth() / 550f * 2, screen.list().headerTop() * 2}; });
        try {
            var image = javax.imageio.ImageIO.read(photo.toFile());
            for (int left : new int[]{251, 313}) {
                var flag = new IntSummaryStatistics(); var arrow = new IntSummaryStatistics();
                for (int y = Math.round(place[1]); y < place[1] + 33 * place[0]; y++) for (int x = Math.round(left * place[0]); x < (left + 40) * place[0]; x++) {
                    int color = image.getRGB(x, y), red = color >> 16 & 255, green = color >> 8 & 255, blue = color & 255;
                    if (x < (left + 20) * place[0]) { if (Math.min(red, Math.min(green, blue)) >= 100) flag.accept(y); }
                    else if (x >= (left + 23) * place[0] && green - red >= 12) arrow.accept(y);
                }
                if (flag.getCount() == 0 || arrow.getCount() == 0 || Math.abs(flag.getMin() + flag.getMax() - arrow.getMin() - arrow.getMax()) > 2)
                    throw new AssertionError("Country list header flags and arrows must share one middle line: " + flag + " " + arrow);
            }
        } catch (java.io.IOException failure) { throw new java.io.UncheckedIOException(failure); }
    }
    private static Button button(net.minecraft.client.gui.screens.Screen screen, String name) {
        return (Button)screen.children().stream().filter(w -> w instanceof Button b && b.getMessage().getString().equals(name)).findFirst().orElseThrow();
    }
    private static void press(Button button) { button.onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0)); }
}
