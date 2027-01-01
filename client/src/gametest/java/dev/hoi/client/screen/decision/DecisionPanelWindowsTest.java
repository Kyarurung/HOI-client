package dev.hoi.client.screen.decision;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreenChecks;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.decision.DecisionPanelView;
import dev.hoi.protocol.decision.DecisionPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class DecisionPanelWindowsTest {
    private static final Gson JSON = new Gson();
    private static final String PARTY = "KOR_plp_party_decision_gui", FOCUS = "KOR_plp_focus_GUI", SELECT = "KOR_plp_select_popup_window",
            MATERIALS = "KOR_special_strategic_materials_", CONTROL = MATERIALS + "control_room_gui", VARIANT = MATERIALS + "grouped_variant_configuration_gui", KEYPAD = MATERIALS + "keypad_gui",
            BUTTON = "TFR_Documents_Button_GUI", LIST = "TFR_Documents_GUI", NUCLEAR = "TFR_KOR_Army_Nuclear_Program", FUNDING = "KOR_army_nuclear_funding_slider_",
            SHOW = "TFRKP_GAW_show_button", MAIN = "TFRKP_GAW_main_window", ONGOING = "TFRKP_GAW_plan_ongoing_window", CARDS = "TFRKP_GAW_card_select_window",
            EXPERIENCE = "TFRKP_GAW_exp_select_popup", END = "TFRKP_GAW_plan_set_end_popup";
    private final ClientGameTestContext context;
    private final CountryHud hud;
    private JsonObject party;
    private final Map<String, List<DecisionPanelView>> states, politics;
    private final MenuView menu;
    private final Map<String, Path> shots = new HashMap<>();
    private final List<DecisionPayloads.Request> requests = new ArrayList<>();
    private String session, token;
    private long revision;
    private DecisionPanelWindowsTest(ClientGameTestContext context, CountryHud hud) throws IOException {
        this.context = context;
        this.hud = hud;
        Path directory = Path.of(System.getenv("HOI_DECISION_PREVIEW"));
        party = read(directory.resolve("decision-kor-panels.json")).getAsJsonArray("panels").asList().stream().map(value -> value.getAsJsonObject())
                .filter(panel -> panel.get("id").getAsString().equals(PARTY)).findFirst().orElseThrow();
        var fixture = read(directory.resolve("decision-windows.json"));
        states = states(fixture, "states");
        politics = states(fixture, "politics");
        menu = DiplomacyCountryScreenChecks.menu(hud);
        require(List.copyOf(states.keySet()).equals(List.of("focus-active", "lead", "focus-ready", "select", "clear", "control", "variant", "variant-full", "keypad", "keypad-typed", "keypad-denied",
                "documents-locked", "documents-alert", "documents-list", "documents-plan", "documents-nuclear", "documents-nuclear-ready")), "Source window states changed: " + states.keySet());
        require(List.copyOf(politics.keySet()).equals(List.of("gaw-button", "gaw-main", "gaw-ongoing", "gaw-cards", "gaw-experience", "gaw-end")), "Politics window states changed: " + politics.keySet());
    }
    private static Map<String, List<DecisionPanelView>> states(JsonObject fixture, String key) {
        var states = new LinkedHashMap<String, List<DecisionPanelView>>();
        for (var value : fixture.getAsJsonArray(key)) {
            var state = value.getAsJsonObject();
            states.put(state.get("id").getAsString(), state.getAsJsonArray("windows").asList().stream().map(window -> JSON.fromJson(window, DecisionPanelView.class)).toList());
        }
        return states;
    }
    public static void run(ClientGameTestContext context, CountryHud hud) {
        var original = context.computeOnClient(client -> new int[]{client.options.guiScale().get(), client.getWindow().getScreenWidth(), client.getWindow().getScreenHeight()});
        try {
            var test = new DecisionPanelWindowsTest(context, hud);
            for (int[] size : List.of(new int[]{2560, 1440})) {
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
                test.documents(size);
                test.politics(size);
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
            require(windows.stream().map(DecisionPanelWindows.Window::id).toList().equals(states.get(state).stream().sorted(Comparator.comparingInt(DecisionPanelWindowsTest::rank)).map(DecisionPanelView::scriptedGui).toList()),
                    "Every open source window must be drawn: " + state);
            for (var window : windows) {
                require(window.x() >= 0 && window.y() >= 0 && window.x() + window.width() <= size[0] / 2 && window.y() + window.height() <= size[1] / 2, "Window leaves the screen: " + window.id());
                if (!window.solid()) continue;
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
            shots.put(state, path);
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
    private void documents(int[] size) {
        var sounds = new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> { if (sound.getIdentifier().getNamespace().equals("hoi")) sounds.add(sound.getIdentifier().getPath()); };
        context.runOnClient(client -> client.getSoundManager().addListener(listener));
        try {
            open("documents-locked");
            int top = context.computeOnClient(client -> ((DecisionScreen)client.gui.screen()).contentTop());
            var locked = control(BUTTON, "documents_button");
            require(locked.x() == 221 && locked.y() == top + 6 && !locked.enabled(), "The documents button must sit on the event header at its source offset: " + locked + " under " + top);
            move(locked);
            int summary = red(photo("documents-locked-summary", size));
            hold(1100);
            int full = red(photo("documents-locked-hover", size));
            require(full > summary + 50, "The disabled reason is the delayed part of the source tooltip: " + summary + " -> " + full);
            press(InputConstants.MOUSE_BUTTON_LEFT);
            require(requests.isEmpty() && sounds.isEmpty(), "The locked documents button must do nothing: " + sounds);
            open("documents-alert");
            String ring = "Documents_Button_GUI/gui_alert/GFX_gui_alert";
            long started = clock(ring, -1);
            answer("documents-alert");
            require(clock(ring, -1) == started, "A server update must not restart a shown animation");
            var button = control(BUTTON, "documents_button");
            clock(ring, 120);
            var first = image(photo("documents-alert-frame-1", size));
            clock(ring, 420);
            var fourth = image(photo("documents-alert-frame-4", size));
            require(changed(first, fourth, button.x() - 5, button.y() - 6, button.x() + button.width() + 5, button.y() + button.height()) > 20, "The alert ring must play its source frames");
            move(button);
            photo("documents-button-hover", size);
            press(InputConstants.MOUSE_BUTTON_LEFT);
            sent(BUTTON + "/documents_button");
            require(sounds.equals(List.of("ui.page_flip")), "The documents button plays its source page flip: " + sounds);
            answer("documents-list");
            var list = windows().stream().filter(window -> window.id().equals(LIST)).findFirst().orElseThrow();
            require(list.x() == 269 && list.y() == (int)Math.floor(HudMenuBar.windowTop(size[0] / 2) + 19.5), "The document list must open at its source offset on the decisions view: " + list);
            var row = control(LIST, "list_button@0");
            move(row);
            var rows = image(photo("documents-list-hover", size));
            int black = 0;
            for (int y = (row.y() + 5) * 2; y < (row.y() + 17) * 2; y++) for (int x = row.x() * 2; x < (row.x() + row.width()) * 2; x++) {
                int color = rows.getRGB(x, y);
                if (Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255)) < 70) black++;
            }
            require(black > 150, "Prototype glyphs have no colour of their own, so the source draws the document names black: " + black);
            sounds.clear();
            press(InputConstants.MOUSE_BUTTON_LEFT);
            sent(LIST + "/list_button@0");
            require(sounds.equals(List.of("ui.page_flip")), "A document row plays its source page flip: " + sounds);
            sounds.clear();
            answer("documents-plan");
            require(sounds.isEmpty(), "The secret plan has no source open sound: " + sounds);
            answer("documents-nuclear");
            require(sounds.equals(List.of("ui.window_open")), "The nuclear program plays its source open sound: " + sounds);
            move(control(NUCLEAR, "progress_pie"));
            photo("documents-nuclear-progress-hover", size);
            var slice = control(NUCLEAR, FUNDING + "slice@3");
            move(slice);
            photo("documents-nuclear-slice-hover", size);
            sounds.clear();
            press(InputConstants.MOUSE_BUTTON_LEFT);
            sent(NUCLEAR + "/" + FUNDING + "slice@3");
            require(sounds.equals(List.of("ui.click")), "A budget slice plays the default click: " + sounds);
            answer("documents-nuclear");
            modified(control(NUCLEAR, FUNDING + "increase"), InputConstants.MOD_CONTROL);
            sent(NUCLEAR + "/" + FUNDING + "increase/control");
            answer("documents-nuclear");
            modified(control(NUCLEAR, FUNDING + "increase"), InputConstants.MOD_CONTROL | InputConstants.MOD_SHIFT);
            sent(NUCLEAR + "/" + FUNDING + "increase");
            answer("documents-nuclear");
            click(control(NUCLEAR, FUNDING + "decrease"));
            sent(NUCLEAR + "/" + FUNDING + "decrease");
            var zero = control(NUCLEAR, FUNDING + "slice@0");
            int last = control(NUCLEAR, FUNDING + "slice@10").x();
            answer("documents-nuclear-ready");
            String thumb = "TFR_KOR_Army_Nuclear_Program_container/" + FUNDING + "thumb";
            require(Double.isFinite(slide(thumb, -1)), "The thumb must slide when the server moves the budget");
            slide(thumb, 0);
            var start = image(photo("documents-nuclear-slide-start", size));
            slide(thumb, 1000);
            var end = image(photo("documents-nuclear-slide-end", size));
            int left = zero.x() - 12, high = zero.y() - 4, right = last + 15, low = zero.y() + zero.height() + 10;
            require(changed(start, end, left, high, right, low) > 20 && changed(end, image(shots.get("documents-nuclear-ready")), left, high, right, low) == 0,
                    "The thumb must start at the previous budget and settle on the new one");
            var complete = control(NUCLEAR, "progress_complete_button");
            move(complete);
            photo("documents-nuclear-complete-hover", size);
            press(InputConstants.MOUSE_BUTTON_LEFT);
            sent(NUCLEAR + "/progress_complete_button");
        } finally {
            context.runOnClient(client -> client.getSoundManager().removeListener(listener));
        }
    }
    private void politics(int[] size) {
        var sounds = new ArrayList<String>();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> { if (sound.getIdentifier().getNamespace().equals("hoi")) sounds.add(sound.getIdentifier().getPath()); };
        context.runOnClient(client -> client.getSoundManager().addListener(listener));
        DecisionBalanceWindow.requestObserver = requests::add;
        try {
            requests.clear();
            session = UUID.randomUUID().toString();
            revision = 1;
            context.setScreen(() -> new ScreenMenu(menu));
            rest(size);
            require(requests.size() == 1 && requests.getFirst().action() == DecisionPayloads.Action.OPEN && requests.getFirst().id().equals("politics:"), "The politics tab opens one window session: " + requests);
            token = requests.getFirst().token();
            requests.clear();
            tab("gaw-button", size);
            var layout = context.computeOnClient(client -> ((ScreenMenu)client.gui.screen()).politicsLayout());
            var show = window(SHOW);
            require(Math.abs(show.x() - layout.x(715)) <= 1 && Math.abs(show.y() - layout.y(2)) <= 1 && Math.abs(show.width() - 95 * layout.scale()) <= 1,
                    "The mobilisation button sits on the politics tab at its source offset: " + show + " " + layout);
            var view = control(SHOW, "view");
            require(Math.abs(view.x() - layout.x(722)) <= 1 && Math.abs(view.y() - layout.y(12)) <= 1 && Math.abs(view.width() - 80 * layout.scale()) <= 1 && Math.abs(view.height() - 75 * layout.scale()) <= 1
                    && view.tooltip().isEmpty(), "The show button keeps its source offset, empty tooltip and the 80x75 sprite size the engine uses instead of size 60x60: " + view);
            hover(SHOW, "view", "gaw-button", size);
            press(InputConstants.MOUSE_BUTTON_LEFT);
            sent(SHOW + "/view");
            require(sounds.equals(List.of("ui.click")), "The show button plays the default click: " + sounds);
            sounds.clear();
            tab("gaw-main", size);
            require(sounds.equals(List.of("ui.window_open")) && !control(SHOW, "view").enabled(), "The plan window plays its source open sound and disables the show button: " + sounds);
            var main = window(MAIN);
            require(context.computeOnClient(client -> ((ScreenMenu)client.gui.screen()).covers(main.x() + 5, main.y() + 5)), "The plan window takes the input above the politics tab");
            hover(MAIN, "GAW_manchuria_button", "gaw-main", size);
            press(InputConstants.MOUSE_BUTTON_RIGHT);
            require(requests.isEmpty(), "A right click on a source window does nothing: " + requests);
            drag(main.x() + 5, main.y() + 5, 30, 20);
            var moved = window(MAIN);
            require(moved.x() == main.x() + 30 && moved.y() == main.y() + 20 && requests.isEmpty(), "The plan window moves with its background: " + main + " -> " + moved);
            drag(moved.x() + 5, moved.y() + 5, -30, -20);
            sounds.clear();
            click(control(MAIN, "GAW_ongoing_oplan_button"));
            sent(MAIN + "/GAW_ongoing_oplan_button");
            tab("gaw-ongoing", size);
            require(sounds.equals(List.of("ui.click", "ui.window_open")), "The plan list opens with the default click and its source open sound: " + sounds);
            double scale = window(ONGOING).width() / 1000.;
            var tiled = control(ONGOING, "GAW_draw_card_button");
            require(Math.abs(tiled.width() - tiled.source().width().value() * scale) <= 1 && Math.abs(tiled.height() - tiled.source().height().value() * scale) <= 1, "The tiled draw button keeps its source size: " + tiled);
            var ongoing = window(ONGOING);
            var plan = image(shots.get("gaw-ongoing"));
            int lit = 0;
            for (int y = (int)Math.ceil((ongoing.y() + 370 * scale) * 2); y < (ongoing.y() + 394 * scale) * 2; y++)
                for (int x = (int)Math.ceil((ongoing.x() + 109 * scale) * 2); x < (ongoing.x() + 389 * scale) * 2; x++) if (light(plan.getRGB(x, y)) > 150) lit++;
            require(lit > 20, "A container background declared after its texts stays behind them like the engine draws it: " + lit);
            sounds.clear();
            click(control(ONGOING, "GAW_chip_4"));
            require(requests.isEmpty() && sounds.isEmpty(), "A chip the country cannot pay for does nothing: " + sounds);
            hover(ONGOING, "GAW_draw_card_button", "gaw-ongoing", size);
            press(InputConstants.MOUSE_BUTTON_LEFT);
            sent(ONGOING + "/GAW_draw_card_button");
            sounds.clear();
            tab("gaw-cards", size);
            require(sounds.isEmpty(), "The card window has no source open sound: " + sounds);
            var random = control(CARDS, "GAW_random_probability");
            require(!random.tooltip().isEmpty() && random.y() >= window(CARDS).y(), "Icons inside the scrolled card list are drawn with their tooltip: " + random);
            hover(CARDS, "GAW_card_button@0", "gaw-cards", size);
            click(control(CARDS, "GAW_card_close"));
            sent(CARDS + "/GAW_card_close");
            require(sounds.equals(List.of("ui.close")), "The card window closes with its source sound: " + sounds);
            tab("gaw-experience", size);
            var popup = window(EXPERIENCE);
            require(Math.abs(popup.x() * 2 + popup.width() - size[0] / 2) <= 2 && Math.abs(popup.y() * 2 + popup.height() - size[1] / 2) <= 2, "The experience popup opens at the screen centre: " + popup);
            hover(EXPERIENCE, "GAW_exp_army_button", "gaw-experience", size);
            sounds.clear();
            key(InputConstants.KEY_ESCAPE);
            sent(EXPERIENCE + "/decline_button");
            require(sounds.equals(List.of("ui.close")) && context.computeOnClient(client -> client.gui.screen() instanceof ScreenMenu), "Escape answers the topmost source popup and keeps the politics tab: " + sounds);
            tab("gaw-end", size);
            hover(END, "accept_button", "gaw-end", size);
            sounds.clear();
            key(InputConstants.KEY_RETURN);
            sent(END + "/accept_button");
            require(sounds.equals(List.of("ui.click")), "Enter accepts the plan with the default click: " + sounds);
        } finally {
            DecisionBalanceWindow.requestObserver = null;
            context.runOnClient(client -> client.getSoundManager().removeListener(listener));
        }
    }
    private void tab(String state, int[] size) {
        revision++;
        var view = new DecisionPayloads.View("KOR", session, revision, "", 0, 0, hud, List.of(), List.of(), 1, politics.get(state));
        context.runOnClient(client -> require(((ScreenMenu)client.gui.screen()).decisionResponse(DecisionPayloads.Response.of(token, view)), "The politics tab accepts its window response: " + state));
        rest(size);
        var windows = windows();
        require(windows.stream().map(DecisionPanelWindows.Window::id).toList().equals(politics.get(state).stream().map(DecisionPanelView::scriptedGui).toList()), "Every open politics window must be drawn: " + state + " " + windows);
        for (var window : windows) {
            require(window.x() >= 0 && window.y() >= 0 && window.x() + window.width() <= size[0] / 2 && window.y() + window.height() <= size[1] / 2, "Window leaves the screen: " + window);
            var root = politics.get(state).stream().filter(open -> open.scriptedGui().equals(window.id())).findFirst().orElseThrow().elements().getFirst().layout();
            double scale = window.width() / root.width().value();
            require(Math.abs(window.height() - root.height().value() * scale) <= 2, "Window is larger than its source: " + window.id() + " " + window.height() + "/" + root.height().value() * scale);
        }
        shots.put(state, photo(state, size));
    }
    private void hover(String gui, String button, String state, int[] size) {
        var hit = control(gui, button);
        move(hit);
        if (!hit.delayed().isEmpty()) hold(1100);
        var shot = image(photo(state + "-hover", size));
        if (!hit.tooltip().isEmpty()) require(changed(image(shots.get(state)), shot, 0, 0, size[0] / 2, size[1] / 2) - hit.width() * hit.height() * 4 > 400, "The source tooltip must be drawn: " + gui + "/" + button);
    }
    private void rest(int[] size) { cursor(size[0] / 2 - 2, size[1] / 2 - 2); }
    private DecisionPanelWindows.Window window(String gui) { return windows().stream().filter(window -> window.id().equals(gui)).findFirst().orElseThrow(() -> new AssertionError("Missing window " + gui)); }
    private void modified(DecisionPanel.Hit hit, int modifiers) {
        move(hit);
        context.runOnClient(client -> {
            var event = new MouseButtonEvent(hit.x() + hit.width() / 2., hit.y() + hit.height() / 2., new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, modifiers));
            require(client.gui.screen().mouseClicked(event, false), "A modified click must reach the window");
            client.gui.screen().mouseReleased(event);
        });
        context.waitTicks(2);
    }
    private void hold(long millis) {
        long start = net.minecraft.util.Util.getMillis();
        while (net.minecraft.util.Util.getMillis() - start < millis) context.waitTicks(1);
    }
    @SuppressWarnings("unchecked")
    private long clock(String key, long ago) {
        return context.computeOnClient(client -> {
            var clock = ((Map<String, long[]>)state(client, "clocks")).get(key);
            require(clock != null, "The animated source sprite was not drawn: " + key);
            long start = clock[0], now = System.nanoTime() / 1_000_000;
            if (ago >= 0) {
                clock[0] = now - ago;
                clock[1] = now;
            }
            return start;
        });
    }
    @SuppressWarnings("unchecked")
    private double slide(String key, double ago) {
        return context.computeOnClient(client -> {
            var slide = ((Map<String, double[]>)state(client, "slid")).get(key);
            require(slide != null, "The sliding source sprite was not drawn: " + key);
            double changed = slide[1], now = System.nanoTime() / 1_000_000;
            if (ago >= 0) {
                slide[1] = now - ago;
                slide[2] = now;
            }
            return changed;
        });
    }
    private static Object state(net.minecraft.client.Minecraft client, String name) {
        try {
            return field(field(owner(client), "panels"), name);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Missing decision panel state " + name, error);
        }
    }
    private static Object owner(net.minecraft.client.Minecraft client) { return client.gui.screen() instanceof ScreenMenu screen ? screen.balanceWindow() : client.gui.screen(); }
    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        var field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }
    private static int changed(BufferedImage before, BufferedImage after, int left, int top, int right, int bottom) {
        int count = 0;
        for (int y = top * 2; y < bottom * 2; y++) for (int x = left * 2; x < right * 2; x++) if (before.getRGB(x, y) != after.getRGB(x, y)) count++;
        return count;
    }
    private static int rank(DecisionPanelView view) {
        String parent = view.window() == null ? null : view.window().parent();
        return DecisionPanelWindows.HEADER.equals(parent) ? 0 : DecisionPanelWindows.DECISIONS.equals(parent) ? 1 : 2;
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
        context.runOnClient(client -> update(states.get(state)));
        cursor(2, 2);
        context.waitTicks(2);
    }
    public static List<Runnable> slide(CountryHud hud, String state) {
        try {
            var test = new DecisionPanelWindowsTest(null, hud);
            return List.of(() -> {
                test.session = UUID.randomUUID().toString();
                test.revision = 1;
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new DecisionScreen(test.view(List.of()), test.requests::add));
            }, () -> test.update(test.states.get(state)), () -> test.update(List.of()));
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
    public static List<Runnable> signature(CountryHud hud) {
        try {
            var test = new DecisionPanelWindowsTest(null, hud);
            var hidden = read(Path.of(System.getenv("HOI_DECISION_PREVIEW")).resolve("decision-kor-panels.json")).getAsJsonArray("panels").asList().stream().map(value -> value.getAsJsonObject())
                    .filter(panel -> panel.toString().contains("\"KOR_ssm_signature_panel\"")).findFirst().orElseThrow();
            var shown = hidden.deepCopy();
            sign(shown, false);
            return List.of(() -> {
                test.session = UUID.randomUUID().toString();
                test.revision = 1;
                test.party = hidden;
                net.minecraft.client.Minecraft.getInstance().gui.setScreen(new DecisionScreen(test.view(List.of()), test.requests::add));
            }, () -> { test.party = shown; test.update(List.of()); }, () -> { test.party = hidden; test.update(List.of()); });
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
    private static void sign(com.google.gson.JsonElement value, boolean inside) {
        if (value instanceof com.google.gson.JsonArray rows) rows.forEach(row -> sign(row, inside));
        if (!(value instanceof JsonObject object)) return;
        boolean within = inside || object.has("name") && object.get("name").isJsonPrimitive() && object.get("name").getAsString().equals("KOR_ssm_signature_panel");
        if (within && object.has("visible")) object.addProperty("visible", true);
        object.entrySet().forEach(entry -> sign(entry.getValue(), within));
    }
    private void update(List<DecisionPanelView> views) {
        revision++;
        var screen = (DecisionScreen)net.minecraft.client.Minecraft.getInstance().gui.screen();
        screen.update(DecisionPayloads.Response.of(screen.token(), view(views)));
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
                return ((DecisionPanelWindows)field(owner(client), "windows")).windows();
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("Missing decision windows", error);
            }
        });
    }
    private DecisionPanel.Hit control(String gui, String button) {
        Predicate<DecisionPanel.Hit> named = hit -> hit.button().equals(button) || hit.button().isEmpty() && hit.id().equals(button);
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
    private void move(DecisionPanel.Hit hit) {
        int centerX = hit.x() + hit.width() / 2, centerY = hit.y() + hit.height() / 2, bestX = centerX, bestY = centerY;
        long best = Long.MAX_VALUE;
        for (int y = hit.y(); y < hit.y() + hit.height(); y++) for (int x = hit.x(); x < hit.x() + hit.width(); x++) {
            long distance = (long)(x - centerX) * (x - centerX) + (long)(y - centerY) * (y - centerY);
            if (distance < best && hit.contains(x, y)) {best = distance; bestX = x; bestY = y;}
        }
        cursor(bestX, bestY);
    }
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
    private static int red(Path path) {
        var image = image(path);
        int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int color = image.getRGB(x, y);
            if ((color >> 16 & 255) > 200 && (color >> 8 & 255) < 90 && (color & 255) < 90) count++;
        }
        return count;
    }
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
