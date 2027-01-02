package dev.hoi.client.screen.diplomacy;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.protocol.country.CountryPayloads;
import dev.hoi.protocol.country.CountryView;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import static com.mojang.blaze3d.platform.InputConstants.*;

final class DiplomacyVolunteerRecallTest {
    private static final List<String> IDS = List.of("volunteers", "recall_volunteers");
    private DiplomacyVolunteerRecallTest() {}
    static void run(ClientGameTestContext context) {
        for (int width : List.of(2560, 1920, 1280)) {
            context.getInput().resizeWindow(width, width * 9 / 16);
            context.runOnClient(client -> {
                client.options.guiScale().set(2);
                ClientCampaignHud.accept(HudPayloads.State.of("KOR", DiplomacySourceViews.hud()));
            });
            for (String state : List.of("none", "waiting", "recall")) rows(context, state, width);
            for (String state : List.of("recall", "blocked")) window(context, state, width);
            messages(context, width);
        }
        context.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.HIDDEN));
        context.setScreen(() -> null);
    }
    private static void rows(ClientGameTestContext context, String state, int width) {
        var view = DiplomacySourceViews.load("country-" + state);
        var enabled = IDS.stream().filter(id -> action(view, id).enabled()).toList();
        check(enabled.equals(state.equals("recall") ? IDS : List.of("volunteers")), "The server offers the wrong rows: " + state + " " + enabled);
        open(context, view, new ArrayList<>());
        for (String id : IDS) {
            var action = action(view, id);
            var point = context.computeOnClient(client -> {
                var button = button(client.gui.screen(), action.name());
                check(button.active == action.enabled(), "The row must follow the server: " + state + " " + id);
                return new int[]{button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2};
            });
            context.getInput().setCursorPos(point[0] * 2, point[1] * 2);
            context.waitTicks(25);
            context.takeScreenshot("hoi-diplomacy-volunteer-row-" + state + "-" + id + "-" + width + "-gui2");
        }
    }
    private static void window(ClientGameTestContext context, String state, int width) {
        var view = DiplomacySourceViews.load("country-" + state);
        String name = action(view, "recall_volunteers").name();
        var requests = new ArrayList<CountryPayloads.Action>();
        open(context, view, requests);
        context.runOnClient(client -> click(client.gui.screen(), button(client.gui.screen(), name), MOUSE_BUTTON_LEFT));
        context.getInput().setCursorPos(width - 5, width * 9 / 32);
        context.waitTicks(3);
        context.takeScreenshot("hoi-diplomacy-recall-" + state + "-" + width + "-gui2");
        context.runOnClient(client -> {
            var window = (DiplomacyVolunteerRecall)client.gui.screen();
            var back = button(window, "뒤로가기");
            var send = button(window, "실행");
            int left = window.x(0), top = window.y(0);
            var lines = window.description();
            check(DiplomacyConfirmation.lineTops(UiNativeFont.HOI_18MBS.font(), lines, 81)[lines.size()] <= 81, "The text must end above the buttons: " + lines.size());
            check(back.getX() == window.x(70) && send.getX() == window.x(350) && back.getY() == window.y(255) && send.getY() == window.y(255) && back.active && send.active, "Both buttons must keep their original places");
            if (width > 1280) check(left == (window.width - window.s(527)) / 2 && top == window.height / 2 - window.s(306), "The window must open at its original place: " + left + "," + top);
            check(!window.allowsMovement() && window.parent.view().equals(view), "The window must keep the country screen behind it unchanged");
            click(window, send, MOUSE_BUTTON_RIGHT);
            drag(window, MOUSE_BUTTON_RIGHT, 30, 20);
            check(client.gui.screen() == window && requests.isEmpty() && window.x(0) == left && window.y(0) == top, "The right button must do nothing");
            drag(window, MOUSE_BUTTON_LEFT, 30, 20);
            check(window.x(0) == left + 30 && window.y(0) == top + 20 && button(window, "실행").getX() == send.getX() + 30 && button(window, "실행").getY() == send.getY() + 20, "Dragging the title must move the whole window");
        });
        context.waitTicks(2);
        context.takeScreenshot("hoi-diplomacy-recall-" + state + "-moved-" + width + "-gui2");
        context.runOnClient(client -> {
            var window = (DiplomacyVolunteerRecall)client.gui.screen();
            drag(window, MOUSE_BUTTON_LEFT, -5000, -5000);
            check(window.x(0) == 4 && window.y(0) == HudMenuBar.height(window.width) + 4, "The window must stay on the screen: " + window.x(0) + "," + window.y(0));
            click(window, button(window, "뒤로가기"), MOUSE_BUTTON_LEFT);
            var country = (DiplomacyCountryScreen)client.gui.screen();
            check(country == window.parent && requests.isEmpty(), "Going back must not send anything");
            click(country, button(country, name), MOUSE_BUTTON_LEFT);
            client.gui.screen().keyPressed(new KeyEvent(KEY_ESCAPE, 0, 0));
            check(client.gui.screen() == country && requests.isEmpty(), "Escape must not send anything");
            click(country, button(country, name), MOUSE_BUTTON_LEFT);
            var again = client.gui.screen();
            again.keyPressed(new KeyEvent(KEY_RETURN, 0, 0));
            again.keyPressed(new KeyEvent(KEY_RETURN, 0, 0));
            check(client.gui.screen() == country && requests.size() == 1 && requests.getFirst().id().equals("recall_volunteers") && requests.getFirst().revision() == view.actions().revision(), "Enter must recall once: " + requests);
        });
    }
    private static void messages(ClientGameTestContext context, int width) {
        var recipient = DiplomacySourceViews.load("country-recipient");
        for (String name : List.of("request", "accepted", "declined", "arrived", "reinforced", "returned")) {
            var view = DiplomacySourceViews.window("message-" + name);
            context.setScreen(MapCursor::new);
            context.runOnClient(client -> {
                ClientCampaignHud.accept(List.of("request", "reinforced").contains(name) ? HudPayloads.State.of(recipient.viewer(), recipient.hud()) : HudPayloads.State.of("KOR", DiplomacySourceViews.hud()));
                DialogCoordinator.receive(DialogPayloads.Show.of(view, true));
            });
            context.getInput().setCursorPos(5, width * 9 / 32);
            context.waitTicks(3);
            context.takeScreenshot("hoi-diplomacy-volunteer-message-" + name + "-" + width + "-gui2");
            context.runOnClient(client -> DialogCoordinator.reset());
        }
    }
    private static void open(ClientGameTestContext context, CountryView view, List<CountryPayloads.Action> requests) {
        context.setScreen(() -> new DiplomacyCountryScreen(view, requests::add));
        context.waitTicks(3);
        context.runOnClient(client -> {
            var screen = (DiplomacyCountryScreen)client.gui.screen();
            var names = IDS.stream().map(id -> action(view, id).name()).toList();
            for (int step = 0; step < 40 && !names.stream().allMatch(name -> screen.children().stream().anyMatch(child -> child instanceof Button button && button.getMessage().getString().equals(name))); step++)
                screen.mouseScrolled(screen.panelWidth() - 15, screen.height - 70, 0, -1);
        });
    }
    private static CountryView.Action action(CountryView view, String id) { return view.actions().entries().stream().filter(action -> action.id().equals(id)).findFirst().orElseThrow(); }
    private static Button button(Screen screen, String name) {
        return screen.children().stream().filter(child -> child instanceof Button button && button.getMessage().getString().equals(name)).map(Button.class::cast).findFirst()
                .orElseThrow(() -> new AssertionError("Missing button " + name));
    }
    private static void click(Screen screen, Button button, int mouse) {
        var event = event(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0, mouse);
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static void drag(DiplomacyConfirmation window, int mouse, int dx, int dy) {
        double x = window.x(100), y = window.y(30);
        window.mouseClicked(event(x, y, mouse), false);
        window.mouseDragged(event(x + dx, y + dy, mouse), dx, dy);
        window.mouseReleased(event(x + dx, y + dy, mouse));
    }
    private static MouseButtonEvent event(double x, double y, int mouse) { return new MouseButtonEvent(x, y, new MouseButtonInfo(mouse, 0)); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
