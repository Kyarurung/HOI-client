package dev.hoi.client.ui;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.ScreenKoreanMusic;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudBehindScreenTest;
import dev.hoi.client.ui.hud.HudVisibility;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

public final class UiWindowFadeScreenTest {
    private static final AtomicLong time = new AtomicLong();
    private static double cursorX, cursorY;
    private static final List<String> problems = new ArrayList<>(), rows = new ArrayList<>();
    private static final String OVER_FOCUS = "국가중점 화면 + 음악 창";
    private static final Map<String, Integer> WINDOWS = new LinkedHashMap<>();
    static {
        WINDOWS.put("정치 패널 + 연구 완료 알림", 200);
        WINDOWS.put("정치 패널 + 무기 대여 요청 알림", 200);
        WINDOWS.put("정치 패널 + 외교 제안", 200);
        WINDOWS.put("정치 패널 + 평화 회담 알림", 200);
        WINDOWS.put("정치 패널 + 사단 해산 확인", 200);
        WINDOWS.put("정치 패널 + 음악 창", 200);
        WINDOWS.put(OVER_FOCUS, 200);
        WINDOWS.put("지도 + 세계 긴장도 창", 200);
        WINDOWS.put("모병 패널 + 사단 설계 창", 500);
        WINDOWS.put("생산 패널 + 장비 설계 창", 500);
        WINDOWS.put("장교단 패널 + 지휘관 명단", 500);
        WINDOWS.put("장교단 패널 + 포획된 지휘관 창", 500);
        WINDOWS.put("정보기관 패널 + 공작원 모집 창", 500);
        WINDOWS.put("지도 + 지휘관 특성 창", 500);
        WINDOWS.put("지도 + 야전장교 명단", 500);
        WINDOWS.put("지도 + 전투 기록 창", 400);
        WINDOWS.put("지도 + 함선 창", 300);
        WINDOWS.put("지도 + 사단 창", 300);
        WINDOWS.put("정치 패널 + 사건 창", 0);
        WINDOWS.put("외교 패널 + 무기 대여 창", 0);
        WINDOWS.put("지도 + 사단 편제 변경 창", 0);
    }
    private UiWindowFadeScreenTest() {}
    private static void advance(ClientGameTestContext game, int millis) {
        game.runOnClient(client -> time.addAndGet(millis * 1_000_000L));
        rest(game);
    }
    private static void rest(ClientGameTestContext game) {
        game.runOnClient(client -> client.mouseHandler.releaseMouse());
        game.getInput().setCursorPos(cursorX, cursorY);
        game.waitTicks(1);
    }
    private static double strength(BufferedImage without, BufferedImage with, BufferedImage shown) {
        double moved = 0, whole = 0;
        for (int y = 0; y < shown.getHeight(); y += 3) for (int x = 0; x < shown.getWidth(); x += 3) for (int bits = 0; bits < 24; bits += 8) {
            int from = without.getRGB(x, y) >> bits & 255, full = (with.getRGB(x, y) >> bits & 255) - from;
            if (Math.abs(full) < 48) continue;
            moved += ((shown.getRGB(x, y) >> bits & 255) - from) * Math.signum(full);
            whole += Math.abs(full);
        }
        return whole < 48 * 400 ? Double.NaN : moved / whole;
    }
    private static double kept(BufferedImage without, BufferedImage with, BufferedImage shown) {
        int all = 0, held = 0;
        for (int y = 0; y < shown.getHeight(); y += 3) for (int x = 0; x < shown.getWidth(); x += 3) {
            if (!near(without.getRGB(x, y), with.getRGB(x, y), 8)) continue;
            all++;
            if (near(without.getRGB(x, y), shown.getRGB(x, y), 32)) held++;
        }
        return all == 0 ? 1 : held / (double)all;
    }
    private static boolean near(int first, int second, int range) {
        for (int bits = 0; bits < 24; bits += 8) if (Math.abs((first >> bits & 255) - (second >> bits & 255)) > range) return false;
        return true;
    }
    private static void close(ClientGameTestContext game, List<Runnable> scene) {
        game.runOnClient(client -> { if (scene.size() > 2) scene.getLast().run(); else { HudBehindScreenTest.closeWindows(); scene.getFirst().run(); } });
        rest(game);
    }
    private static void window(ClientGameTestContext game, String size, int index, String name, List<Runnable> scene, int millis) {
        String title = "window-fade-" + size + "-" + String.format("%02d", index);
        game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); client.gui.setScreen(new MapCursor()); });
        advance(game, 1000);
        game.runOnClient(client -> scene.getFirst().run());
        game.waitTicks(1);
        advance(game, 1000);
        advance(game, 1000);
        var without = UiPanelSlideTest.picture(game, title + "-0-closed");
        game.runOnClient(client -> scene.get(1).run());
        rest(game);
        int step = millis == 500 ? 90 : millis > 200 ? 70 : 50;
        var shots = new LinkedHashMap<String, BufferedImage>();
        shots.put("start", UiPanelSlideTest.picture(game, title + "-1-start"));
        advance(game, step);
        shots.put("half", UiPanelSlideTest.picture(game, title + "-2-half"));
        advance(game, 1000);
        var with = UiPanelSlideTest.picture(game, title + "-3-open");
        close(game, scene);
        shots.put("leave", UiPanelSlideTest.picture(game, title + "-4-leave"));
        advance(game, step);
        shots.put("leaving", UiPanelSlideTest.picture(game, title + "-5-leaving"));
        advance(game, 1000);
        shots.put("gone", UiPanelSlideTest.picture(game, title + "-6-gone"));
        var seen = new LinkedHashMap<String, Double>();
        shots.forEach((key, shot) -> seen.put(key, strength(without, with, shot)));
        var behind = new LinkedHashMap<String, Double>();
        shots.forEach((key, shot) -> behind.put(key, kept(without, with, shot)));
        behind.forEach((key, value) -> { if (value < .97) problems.add(title + " " + name + " " + key + ": 뒤 화면이 그대로가 아님 " + String.format("%.3f", value)); });
        rows.add(size + "\t" + index + "\t" + name + "\t" + millis + "\t" + seen + "\t" + behind);
        if (seen.get("half").isNaN()) { problems.add(title + " " + name + ": 창이 안 보임"); return; }
        double half = millis == 0 ? 1 : UiWindowFade.alpha(0, true, step * 1_000_000L, millis);
        expect(title, name, seen, "start", millis == 0 ? 1 : 0, .06, .06);
        expect(title, name, seen, "half", half, .08, layered(half));
        expect(title, name, seen, "leave", millis == 0 ? 0 : 1, .06, .06);
        expect(title, name, seen, "leaving", millis == 0 ? 0 : 1 - half, .08, layered(millis == 0 ? 0 : 1 - half));
        expect(title, name, seen, "gone", 0, .03, .03);
    }
    private static double layered(double alpha) { return 1 - Math.pow(1 - alpha, 3) - alpha + .05; }
    private static void expect(String title, String name, Map<String, Double> seen, String key, double wanted, double less, double more) {
        double value = seen.get(key);
        if (value < wanted - less || value > wanted + more) problems.add(title + " " + name + " " + key + ": " + String.format("%.3f, 기준 %.3f", value, wanted));
    }
    private static void costs(ClientGameTestContext game, String size, String name, List<Runnable> scene) {
        var text = new StringBuilder("cost\t" + size + "\t" + name);
        for (String kind : List.of("before", "still", "fading")) {
            game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); client.gui.setScreen(new MapCursor()); });
            advance(game, 1000);
            game.runOnClient(client -> { scene.getFirst().run(); scene.get(1).run(); });
            game.waitTicks(1);
            advance(game, kind.equals("fading") ? 30 : 1000);
            text.append('\t').append(String.format("%.3f", (double)game.<Double, RuntimeException>computeOnClient(client -> UiPanelSlideTest.cost(() -> {
                var g = new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0);
                var screen = client.gui.screen();
                Runnable draw = () -> screen.extractRenderState(g, -1, -1, 0);
                HudVisibility.draw(() -> { if (kind.equals("before")) draw.run(); else UiPanelSlide.render(screen, g, draw); });
            }))));
        }
        rows.add(text.toString());
    }
    private static void film(ClientGameTestContext game, List<Runnable> scene) {
        game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); scene.getFirst().run(); });
        game.waitTicks(1);
        advance(game, 1000);
        game.runOnClient(client -> scene.get(1).run());
        rest(game);
        for (int i = 0; i <= 8; i++) { UiPanelSlideTest.picture(game, String.format("window-fade-film-%02d", i)); advance(game, 20); }
        close(game, scene);
        for (int i = 9; i <= 17; i++) { UiPanelSlideTest.picture(game, String.format("window-fade-film-%02d", i)); advance(game, 20); }
    }
    public static void run(ClientGameTestContext game) {
        problems.clear(); rows.clear();
        var scenes = game.computeOnClient(client -> { var all = HudBehindScreenTest.windows(); all.put(OVER_FOCUS, List.of(UiSpriteMotionScreenTest::focus, () -> client.gui.setScreen(new ScreenKoreanMusic(client.gui.screen())))); return all; });
        game.runOnClient(client -> {
            UiPanelSlide.clock = time::get; UiPanelSlide.millis = UiSlideSource.MILLIS;
            client.options.guiScale().set(2);
            ClientCampaignHud.accept(HudPayloads.State.of("KOR", HudBehindScreenTest.hud()));
        });
        try {
            game.waitTicks(100);
            game.getInput().resizeWindow(2560, 1440);
            game.runOnClient(client -> client.options.guiScale().set(2));
            cursorX = 2552; cursorY = 720;
            game.waitTicks(3);
            String name = "2560x1440";
            int index = 0;
            for (var entry : WINDOWS.entrySet())
                try { window(game, name, index++, entry.getKey(), scenes.get(entry.getKey()), entry.getValue()); }
                catch (AssertionError | RuntimeException failure) { problems.add(name + " " + entry.getKey() + ": " + failure); }
            film(game, scenes.get("장교단 패널 + 지휘관 명단"));
            for (String window : List.of("장교단 패널 + 지휘관 명단", "모병 패널 + 사단 설계 창", "정치 패널 + 외교 제안")) costs(game, name, window, scenes.get(window));
        } finally {
            try { Files.write(FabricLoader.getInstance().getGameDir().resolve("screenshots/window-fade.tsv"), rows); }
            catch (IOException failure) { throw new UncheckedIOException(failure); }
            game.runOnClient(client -> { HudBehindScreenTest.closeWindows(); UiPanelSlideTest.settle(); ClientCampaignHud.accept(HudPayloads.State.HIDDEN); });
            game.setScreen(() -> null);
        }
        if (!problems.isEmpty()) throw new AssertionError(problems.size() + " window fades differ:\n" + String.join("\n", problems));
    }
}
