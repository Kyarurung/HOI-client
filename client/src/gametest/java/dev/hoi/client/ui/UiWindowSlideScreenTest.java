package dev.hoi.client.ui;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudBehindScreenTest;
import dev.hoi.protocol.hud.HudPayloads;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

public final class UiWindowSlideScreenTest {
    private static final AtomicLong time = new AtomicLong();
    private static final List<String> problems = new ArrayList<>(), rows = new ArrayList<>();
    private static final Map<String, UiSlideSource> WINDOWS = new LinkedHashMap<>();
    static {
        WINDOWS.put("주 정보 패널", UiSlideSource.STATE);
        WINDOWS.put("해역 정보 패널", UiSlideSource.SEA_REGION);
        WINDOWS.put("command/army", UiSlideSource.ARMY_COMMAND);
        WINDOWS.put("command/navy", UiSlideSource.NAVY_COMMAND);
        WINDOWS.put("command/forces", UiSlideSource.NAVAL_FORCES);
        WINDOWS.put("raid/setup", UiSlideSource.RAID_SETUP);
        WINDOWS.put("peace/left", UiSlideSource.PEACE_ACTIONS);
        WINDOWS.put("peace/right", UiSlideSource.PEACE_DEMANDS);
    }
    private UiWindowSlideScreenTest() {}
    private static void advance(ClientGameTestContext game, int millis) {
        game.runOnClient(client -> time.addAndGet(millis * 1_000_000L));
        game.waitTicks(1);
    }
    private static int[] shift(ClientGameTestContext game, String name, UiSlideSource source) {
        return game.computeOnClient(client -> {
            if (!name.contains("/")) return new int[]{UiPanelSlideTest.shift(source, "dx"), UiPanelSlideTest.shift(source, "dy")};
            var moved = UiWindowFade.shift(name);
            return new int[]{moved.x(), moved.y()};
        });
    }
    private static boolean in(UiSlideSource source, BufferedImage shot, int x, int y) {
        int width = shot.getWidth(), height = shot.getHeight();
        return switch (source) {
            case STATE, SEA_REGION -> x < width / 4 && y > height / 2;
            case ARMY_COMMAND, NAVY_COMMAND -> y > height - 260 && y < height - 160 && x > width / 2 - 200 && x < width / 2 + 200;
            case NAVAL_FORCES -> x < 440 && y > 120 && y < height / 2;
            case RAID_SETUP -> x < 240 && y > height / 2 - 190 && y < height / 2 + 240;
            case PEACE_ACTIONS -> x < width / 8 && y > height / 8;
            default -> x > width * 7 / 8 && y > height / 8;
        };
    }
    private static double alike(UiSlideSource source, BufferedImage without, BufferedImage rest, BufferedImage moved, int dx, int dy) {
        int all = 0, held = 0;
        for (int y = 0; y < rest.getHeight(); y += 2) for (int x = 0; x < rest.getWidth(); x += 2) {
            int tx = x + dx, ty = y + dy;
            if (!in(source, rest, x, y) || same(without, x, y, rest, x, y) || tx < 0 || ty < 0 || tx >= rest.getWidth() || ty >= rest.getHeight()) continue;
            all++;
            if (same(rest, x, y, moved, tx, ty)) held++;
        }
        return all < 200 ? Double.NaN : held / (double)all;
    }
    private static boolean same(BufferedImage first, int x, int y, BufferedImage second, int tx, int ty) {
        for (int bits = 0; bits < 24; bits += 8) if (Math.abs((first.getRGB(x, y) >> bits & 255) - (second.getRGB(tx, ty) >> bits & 255)) > 14) return false;
        return true;
    }
    private static void window(ClientGameTestContext game, String size, String name, UiSlideSource source, List<Runnable> scene) {
        String title = "window-slide-" + size + "-" + source.name().toLowerCase(java.util.Locale.ROOT);
        game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); client.gui.setScreen(new MapCursor()); });
        game.waitTicks(1);
        advance(game, 1000);
        game.runOnClient(client -> scene.getFirst().run());
        game.waitTicks(1);
        advance(game, 1000);
        advance(game, 1000);
        var without = UiPanelSlideTest.picture(game, title + "-0-closed");
        game.runOnClient(client -> scene.get(1).run());
        game.waitTicks(1);
        var start = shift(game, name, source);
        UiPanelSlideTest.picture(game, title + "-1-start");
        advance(game, 60);
        var entering = shift(game, name, source);
        var in = UiPanelSlideTest.picture(game, title + "-2-entering");
        advance(game, 1000);
        var rest = shift(game, name, source);
        var shown = UiPanelSlideTest.picture(game, title + "-3-open");
        game.runOnClient(client -> scene.getLast().run());
        if (scene.size() == 2) game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); client.gui.setScreen(new MapCursor()); });
        game.waitTicks(1);
        advance(game, 200);
        UiPanelSlideTest.picture(game, title + "-4-leaving");
        advance(game, 1000);
        var gone = UiPanelSlideTest.picture(game, title + "-5-gone");
        double moved = alike(source, without, shown, in, entering[0] * 2, entering[1] * 2), left = alike(source, without, shown, gone, 0, 0);
        rows.add(String.join("\t", size, name, java.util.Arrays.toString(start), java.util.Arrays.toString(entering), java.util.Arrays.toString(rest), String.format("%.4f\t%.4f", moved, left)));
        int farX = Math.abs(source.hiddenX() - source.shownX()), farY = Math.abs(source.hiddenY() - source.shownY());
        expect((farX == 0 || start[0] != 0) && (farY == 0 || start[1] != 0), title + ": 밖에서 시작 " + java.util.Arrays.toString(start));
        expect(Math.hypot(entering[0], entering[1]) < Math.hypot(start[0], start[1]) * .6 && Math.hypot(entering[0], entering[1]) > 0, title + ": 들어오는 중 " + java.util.Arrays.toString(entering));
        expect(rest[0] == 0 && rest[1] == 0, title + ": 제자리에 섬 " + java.util.Arrays.toString(rest));
        if (source != UiSlideSource.ARMY_COMMAND) expect(moved > .93, title + ": 통째로 움직임 " + moved);
        expect(left < .35, title + ": 닫히면 남지 않음 " + left);
    }
    private static void expect(boolean held, String message) { if (!held) problems.add(message); }
    private static void film(ClientGameTestContext game, List<Runnable> scene) {
        game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); scene.getFirst().run(); });
        game.waitTicks(1);
        advance(game, 1000);
        game.runOnClient(client -> scene.get(1).run());
        game.waitTicks(1);
        for (int i = 0; i <= 10; i++) { UiPanelSlideTest.picture(game, String.format("window-slide-film-%02d", i)); advance(game, 30); }
        game.runOnClient(client -> scene.getLast().run());
        game.waitTicks(1);
        for (int i = 11; i <= 21; i++) { UiPanelSlideTest.picture(game, String.format("window-slide-film-%02d", i)); advance(game, 30); }
    }
    public static void run(ClientGameTestContext game) {
        problems.clear(); rows.clear();
        var scenes = game.computeOnClient(client -> { var all = HudBehindScreenTest.windows(); all.putAll(HudBehindScreenTest.parts()); return all; });
        game.runOnClient(client -> {
            UiPanelSlide.clock = time::get; UiPanelSlide.millis = UiSlideSource.MILLIS;
            client.options.guiScale().set(2);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", HudBehindScreenTest.hud()));
        });
        try {
            game.waitTicks(100);
            for (int[] size : new int[][]{{2560, 1440}, {1280, 720}}) {
                game.getInput().resizeWindow(size[0], size[1]);
                game.runOnClient(client -> client.options.guiScale().set(2));
                game.waitTicks(3);
                String name = size[0] + "x" + size[1];
                for (var entry : WINDOWS.entrySet())
                    try { window(game, name, entry.getKey(), entry.getValue(), scenes.get(entry.getKey())); }
                    catch (AssertionError | RuntimeException failure) { problems.add(name + " " + entry.getKey() + ": " + failure); }
                if (size[0] == 2560) film(game, scenes.get("command/navy"));
            }
        } finally {
            try { Files.write(FabricLoader.getInstance().getGameDir().resolve("screenshots/window-slide.tsv"), rows); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
            game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); dev.hoi.client.screen.peace.PeaceScreen.reset(); UiPanelSlideTest.settle(); ClientCampaignHud.accept(HudPayloads.State.HIDDEN); });
            game.setScreen(() -> null);
        }
        if (!problems.isEmpty()) throw new AssertionError(problems.size() + " window slides differ:\n" + String.join("\n", problems));
    }
}
