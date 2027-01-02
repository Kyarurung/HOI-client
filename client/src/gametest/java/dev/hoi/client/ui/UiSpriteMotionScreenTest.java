package dev.hoi.client.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.commander.CommanderUnitHud;
import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.client.screen.agency.AgencyScreen;
import dev.hoi.client.screen.focus.FocusScreen;
import dev.hoi.client.screen.industry.IndustryConstruction;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudBehindScreenTest;
import dev.hoi.protocol.agency.AgencyPayloads;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.focus.FocusPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.industry.IndustryConstructionView;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuTab;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;

public final class UiSpriteMotionScreenTest {
    private record Sample(String name, String own, List<UiSpriteMotion.Layer> layers) {}
    private record Scene(Runnable open, Runnable then, long[] times, int least, double left, double top, double right, double bottom) {}
    private static final int BACK = 0x30, WAVE = 20001;
    private static final List<Sample> SAMPLES = List.of(new Sample("focus-current", "focus/available", UiSpriteMotion.FOCUS_CURRENT), new Sample("completed", "agency/ui/completed", UiSpriteMotion.COMPLETED),
            new Sample("upgrade-current", "agency/ui/completed", UiSpriteMotion.UPGRADE_CURRENT), new Sample("shine", "politics/empty/focus", UiSpriteMotion.SHINE),
            new Sample("crypto", "agency/operations/gfx_crypto_decryption_activate_button_animated/frame_0", UiSpriteMotion.CRYPTO), new Sample("decision-focus", "decision/reference/gfx_plp_focus_on_active", UiSpriteMotion.DECISION_FOCUS),
            new Sample("decision-unit", "commander/commands/unitlist_unitinfo_button/atlas", UiSpriteMotion.DECISION_UNIT));
    private static final List<String> problems = new ArrayList<>(), rows = new ArrayList<>();
    private UiSpriteMotionScreenTest() {}
    private static final class Board extends Screen {
        private long time;
        private Board() { super(Component.empty()); }
        @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) { g.fill(0, 0, width, height, 0xFF000000 | BACK * 0x10101); }
        @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
            for (int i = 0; i < SAMPLES.size(); i++) {
                int[] size = UiAssets.imageSize(SAMPLES.get(i).own());
                UiSpriteMotion.draw(g, SAMPLES.get(i).layers(), SAMPLES.get(i).own(), 10, 10 + 90 * i, size[0] / 2f, size[1] / 2f, time);
            }
        }
    }
    private static double[] sample(UiGlowTest.Picture picture, double u, double v, boolean wrap) {
        double x = u * picture.width() - .5, y = v * picture.height() - .5;
        int left = (int)Math.floor(x), top = (int)Math.floor(y);
        var out = new double[4];
        for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) {
            int px = wrap ? Math.floorMod(left + dx, picture.width()) : Math.clamp(left + dx, 0, picture.width() - 1), py = wrap ? Math.floorMod(top + dy, picture.height()) : Math.clamp(top + dy, 0, picture.height() - 1);
            double part = (dx == 0 ? 1 - x + left : x - left) * (dy == 0 ? 1 - y + top : y - top);
            for (int i = 0; i < 4; i++) out[i] += part * (picture.texels()[py * picture.width() + px] >>> new int[]{16, 8, 0, 24}[i] & 255) / 255.0;
        }
        return out;
    }
    private static void formula(ClientGameTestContext game) {
        var board = game.computeOnClient(client -> new Board());
        game.setScreen(() -> board);
        for (long time : new long[]{0, 200, 375, 600, 1000, 1700, 7000, 13000}) {
            board.time = time;
            game.waitTicks(2);
            var shown = UiPanelSlideTest.picture(game, "sprite-motion-formula-" + time);
            for (int i = 0; i < SAMPLES.size(); i++) {
                var sample = SAMPLES.get(i);
                var own = UiGlowTest.picture(game, sample.own());
                var wanted = new double[own.width() * own.height()][3];
                for (var each : wanted) java.util.Arrays.fill(each, BACK / 255.0);
                for (var layer : sample.layers()) {
                    if (!layer.looping() && time >= layer.seconds() * 1000) continue;
                    boolean pulse = layer.kind() == UiSpriteMotion.Kind.PULSE, self = layer.mask().isEmpty();
                    var mask = self ? own : UiGlowTest.picture(game, "effect/" + layer.mask());
                    var texture = pulse ? null : UiGlowTest.picture(game, "effect/" + layer.texture());
                    for (int y = 0; y < own.height(); y++) for (int x = 0; x < own.width(); x++) {
                        double u = (x + .5) / own.width(), v = (y + .5) / own.height();
                        double[] a = sample(mask, u, v, false), b;
                        if (pulse) { double value = layer.pulse(time / 1000.0); b = new double[]{value, value, value, value}; }
                        else {
                            double[] at = layer.place(u, v, own.width(), own.height(), texture.width(), texture.height(), time / 1000.0);
                            if ((!layer.looping() || layer.delay() > 0) && (at[1] < 0 || at[1] > 1)) continue;
                            b = sample(texture, at[0], at[1], true);
                        }
                        for (int c = 0; c < 3; c++) {
                            var pixel = wanted[y * own.width() + x];
                            pixel[c] = Math.min(1, pixel[c] + a[c] * b[c] * a[3] * b[3] * (self ? a[3] : 1));
                        }
                    }
                }
                double sum = 0, added = 0;
                for (int y = 0; y < own.height(); y++) for (int x = 0; x < own.width(); x++) {
                    int pixel = shown.getRGB(20 + x, 20 + 180 * i + y);
                    for (int c = 0; c < 3; c++) {
                        sum += Math.abs((pixel >> 16 - 8 * c & 255) - wanted[y * own.width() + x][c] * 255);
                        added += wanted[y * own.width() + x][c] * 255 - BACK;
                    }
                }
                double error = sum / wanted.length / 3;
                rows.add("formula\t" + sample.name() + "\t" + time + "\t" + String.format("%.3f\t%.3f", error, added / wanted.length / 3));
                if (error > 1.5) problems.add(sample.name() + " " + time + "ms: " + String.format("%.2f", error) + " levels from the source formula");
            }
        }
    }
    private static Path folder() { return Path.of(java.util.Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"), "HOI_COMMANDER_PREVIEW")); }
    private static String read(String name) {
        try { return Files.readString(folder().resolve(name + ".json")); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static void press(String label) {
        var screen = Minecraft.getInstance().gui.screen();
        var widget = screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(child -> child.visible && child.getMessage().getString().equals(label)).findFirst().orElseThrow(() -> new AssertionError("단추 없음: " + label));
        var event = new MouseButtonEvent(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0, new MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }
    private static void show(Screen screen) { Minecraft.getInstance().gui.setScreen(screen); }
    private static void agency(String name, String branch) {
        var view = new AgencyPayloads.Response(read(name)).view();
        show(new AgencyScreen(null, view.session(), view, request -> {}));
        press(branch);
    }
    private static void politics(double tension, boolean balance) {
        JsonObject json = JsonParser.parseString(read("kor-selected-menu")).getAsJsonObject();
        json.getAsJsonObject("hud").addProperty("worldTension", tension);
        if (balance) json.add("balance", JsonParser.parseString("{\"id\":\"KOR_bop_lee_victory_balance\",\"name\":\"자아\",\"left\":\"신념성\",\"right\":\"실용성\",\"leftIcon\":\"bop/kor_bop_lee_leftwing\",\"rightIcon\":\"bop/kor_bop_lee_rightwing\",\"value\":0.33,\"ranges\":[],\"category\":\"\"}"));
        var menu = new MenuPayloads.OpenScreen(json.toString()).view();
        ClientCampaignHud.accept(HudPayloads.State.of("KOR", menu.hud()));
        show(new ScreenMenu(menu, MenuTab.POLITICS, () -> {}));
    }
    static void focus() {
        var states = Map.of("KOR_a_new_decade_of_the_twentyonest_century", "완료", "KOR_covid_crisis_materialized", "완료", "KOR_conducting_epidemiological_investigation", "진행 중", "KOR_discussion_of_covid_response_measures", "선택 가능");
        FocusPayloads.View view;
        try { view = new com.google.gson.Gson().fromJson(Files.readString(Path.of(java.util.Objects.requireNonNull(System.getenv("HOI_FOCUS_PREVIEW"), "HOI_FOCUS_PREVIEW"), "kor-start-view.json")), FocusPayloads.View.class); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
        var nodes = view.nodes().stream().map(node -> {
            String state = states.getOrDefault(node.id(), node.status());
            return new FocusPayloads.Node(node.id(), node.name(), node.description(), node.icon(), node.x(), node.y(), node.parents(), node.exclusive(), state, state.equals("진행 중") ? 240 : 0, state.equals("선택 가능"));
        }).toList();
        if (nodes.stream().filter(node -> states.containsKey(node.id())).count() != states.size()) throw new AssertionError("원본 중점 자료에 네 중점이 모두 있어야 함");
        show(new FocusScreen(new FocusPayloads.View(view.country(), view.name(), view.tree(), view.session(), view.revision(), "", HudBehindScreenTest.hud(), nodes, false), request -> {}));
    }
    private static void build() {
        try {
            var screen = (IndustryConstruction)Minecraft.getInstance().gui.screen();
            var field = IndustryConstruction.class.getDeclaredField("view");
            field.setAccessible(true);
            var view = (IndustryConstructionView)field.get(screen);
            var projects = new ArrayList<>(view.projects());
            projects.add(2, new IndustryConstructionView.Project("new", "state-new", "dockyard", "부산", 1, 0, 0, 0, 10800, ""));
            screen.update(new IndustryConstructionView(view.session(), view.revision() + 1, view.country(), view.hud(), view.selected(), view.summary(), view.buildings(), projects, ""));
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static Map<String, Scene> scenes() {
        var panels = HudBehindScreenTest.panels();
        Runnable nothing = () -> {};
        var scenes = new LinkedHashMap<String, Scene>();
        scenes.put("focus", new Scene(UiSpriteMotionScreenTest::focus, nothing, new long[]{0, 2500, WAVE, WAVE + 450}, 400, 0, .1, 1, 1));
        scenes.put("politics", new Scene(() -> politics(.1, true), nothing, new long[]{0, 500, WAVE, WAVE + 375}, 400, 0, .1, .3, 1));
        scenes.put("tension", new Scene(() -> politics(.1, false), () -> politics(.2, false), new long[]{0, 400, 900, 1600}, 60, .9, 0, 1, .15));
        scenes.put("agency", new Scene(() -> agency("prc-agency-upgrade-running", "정보공동체"), nothing, new long[]{0, 2500, 7000}, 100, 0, .1, .5, 1));
        scenes.put("cryptology", new Scene(() -> agency("kor-agency-cryptology", "암호학"), () -> Minecraft.getInstance().gui.screen().mouseScrolled(100, 330, 0, -10), new long[]{0, 1250, 2500}, 100, 0, .1, .5, 1));
        scenes.put("production", new Scene(panels.get("production"), nothing, new long[]{0, 500, 1000}, 400, 0, .1, .5, 1));
        scenes.put("manufacturer", new Scene(panels.get("production"), () -> press("군수산업체 · tfr-kor-1"), new long[]{0, 500, 1000}, 400, 0, .1, .5, 1));
        scenes.put("construction", new Scene(panels.get("construction"), UiSpriteMotionScreenTest::build, new long[]{0, 333, 500}, 400, 0, .1, .5, 1));
        String army = "kor-command-panel-army-two-theaters", navy = "kor-command-panel-navy";
        UnaryOperator<String> training = text -> text.replace("\"id\":\"EXERCISE\"", "\"id\":\"STOP_EXERCISE\""), same = text -> text;
        long[] steps = {0, 500, 1000};
        scenes.put("army", new Scene(() -> command(army, same), nothing, steps, -1, 0, .12, 1, 1));
        scenes.put("training-card", new Scene(() -> command(army, training), nothing, steps, 60, 0, .7, .8, 1));
        scenes.put("training-theater", new Scene(() -> command(army, training), nothing, steps, 60, .8, .12, 1, .7));
        scenes.put("training-button", new Scene(() -> command(army, training), () -> select("mil_2"), steps, 60, .25, .6, .8, .88));
        scenes.put("executing", new Scene(() -> command(army, text -> text.replace("\"id\":\"PARADROP\"", "\"id\":\"DEACTIVATE\"")), nothing, new long[]{0, 125, 300}, 60, 0, .7, .8, 1));
        scenes.put("create-army", new Scene(() -> command(army, same), () -> HudBehindScreenTest.call(CommanderUnitHud.class, "selectDivisions", List.of("motion"), false), steps, 400, 0, .7, .8, 1));
        scenes.put("create-group", new Scene(() -> command(army, same), () -> select("mil_2"), steps, 400, 0, .7, .8, 1));
        scenes.put("training-fleet", new Scene(() -> command(navy, text -> text.replaceAll("\"activityIcon\":\"[a-z_]*\"", "\"activityIcon\":\"ship_activity_mission_training\"")), nothing, steps, 60, .8, .12, 1, .9));
        scenes.put("create-wing", new Scene(() -> command("kor-command-panel-air", same), () -> HudBehindScreenTest.call(CommanderPanels.class, "showWings", List.of("hoi:initial/kor/kor_2020_air_bba/12/1")), steps, 200, 0, .06, .5, 1));
        scenes.put("doctrine", new Scene(panels.get("officers"), nothing, new long[]{0, 500}, 0, 0, .1, 1, 1));
        return scenes;
    }
    private static void command(String name, UnaryOperator<String> edit) {
        String dimension = Minecraft.getInstance().level.dimension().identifier().toString();
        show(new MapCursor());
        CommanderOrders.selectionObserver = ignored -> {};
        CommanderOrders.accept(new CommanderOrderPayloads.Context(UUID.randomUUID().toString(), 1, "KOR", dimension, ""));
        var view = new CommanderHudPayloads.Snapshot(edit.apply(read(name))).view();
        CommanderHud.accept(new CommanderHudPayloads.View(view.country(), dimension, view.branch(), view.cards(), view.wings(), true, view.theaters()));
        HudBehindScreenTest.call(CommanderPanels.class, "closeSelection");
    }
    private static void select(String id) { HudBehindScreenTest.call(CommanderPanels.class, "select", id, false); }
    private static void clear() {
        CommanderHud.reset();
        CommanderUnitHud.reset();
    }
    private static void hold(ClientGameTestContext game, long time) {
        game.runOnClient(client -> UiGlow.hold(time));
        game.getInput().setCursorPos(2552, 720);
        game.waitTicks(2);
    }
    private static void open(ClientGameTestContext game, Scene scene) {
        game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); clear(); UiGlow.hold(0); scene.open().run(); });
        game.waitTicks(3);
        game.runOnClient(client -> scene.then().run());
        game.waitTicks(2);
    }
    private static void scene(ClientGameTestContext game, String size, String name, Scene scene) {
        open(game, scene);
        var shots = new ArrayList<BufferedImage>();
        for (long time : scene.times()) { hold(game, time); shots.add(UiPanelSlideTest.picture(game, "sprite-motion-" + size + "-" + name + "-" + time)); }
        hold(game, scene.times()[scene.times().length - 1]);
        var last = shots.getLast();
        int width = last.getWidth(), height = last.getHeight();
        int[] area = {(int)(scene.left() * width), (int)(scene.top() * height), (int)((scene.right() - scene.left()) * width), (int)((scene.bottom() - scene.top()) * height)};
        int still = UiGlowTest.changed(last, UiPanelSlideTest.picture(game, "sprite-motion-" + size + "-" + name + "-again"), area);
        var changed = new ArrayList<Integer>();
        for (int i = 1; i < shots.size(); i++) changed.add(UiGlowTest.changed(shots.get(i - 1), shots.get(i), area));
        rows.add("scene\t" + size + "\t" + name + "\t" + changed + "\t" + still);
        if (still > 0) problems.add(size + " " + name + ": " + still + " pixels move while the clock stands still");
        if (scene.least() < 0) {
            if (changed.stream().anyMatch(count -> count > 0)) problems.add(size + " " + name + ": " + changed + " pixels move although nothing should");
            return;
        }
        for (int i = 0; i < changed.size(); i++) if (changed.get(i) < scene.least()) problems.add(size + " " + name + ": only " + changed.get(i) + " pixels move by " + scene.times()[i + 1] + "ms");
    }
    private static void film(ClientGameTestContext game, String name, Scene scene, long from, int step, int frames) {
        open(game, scene);
        for (int i = 0; i < frames; i++) { hold(game, from + i * (long)step); UiPanelSlideTest.picture(game, String.format("sprite-motion-film-%s-%02d", name, i)); }
    }
    private static void cost(ClientGameTestContext game, String size, String name, Scene scene) {
        open(game, scene);
        game.runOnClient(client -> UiGlow.hold(-1));
        rows.add("cost\t" + size + "\t" + name + "\t" + String.format("%.3f", (double)game.<Double, RuntimeException>computeOnClient(client -> UiPanelSlideTest.cost(() -> {
            var g = new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0);
            client.gui.screen().extractRenderState(g, -1, -1, 0);
        }))));
    }
    public static void run(ClientGameTestContext game) {
        problems.clear(); rows.clear();
        game.runOnClient(client -> { UiPanelSlideTest.settle(); client.options.guiScale().set(2); });
        try {
            game.getInput().resizeWindow(2560, 1440);
            game.getInput().setCursorPos(2552, 720);
            game.waitFor(client -> !LoadingScreen.shown(), 400);
            game.waitTicks(3);
            formula(game);
            var scenes = game.computeOnClient(client -> scenes());
            game.runOnClient(client -> ClientCampaignHud.accept(HudPayloads.State.of("KOR", HudBehindScreenTest.hud())));
            game.waitTicks(3);
            String name = "2560x1440";
            for (var entry : scenes.entrySet())
                try { scene(game, name, entry.getKey(), entry.getValue()); }
                catch (AssertionError | RuntimeException failure) { problems.add(name + " " + entry.getKey() + ": " + failure); }
            for (String key : List.of("focus", "production", "agency", "politics", "focus")) cost(game, name, key, scenes.get(key));
            cost(game, name, "motions", new Scene(() -> show(new Board()), () -> {}, null, 0, 0, 0, 0, 0));
            film(game, "focus", scenes.get("focus"), WAVE - 100, 50, 20);
            film(game, "agency", scenes.get("agency"), 0, 83, 24);
            film(game, "cryptology", scenes.get("cryptology"), 0, 250, 20);
            film(game, "production", scenes.get("production"), 0, 125, 16);
            film(game, "manufacturer", scenes.get("manufacturer"), 0, 125, 16);
            film(game, "construction", scenes.get("construction"), 0, 50, 16);
            film(game, "tension", scenes.get("tension"), 0, 45, 35);
            film(game, "training", scenes.get("training-button"), 0, 143, 20);
            film(game, "executing", scenes.get("executing"), 0, 42, 12);
        } finally {
            try { Files.write(FabricLoader.getInstance().getGameDir().resolve("screenshots/sprite-motion.tsv"), rows); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
            game.runOnClient(client -> { UiGlow.hold(0); HudBehindScreenTest.closeWindows(); clear(); CommanderOrders.selectionObserver = null; ClientCampaignHud.accept(HudPayloads.State.HIDDEN); });
            game.setScreen(() -> null);
        }
        if (!problems.isEmpty()) throw new AssertionError(problems.size() + " sprite motions differ:\n" + String.join("\n", problems));
    }
}
