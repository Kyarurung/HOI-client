package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudBehindScreenTest;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuTab;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

public final class UiPanelSlideTest {
    private static final AtomicLong time = new AtomicLong();
    private static final List<String> problems = new ArrayList<>(), rows = new ArrayList<>();
    private UiPanelSlideTest() {}
    public static void settle() { UiPanelSlide.clock = System::nanoTime; UiPanelSlide.millis = 0; }
    public static void live() { settle(); UiPanelSlide.millis = UiSlideSource.MILLIS; }
    public static String places() {
        var places = new java.util.TreeMap<String, Integer>();
        ((Map<?, ?>)field(null, UiPanelSlide.class, "slides")).keySet().forEach(source -> places.put(source.toString(), shift((UiSlideSource)source)));
        return places.toString();
    }
    private static void expect(boolean held, String message) { if (!held) problems.add(message); }
    private static Object field(Object owner, Class<?> type, String name) {
        try { var field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static int shift(UiSlideSource source) { return shift(source, "dx"); }
    static int shift(UiSlideSource source, String axis) {
        var slide = ((Map<?, ?>)field(null, UiPanelSlide.class, "slides")).get(source);
        if (slide == null) return Integer.MIN_VALUE;
        try { var method = slide.getClass().getDeclaredMethod(axis); method.setAccessible(true); return (int)method.invoke(slide); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static UiSlideSource source(ClientGameTestContext game) {
        return game.computeOnClient(client -> ((UiPanelSlide.SlidePanel)client.gui.screen()).slideWindows().stream().map(UiSlideWindow::source).filter(UiSlideSource::panel).findFirst().orElseThrow());
    }
    private static int shifted(ClientGameTestContext game, UiSlideSource source) { return game.computeOnClient(client -> shift(source)); }
    private static void advance(ClientGameTestContext game, int millis) {
        game.runOnClient(client -> time.addAndGet(millis * 1_000_000L));
        game.waitTicks(1);
    }
    public static BufferedImage picture(ClientGameTestContext game, String name) {
        try { return ImageIO.read(game.takeScreenshot(name).toFile()); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static boolean same(int first, int second) {
        for (int bits = 0; bits < 24; bits += 8) if (Math.abs((first >> bits & 255) - (second >> bits & 255)) > 12) return false;
        return true;
    }
    private static double alike(BufferedImage still, BufferedImage moved, int left, int right, int shift) {
        int all = 0, held = 0;
        for (int y = 220; y < still.getHeight() - 260; y += 2) for (int x = Math.max(left, -shift); x < right; x += 2) {
            all++;
            if (same(still.getRGB(x, y), moved.getRGB(x + shift, y))) held++;
        }
        return all == 0 ? 1 : held / (double)all;
    }
    private static void map(ClientGameTestContext game) {
        game.runOnClient(client -> client.gui.setScreen(new MapCursor()));
        advance(game, 1000);
        advance(game, 1000);
    }
    private static void panel(ClientGameTestContext game, String size, String name, Runnable open) {
        String title = "panel-slide-" + size + "-" + name;
        map(game);
        var empty = picture(game, title + "-0-closed");
        game.runOnClient(client -> open.run());
        game.getInput().setCursorPos(empty.getWidth() - 8, empty.getHeight() / 2.0);
        game.waitTicks(1);
        var source = source(game);
        int right = game.computeOnClient(client -> ((UiPanelSlide.SlidePanel)client.gui.screen()).slideWindows().stream().filter(window -> window.source().panel()).mapToInt(UiSlideWindow::right).max().orElseThrow()) * 2;
        var start = picture(game, title + "-1-start");
        int hidden = shifted(game, source) * 2;
        int strip = Math.max(0, game.computeOnClient(client -> ((UiPanelSlide.SlidePanel)client.gui.screen()).slideWindows().stream().mapToInt(window -> window.right() + shift(window.source())).max().orElseThrow()) * 2);
        advance(game, 25);
        var middle = picture(game, title + "-2-middle");
        int opening = shifted(game, source) * 2;
        advance(game, 275);
        var end = picture(game, title + "-3-end");
        int shown = shifted(game, source);
        game.runOnClient(client -> UiPanelSlide.millis = 0);
        game.waitTicks(1);
        var still = picture(game, title + "-4-still");
        game.runOnClient(client -> UiPanelSlide.millis = UiSlideSource.MILLIS);
        game.runOnClient(client -> client.gui.setScreen(new MapCursor()));
        game.waitTicks(1);
        advance(game, 225);
        var leaving = picture(game, title + "-5-leaving");
        int closing = shifted(game, source) * 2;
        advance(game, 75);
        var gone = picture(game, title + "-6-gone");
        double first = alike(empty, start, strip + 24, still.getWidth(), 0), in = alike(end, middle, 0, right - 24, opening), settled = alike(still, end, 0, still.getWidth(), 0), out = alike(end, leaving, 0, right - 24, closing), after = alike(empty, gone, 0, empty.getWidth(), 0);
        rows.add(String.join("\t", size, name, source.name(), "" + hidden, "" + opening, "" + shown, "" + closing, String.format("%.4f\t%.4f\t%.4f\t%.4f\t%.4f", first, in, settled, out, after)));
        expect(hidden < opening && opening < 0 && shown == 0 && closing < 0, title + ": 자리 " + hidden + " " + opening + " " + shown + " " + closing);
        expect(first > .98, title + ": 시작할 때 원본처럼 화면 밖에 있음 " + first);
        expect(in > .97, title + ": 들어올 때 통째로 움직임 " + in);
        expect(settled > .995, title + ": 다 열리면 움직임이 없을 때와 같음 " + settled);
        expect(out > .97, title + ": 나갈 때 통째로 움직임 " + out);
        expect(after > .98, title + ": 닫히면 남는 것이 없음 " + after);
        expect(shifted(game, source) == Integer.MIN_VALUE, title + ": 닫힌 뒤 기록이 지워짐");
    }
    private static net.minecraft.client.gui.components.AbstractWidget widget(Screen screen, String label) {
        return screen.children().stream().filter(net.minecraft.client.gui.components.AbstractWidget.class::isInstance).map(net.minecraft.client.gui.components.AbstractWidget.class::cast).filter(value -> value.visible && value.getMessage().getString().equals(label)).findFirst().orElseThrow(() -> new AssertionError("No widget " + label));
    }
    private static void press(ClientGameTestContext game, double x, double y) {
        game.getInput().setCursorPos(x * 2, y * 2);
        game.waitTicks(1);
        game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        game.waitTicks(1);
    }
    private static double[] centre(ClientGameTestContext game, String label) {
        return game.computeOnClient(client -> { var widget = widget(client.gui.screen(), label); return new double[]{widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0}; });
    }
    private static boolean closed(ClientGameTestContext game) { return game.computeOnClient(client -> !(client.gui.screen() instanceof UiPanelSlide.SlidePanel)); }
    private static void input(ClientGameTestContext game, String size, Map<String, Runnable> panels) {
        String title = "panel-slide-" + size + "-input";
        map(game);
        game.runOnClient(client -> panels.get("politics").run());
        game.waitTicks(1);
        advance(game, 25);
        var close = centre(game, "×");
        int shift = shifted(game, UiSlideSource.POLITICS);
        press(game, close[0], close[1]);
        expect(!closed(game), title + ": 움직이는 닫기 단추의 멈춘 자리는 눌리지 않음");
        press(game, close[0] + shift, close[1]);
        expect(closed(game), title + ": 움직이는 닫기 단추를 보이는 자리에서 누름");
        expect(shifted(game, UiSlideSource.POLITICS) == shift, title + ": 방향을 바꿔도 자리가 이어짐 " + shift + " " + shifted(game, UiSlideSource.POLITICS));
        game.runOnClient(client -> {
            var pointer = UiPanelSlide.pointer(close[0] + shift, close[1]);
            expect(pointer.x() == close[0] + shift && !pointer.blocked(), title + ": 나가는 패널은 마우스를 받지 않음");
        });
        advance(game, 200);
        int leaving = shifted(game, UiSlideSource.POLITICS);
        game.runOnClient(client -> panels.get("politics").run());
        game.waitTicks(1);
        expect(leaving < shift && shifted(game, UiSlideSource.POLITICS) == leaving, title + ": 다시 열면 나가던 자리에서 이어짐 " + leaving);
        advance(game, 300);
        expect(shifted(game, UiSlideSource.POLITICS) == 0, title + ": 다시 열린 패널이 제자리에 섬");
        game.runOnClient(client -> {
            for (var next : List.of(MenuTab.OFFICER_CORPS, MenuTab.POLITICS)) client.gui.screen().children().stream().filter(child -> child instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().equals(next.label() + " 메뉴"))
                    .map(child -> (net.minecraft.client.gui.components.Button)child).findFirst().orElseThrow().onPress(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_RETURN, 0, 0));
            expect(client.gui.screen() instanceof dev.hoi.client.screen.ScreenMenu screen && screen.selectedTab() == MenuTab.POLITICS, title + ": 한 화면 안에서 두 단추를 이어 누르면 나중 패널이 열림");
        });
        game.waitTicks(1);
        advance(game, 300);
        var tab = centre(game, MenuTab.POLITICS.label() + " 메뉴");
        press(game, tab[0], tab[1]);
        expect(closed(game), title + ": 같은 메뉴 단추를 다시 누르면 닫힘");
        advance(game, 300);
        game.runOnClient(client -> panels.get("production").run());
        game.waitTicks(1);
        advance(game, 300);
        game.getInput().pressKey(InputConstants.KEY_ESCAPE);
        game.waitTicks(1);
        expect(closed(game) && shifted(game, UiSlideSource.PRODUCTION) != Integer.MIN_VALUE, title + ": Esc로 닫아도 미끄러져 나감");
        advance(game, 300);
        game.runOnClient(client -> panels.get("production").run());
        game.waitTicks(1);
        advance(game, 300);
        game.runOnClient(client -> panels.get("logistics").run());
        game.waitTicks(1);
        advance(game, 100);
        int in = shifted(game, UiSlideSource.LOGISTICS), out = shifted(game, UiSlideSource.PRODUCTION);
        expect(in < 0 && out < 0 && out != Integer.MIN_VALUE, title + ": 바꿀 때 두 패널이 함께 움직임 " + in + " " + out);
        picture(game, title + "-switch");
        advance(game, 200);
        game.runOnClient(client -> HudBehindScreenTest.equipmentList());
        game.waitTicks(1);
        advance(game, 1000);
        picture(game, title + "-side-end");
        game.runOnClient(client -> client.gui.setScreen(new MapCursor()));
        game.waitTicks(1);
        advance(game, 200);
        int side = shifted(game, UiSlideSource.EQUIPMENT_LIST), panel = shifted(game, UiSlideSource.PRODUCTION);
        expect(side < panel && panel < 0 && side != Integer.MIN_VALUE, title + ": 옆 창이 패널과 함께 들어감 " + side + " " + panel);
        picture(game, title + "-side-leaving");
        advance(game, 1000);
        awaiting(game, title);
    }
    private static void awaiting(ClientGameTestContext game, String title) {
        game.runOnClient(client -> begin(MenuTab.OFFICER_CORPS));
        game.waitTicks(1);
        advance(game, 100);
        int before = shifted(game, UiSlideSource.OFFICER_CORPS);
        expect(closed(game) && before < 0 && before != Integer.MIN_VALUE, title + ": 서버 답을 기다리지 않고 나오기 시작함 " + before);
        var waiting = picture(game, title + "-awaiting");
        game.runOnClient(client -> { dev.hoi.client.network.NetworkScreens.cancelOpen(); HudBehindScreenTest.panels().get("officers").run(); });
        game.waitTicks(1);
        expect(shifted(game, UiSlideSource.OFFICER_CORPS) == before, title + ": 자료가 와도 움직임을 다시 시작하지 않음");
        advance(game, 200);
        expect(shifted(game, UiSlideSource.OFFICER_CORPS) == 0, title + ": 자료가 온 패널이 제때 섬");
        map(game);
        game.runOnClient(client -> UiSpriteMotionScreenTest.focus());
        advance(game, 1000);
        var focus = picture(game, title + "-awaiting-focus-before");
        game.runOnClient(client -> begin(MenuTab.OFFICER_CORPS));
        game.waitTicks(1);
        advance(game, 100);
        var above = picture(game, title + "-awaiting-focus");
        int right = game.computeOnClient(client -> UiPanelLayout.width(MenuTab.OFFICER_CORPS, client.getWindow().getGuiScaledWidth())) * 2 + shifted(game, UiSlideSource.OFFICER_CORPS) * 2 - 24;
        double drawn = alike(waiting, above, 0, right, 0), hidden = alike(focus, above, 0, right, 0);
        expect(right > 100 && drawn > .9 && hidden < .5, title + ": 국가중점 화면에서도 기다리는 패널이 보임 " + right + " " + drawn + " " + hidden);
        game.runOnClient(client -> dev.hoi.client.network.NetworkScreens.cancelOpen());
        map(game);
    }
    private static void begin(MenuTab tab) {
        try {
            var method = dev.hoi.client.network.NetworkScreens.class.getDeclaredMethod("beginMenu", MenuTab.class);
            method.setAccessible(true);
            method.invoke(null, tab);
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    static double cost(Runnable draw) {
        var spent = new long[400];
        for (int i = 0; i < 700; i++) {
            long before = System.nanoTime();
            draw.run();
            if (i >= 300) spent[i - 300] = System.nanoTime() - before;
        }
        Arrays.sort(spent);
        return spent[spent.length / 2] / 1e6;
    }
    private static void costs(ClientGameTestContext game, String size, String name, Runnable open) {
        map(game);
        game.runOnClient(client -> open.run());
        game.waitTicks(1);
        advance(game, 1000);
        var text = new StringBuilder(size + "\t" + name);
        for (String kind : List.of("before", "still", "moving")) {
            if (kind.equals("moving")) {
                game.runOnClient(client -> client.gui.setScreen(new MapCursor()));
                game.waitTicks(1);
                game.runOnClient(client -> open.run());
                game.waitTicks(1);
                advance(game, 25);
            }
            text.append('\t').append(String.format("%.3f", (double)game.<Double, RuntimeException>computeOnClient(client -> cost(() -> {
                var g = new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0);
                var screen = client.gui.screen();
                Runnable draw = () -> screen.extractRenderState(g, -1, -1, 0);
                dev.hoi.client.ui.hud.HudVisibility.draw(() -> { if (kind.equals("before")) draw.run(); else UiPanelSlide.render(screen, g, draw); });
            }))));
        }
        rows.add("cost\t" + text);
    }
    private static void film(ClientGameTestContext game, Runnable open) {
        map(game);
        game.runOnClient(client -> open.run());
        game.waitTicks(1);
        for (int i = 0; i <= 10; i++) { picture(game, String.format("panel-slide-film-%02d", i)); advance(game, 30); }
        game.runOnClient(client -> client.gui.setScreen(new MapCursor()));
        game.waitTicks(1);
        for (int i = 11; i <= 21; i++) { picture(game, String.format("panel-slide-film-%02d", i)); advance(game, 30); }
    }
    public static void run(ClientGameTestContext game) {
        problems.clear(); rows.clear();
        var panels = game.computeOnClient(client -> HudBehindScreenTest.panels());
        game.runOnClient(client -> {
            UiPanelSlide.clock = time::get; UiPanelSlide.millis = UiSlideSource.MILLIS;
            client.options.guiScale().set(2);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", HudBehindScreenTest.hud()));
        });
        try {
            game.waitTicks(100);
            game.getInput().resizeWindow(2560, 1440);
            game.runOnClient(client -> client.options.guiScale().set(2));
            game.getInput().setCursorPos(2552, 720);
            game.waitTicks(3);
            String name = "2560x1440";
            for (var entry : panels.entrySet())
                try { panel(game, name, entry.getKey(), entry.getValue()); }
                catch (AssertionError | RuntimeException failure) { problems.add(name + " " + entry.getKey() + ": " + failure); }
            input(game, name, panels);
            game.getInput().setCursorPos(2552, 720);
            film(game, panels.get("politics"));
            for (String panel : List.of("politics", "production", "overview-army")) costs(game, name, panel, panels.get(panel));
        } finally {
            try { Files.write(FabricLoader.getInstance().getGameDir().resolve("screenshots/panel-slide.tsv"), rows); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
            game.runOnClient(client -> { settle(); dev.hoi.client.screen.commander.CommanderOverview.requestObserver = null; ClientCampaignHud.accept(HudPayloads.State.HIDDEN); });
            game.setScreen(() -> null);
        }
        if (!problems.isEmpty()) throw new AssertionError(problems.size() + " panel slides differ:\n" + String.join("\n", problems));
    }
}
