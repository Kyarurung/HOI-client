package dev.hoi.client.screen.decision;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPanelView;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class DecisionPanelWindowsTest {
    private static final Gson JSON = new Gson();
    private static final String PARTY = "KOR_plp_party_decision_gui", FOCUS = "KOR_plp_focus_GUI", SELECT = "KOR_plp_select_popup_window";
    private final ClientGameTestContext context;
    private final CountryHud hud;
    private final JsonObject party;
    private final Map<String, List<DecisionPanelView>> states;
    private final List<DecisionPayloads.Request> requests = new ArrayList<>();
    private String session;
    private long revision;
    private DecisionPanelWindowsTest(ClientGameTestContext context, CountryHud hud) throws IOException {
        this.context = context;
        this.hud = hud;
        Path directory = Path.of(System.getenv("HOI_DECISION_PREVIEW"));
        party = read(directory.resolve("decision-kor-panels.json")).getAsJsonArray("panels").asList().stream().map(value -> value.getAsJsonObject())
                .filter(panel -> panel.get("id").getAsString().equals(PARTY)).findFirst().orElseThrow();
        states = new LinkedHashMap<>();
        for (var value : read(directory.resolve("decision-windows.json")).getAsJsonArray("states")) {
            var state = value.getAsJsonObject();
            states.put(state.get("id").getAsString(), state.getAsJsonArray("windows").asList().stream().map(window -> JSON.fromJson(window, DecisionPanelView.class)).toList());
        }
        require(List.copyOf(states.keySet()).equals(List.of("focus-active", "lead", "focus-ready", "select", "clear")), "Source window states changed: " + states.keySet());
    }
    public static void run(ClientGameTestContext context, CountryHud hud) {
        var original = context.computeOnClient(client -> new int[]{client.options.guiScale().get(), client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight()});
        try {
            var test = new DecisionPanelWindowsTest(context, hud);
            for (int[] size : List.of(new int[]{1920, 1080}, new int[]{2560, 1440})) {
                context.getInput().resizeWindow(size[0], size[1]);
                context.runOnClient(client -> client.options.guiScale().set(2));
                context.waitTicks(3);
                test.photos(size);
                test.scrolling(size);
                test.answers();
                test.moving(size);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(client -> client.options.guiScale().set(original[0]));
            context.getInput().resizeWindow(original[1], original[2]);
            context.waitTicks(3);
        }
    }
    private void photos(int[] size) {
        for (String state : states.keySet()) {
            open(state);
            var windows = windows();
            require(windows.stream().map(DecisionPanelWindows.Window::id).toList().equals(states.get(state).stream().map(DecisionPanelView::scriptedGui).toList()), "Every open source window must be drawn: " + state);
            for (var window : windows) {
                require(window.x() >= 0 && window.y() >= 0 && window.x() + window.width() <= size[0] / 2 && window.y() + window.height() <= size[1] / 2, "Window leaves the screen: " + window.id());
                for (var hit : window.hits()) require(hit.x() >= window.x() - 1 && hit.x() + hit.width() <= window.x() + window.width() + 1, "Window control leaves its window: " + hit.id());
            }
            if (windows.getFirst().id().equals(FOCUS)) require(List.of(275, 50, 429, 358).equals(List.of(windows.getFirst().x(), windows.getFirst().y(), windows.getFirst().width(), windows.getFirst().height())),
                    "The focus window must keep its source corner and size: " + windows.getFirst());
            var path = photo(state, size);
            if (state.equals("focus-active")) require(ink(path, 575, 228, 760, 238) > 20, "The third condition line must be drawn to its bottom");
        }
        open("focus-active");
        move(control(FOCUS, "plp_focus_close"));
        photo("close-hover", size);
        var closed = control(FOCUS, "plp_focus_select_button@0");
        require(!closed.enabled(), "The active agenda cannot be selected again");
        move(closed);
        photo("disabled-hover", size);
        press(InputConstants.MOUSE_BUTTON_LEFT);
        require(requests.isEmpty() && windows().size() == 1, "A disabled source button must do nothing");
    }
    private void scrolling(int[] size) {
        open("focus-ready");
        int list = context.computeOnClient(client -> ((DecisionScreen)client.gui.screen()).scrollOffset());
        var window = windows().getFirst();
        int first = control(FOCUS, "plp_focus_select_button@1").y();
        cursor(window.x() + window.width() / 2, window.y() + window.height() / 2);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        require(control(FOCUS, "plp_focus_select_button@1").y() == first - 40, "The wheel must move the agenda rows");
        var bar = window.bar();
        cursor(bar.x() + 4, bar.top() + 14);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        cursor(bar.x() + 4, bar.bottom() + 60);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        var last = windows().getFirst().hits().stream().filter(hit -> hit.button().startsWith("plp_focus_select_button@")).reduce((before, after) -> after).orElseThrow();
        require(last.button().equals("plp_focus_select_button@9") && last.y() + last.height() <= bar.bottom(), "The bar must reach the last agenda row: " + last);
        photo("rows-end", size);
        cursor(bar.x() + 4, bar.top() + 3);
        press(InputConstants.MOUSE_BUTTON_LEFT);
        require(context.computeOnClient(client -> ((DecisionScreen)client.gui.screen()).scrollOffset()) == list, "Window scrolling must not move the decision list behind it");
        require(requests.isEmpty(), "Scrolling must not issue requests");
    }
    private void answers() {
        open("focus-ready");
        click(control(FOCUS, "plp_focus_select_button@1"));
        sent(FOCUS + "/plp_focus_select_button@1");
        click(control(FOCUS, "plp_focus_select_button@0"));
        require(requests.isEmpty(), "A pending window click must not repeat before the server answers");
        answer("select");
        require(windows().size() == 2, "The answer must open the confirmation above the agenda window");
        var popup = windows().getLast();
        cursor(popup.x() + popup.width() / 2, popup.y() + 12);
        context.getInput().scroll(-1);
        context.waitTicks(2);
        key(InputConstants.KEY_ESCAPE);
        sent(SELECT + "/decline_button");
        answer("focus-ready");
        require(windows().size() == 1, "Declining must close only the confirmation");
        key(InputConstants.KEY_RETURN);
        require(requests.isEmpty(), "Enter belongs only to windows whose source names it");
        answer("select");
        key(InputConstants.KEY_RETURN);
        sent(SELECT + "/accept_button");
        answer("focus-ready");
        click(control(FOCUS, "plp_focus_close"));
        sent(FOCUS + "/plp_focus_close");
    }
    private void moving(int[] size) {
        open("focus-ready");
        var before = windows().getFirst();
        drag(before.x() + 60, before.y() + 8, -120, 30);
        var after = windows().getFirst();
        require(after.x() == before.x() - 120 && after.y() == before.y() + 30, "Dragging the frame must move the window: " + before + " -> " + after);
        drag(after.x() + 60, after.y() + 8, -600, -600);
        var corner = windows().getFirst();
        require(corner.x() == 0 && corner.y() > 0 && corner.y() < after.y(), "A window must stay below the menu bar and inside the screen: " + corner);
        boolean folded = context.computeOnClient(client -> ((DecisionScreen)client.gui.screen()).collapsed(party.getAsJsonObject("category").get("id").getAsString()));
        cursor(60, corner.y() + 20);
        press(InputConstants.MOUSE_BUTTON_LEFT);
        press(InputConstants.MOUSE_BUTTON_RIGHT);
        require(requests.isEmpty() && folded == context.computeOnClient(client -> ((DecisionScreen)client.gui.screen()).collapsed(party.getAsJsonObject("category").get("id").getAsString())),
                "Clicks on a window must not reach the list behind it");
        photo("moved", size);
    }
    private void open(String state) {
        requests.clear();
        session = UUID.randomUUID().toString();
        revision = 1;
        var view = view(state);
        context.setScreen(() -> new DecisionScreen(view, requests::add));
        cursor(2, 2);
        context.waitTicks(3);
    }
    private void answer(String state) {
        revision++;
        var view = view(state);
        context.runOnClient(client -> {
            var screen = (DecisionScreen)client.gui.screen();
            screen.update(DecisionPayloads.Response.of(screen.token(), view));
        });
        cursor(2, 2);
        context.waitTicks(2);
    }
    private DecisionPayloads.View view(String state) {
        var source = party.getAsJsonObject("category");
        var category = new DecisionPayloads.Category(source.get("id").getAsString(), source.get("name").getAsString(), source.get("description").getAsString(),
                source.get("icon").getAsString(), source.get("picture").getAsString(), PARTY, true, JSON.fromJson(party.get("panel"), DecisionPanelView.class));
        return new DecisionPayloads.View("KOR", session, revision, "", 0, 0, hud, List.of(), List.of(category), 1, states.get(state));
    }
    private List<DecisionPanelWindows.Window> windows() {
        return context.computeOnClient(client -> {
            try {
                var field = DecisionScreen.class.getDeclaredField("windows");
                field.setAccessible(true);
                return ((DecisionPanelWindows)field.get(client.gui.screen())).windows();
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("Missing decision windows", error);
            }
        });
    }
    private DecisionPanel.Hit control(String gui, String button) {
        Predicate<DecisionPanel.Hit> named = hit -> hit.button().equals(button);
        return windows().stream().filter(window -> window.id().equals(gui)).flatMap(window -> window.hits().stream()).filter(named).findFirst()
                .orElseThrow(() -> new AssertionError("Missing window control " + gui + "/" + button));
    }
    private void sent(String target) {
        require(requests.size() == 1 && requests.getFirst().action() == DecisionPayloads.Action.PANEL_CLICK && requests.getFirst().id().equals(target)
                && requests.getFirst().session().equals(session), "Expected one window click " + target + " but got " + requests);
        requests.clear();
    }
    private void cursor(int x, int y) {
        context.getInput().setCursorPos(x * 2, y * 2);
        context.waitTicks(2);
    }
    private void move(DecisionPanel.Hit hit) { cursor(hit.x() + hit.width() / 2, hit.y() + hit.height() / 2); }
    private void press(int button) {
        context.getInput().holdMouse(button);
        context.waitTicks(1);
        context.getInput().releaseMouse(button);
        context.waitTicks(2);
    }
    private void click(DecisionPanel.Hit hit) {
        move(hit);
        press(InputConstants.MOUSE_BUTTON_LEFT);
    }
    private void drag(int x, int y, int dx, int dy) {
        cursor(x, y);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        cursor(x + dx / 2, y + dy / 2);
        cursor(x + dx, y + dy);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        cursor(2, 2);
    }
    private void key(int code) {
        context.getInput().pressKey(code);
        context.waitTicks(2);
    }
    private static int ink(Path path, int left, int top, int right, int bottom) {
        try {
            var image = ImageIO.read(path.toFile());
            int count = 0;
            for (int y = top; y < bottom; y++) for (int x = left; x < right; x++) {
                int color = image.getRGB(x, y);
                if ((color >> 16 & 255) + (color >> 8 & 255) + (color & 255) > 330) count++;
            }
            return count;
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
    private Path photo(String name, int[] size) {
        context.waitTicks(1);
        return context.takeScreenshot("hoi-decision-window-" + name + "-" + size[0] + "x" + size[1] + "-gui2");
    }
    private static JsonObject read(Path file) throws IOException { return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject(); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
