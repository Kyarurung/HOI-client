package dev.hoi.client.screen.decision;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPanelView;
import dev.hoi.protocol.decision.DecisionPayloads;
import java.awt.image.BufferedImage;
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
    private static final String PARTY = "KOR_plp_party_decision_gui", FOCUS = "KOR_plp_focus_GUI", SELECT = "KOR_plp_select_popup_window",
            MATERIALS = "KOR_special_strategic_materials_", CONTROL = MATERIALS + "control_room_gui", VARIANT = MATERIALS + "grouped_variant_configuration_gui", KEYPAD = MATERIALS + "keypad_gui";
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
        require(List.copyOf(states.keySet()).equals(List.of("focus-active", "lead", "focus-ready", "select", "clear", "control", "variant", "variant-full", "keypad", "keypad-typed", "keypad-denied")), "Source window states changed: " + states.keySet());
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
                test.stacking();
                test.symptoms(size);
                test.keypad(size);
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
                var root = states.get(state).stream().filter(view -> view.scriptedGui().equals(window.id())).findFirst().orElseThrow().elements().getFirst().layout();
                double scale = window.width() / root.width().value();
                require(Math.abs(window.height() - root.height().value() * scale) <= 2, "Window is larger than its source: " + window.id() + " " + window.height() + "/" + root.height().value() * scale);
                for (var hit : window.hits()) {
                    require(hit.x() >= window.x() - 1 && hit.x() + hit.width() <= window.x() + window.width() + 1, "Window control leaves its window: " + hit.id());
                    var source = hit.source();
                    require(hit.button().isEmpty() || source.width() == null || Math.abs(hit.width() - source.width().value() * scale) <= 1 && Math.abs(hit.height() - source.height().value() * scale) <= 1,
                            "Window button lost its source size: " + hit);
                }
            }
            if (windows.getFirst().id().equals(FOCUS)) require(List.of(275, 50, 429, 358).equals(List.of(windows.getFirst().x(), windows.getFirst().y(), windows.getFirst().width(), windows.getFirst().height())),
                    "The focus window must keep its source corner and size: " + windows.getFirst());
            var path = photo(state, size);
            if (windows.stream().anyMatch(window -> window.id().equals(VARIANT))) variantHead(state, path, size);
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
    private void variantHead(String state, Path path, int[] size) {
        var window = windows().stream().filter(open -> open.id().equals(VARIANT)).findFirst().orElseThrow();
        int button = control(VARIANT, MATERIALS + "grouped_variant_close_button").x() * 2, left = window.x() * 2, top = window.y() * 2, width = window.width() * 2;
        open(state, states.get(state).stream().map(DecisionPanelWindowsTest::withoutText).toList());
        var full = image(path);
        var bare = image(photo(state + "-bare", size));
        var rows = new ArrayList<Integer>();
        int band = 0, line = 0;
        for (int y = 33; y < 110 && line == 0; y++) {
            boolean ink = false;
            for (int x = 0; x < width; x++) if (full.getRGB(left + x, top + y) != bare.getRGB(left + x, top + y)) {
                require(left + x < button, "The variant description must stay beside the close button: " + state + " " + x + "," + y);
                ink |= light(full.getRGB(left + x, top + y)) > 110;
                require(light(bare.getRGB(left + width / 2, top + y)) > 3, "The variant description must not cross a divider: " + state + " " + x + "," + y);
            }
            int light = light(bare.getRGB(left + width / 2, top + y));
            if (ink) rows.add(y);
            if (y > 70 && band == 0 && light <= 3) band = y;
            if (band > 0 && light > 60) line = y;
        }
        int first = rows.stream().filter(y -> y > 70).findFirst().orElseThrow(), above = first - band, below = 102 - rows.getLast();
        require(rows.equals(List.of(33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 83, 84, 85, 86, 87, 88, 89, 90, 91, 92, 93, 94, 95, 96)) && band == 77 && line == (state.startsWith("keypad") ? 0 : 103),
                "Variant description rows changed: " + state + " band " + band + "-" + line + " text " + rows);
        require(Math.abs(above - below) <= 1, "The selected count must sit in the middle of the black band: " + above + " above, " + below + " below");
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
    private void stacking() {
        var sounds = new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> { if (sound.getIdentifier().getNamespace().equals("hoi")) sounds.add(sound.getIdentifier().getPath()); };
        context.runOnClient(client -> client.getSoundManager().addListener(listener));
        try {
            open("control");
            require(sounds.isEmpty(), "Windows that were already open must stay silent: " + sounds);
            answer("variant");
            answer("variant-full");
            require(sounds.equals(List.of("ui.window_open")), "Only a newly opened window plays its source sound: " + sounds);
            front(CONTROL, VARIANT);
            var back = windows().getFirst();
            cursor(back.x() + 20, back.y() + 12);
            press(InputConstants.MOUSE_BUTTON_LEFT);
            front(VARIANT, CONTROL);
            answer("keypad");
            front(VARIANT, CONTROL, KEYPAD);
            require(sounds.equals(List.of("ui.window_open", "ui.window_open")), "The keypad plays its source sound once: " + sounds);
            var keypad = windows().getLast();
            drag(keypad.x() + 4, keypad.y() + 4, -80, 40);
            require(windows().getLast().equals(keypad), "The keypad is not moveable in its source: " + keypad + " -> " + windows().getLast());
            var room = windows().get(1);
            drag(room.x() + 20, room.y() + 12, -60, 0);
            front(VARIANT, KEYPAD, CONTROL);
            require(windows().getLast().x() == room.x() - 60, "A raised window must still move");
            answer("variant");
            front(VARIANT, CONTROL);
            require(requests.isEmpty(), "Raising windows must not issue requests");
        } finally {
            context.runOnClient(client -> client.getSoundManager().removeListener(listener));
        }
    }
    private void front(String... order) {
        var ids = windows().stream().map(DecisionPanelWindows.Window::id).toList();
        require(ids.equals(List.of(order)), "Window order changed: " + ids);
    }
    private void symptoms(int[] size) {
        open("variant");
        move(control(VARIANT, MATERIALS + "group_one_cough_button"));
        photo("symptom-hover", size);
        click(control(VARIANT, MATERIALS + "group_four_unlock_button"));
        sent(VARIANT + "/" + MATERIALS + "group_four_unlock_button");
        open("variant-full");
        var closed = control(VARIANT, MATERIALS + "group_one_vomiting_button");
        require(!closed.enabled(), "A fourth symptom cannot be selected");
        move(closed);
        photo("symptom-full-hover", size);
        press(InputConstants.MOUSE_BUTTON_LEFT);
        require(requests.isEmpty(), "A disabled symptom must do nothing");
        open("control");
        move(control(CONTROL, MATERIALS + "control_room_factory_increase_button"));
        photo("control-hover", size);
    }
    private void keypad(int[] size) {
        open("keypad");
        var keys = new ArrayList<DecisionPanel.Hit>();
        for (String key : List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "star", "0", "hash")) keys.add(control(KEYPAD, MATERIALS + "keypad_" + key + "_button"));
        for (int index = 0; index < keys.size(); index++) {
            var key = keys.get(index);
            if (index % 3 > 0) require(key.y() == keys.get(index - 1).y() && key.x() >= keys.get(index - 1).x() + keys.get(index - 1).width(), "Keypad keys overlap in a row: " + key);
            if (index > 2) require(key.x() == keys.get(index - 3).x() && key.y() >= keys.get(index - 3).y() + keys.get(index - 3).height(), "Keypad keys overlap in a column: " + key);
            if (!key.button().endsWith("hash_button")) {
                open("keypad");
                click(key);
                sent(KEYPAD + "/" + key.button());
            }
        }
        open("keypad");
        click(control(KEYPAD, MATERIALS + "keypad_hash_button"));
        require(requests.isEmpty(), "The check key needs four digits");
        answer("keypad-typed");
        click(control(KEYPAD, MATERIALS + "keypad_5_button"));
        require(requests.isEmpty(), "A fifth digit must do nothing");
        click(control(KEYPAD, MATERIALS + "keypad_hash_button"));
        sent(KEYPAD + "/" + MATERIALS + "keypad_hash_button");
        answer("keypad-denied");
        move(control(KEYPAD, MATERIALS + "keypad_star_button"));
        photo("keypad-star-hover", size);
        key(InputConstants.KEY_ESCAPE);
        sent(VARIANT + "/" + MATERIALS + "grouped_variant_close_button");
    }
    private void open(String state) { open(state, states.get(state)); }
    private void open(String state, List<DecisionPanelView> views) {
        requests.clear();
        session = UUID.randomUUID().toString();
        revision = 1;
        var view = view(views);
        context.setScreen(() -> new DecisionScreen(view, requests::add));
        cursor(2, 2);
        context.waitTicks(3);
    }
    private void answer(String state) {
        revision++;
        var view = view(states.get(state));
        context.runOnClient(client -> {
            var screen = (DecisionScreen)client.gui.screen();
            screen.update(DecisionPayloads.Response.of(screen.token(), view));
        });
        cursor(2, 2);
        context.waitTicks(2);
    }
    private DecisionPayloads.View view(List<DecisionPanelView> views) {
        var source = party.getAsJsonObject("category");
        var category = new DecisionPayloads.Category(source.get("id").getAsString(), source.get("name").getAsString(), source.get("description").getAsString(),
                source.get("icon").getAsString(), source.get("picture").getAsString(), PARTY, true, JSON.fromJson(party.get("panel"), DecisionPanelView.class));
        return new DecisionPayloads.View("KOR", session, revision, "", 0, 0, hud, List.of(), List.of(category), 1, views);
    }
    private static DecisionPanelView withoutText(DecisionPanelView view) {
        return new DecisionPanelView(view.scriptedGui(), view.windowName(), view.source(), view.line(), view.elements().stream().map(DecisionPanelWindowsTest::withoutText).toList(), view.unresolved(), view.window());
    }
    private static DecisionPanelView.Element withoutText(DecisionPanelView.Element e) {
        return new DecisionPanelView.Element(e.name(), e.kind(), e.source(), e.line(), e.layout(), e.sprite(), e.frame(), e.frameVariable(), e.kind().equals("text") ? e.text() : null, e.tooltip(),
                Boolean.TRUE.equals(e.visible()) && !e.kind().equals("text"), e.grid(), e.children().stream().map(DecisionPanelWindowsTest::withoutText).toList(), e.enabled(), e.clickable());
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
        var image = image(path);
        int count = 0;
        for (int y = top; y < bottom; y++) for (int x = left; x < right; x++) if (light(image.getRGB(x, y)) > 110) count++;
        return count;
    }
    private static int light(int color) { return ((color >> 16 & 255) + (color >> 8 & 255) + (color & 255)) / 3; }
    private static BufferedImage image(Path path) {
        try {
            return ImageIO.read(path.toFile());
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
