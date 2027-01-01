package dev.hoi.client.loading;

import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.ui.hud.HudFrameChecks;
import dev.hoi.protocol.country.CountryHud;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

public final class LoadingTimeTest {
    private static final List<String> MODES = List.of("navy", "air", "supply", "operatives", "raids", "army");
    private static final int TIMES = 10;
    private record Sample(double seen, double whole, int seenFrames, int wholeFrames) {}
    private LoadingTimeTest() {}
    private static boolean seen(Minecraft client, String mode) {
        return client.level != null && client.level.dimension().equals(LoadingServerChecks.key(mode)) && !HudFrameChecks.loading(client);
    }
    private static boolean whole(Minecraft client) {
        var chunks = LoadingMap.chunks(client);
        return chunks.arrived() && chunks.compiled();
    }
    public static void run(ClientGameTestContext game, CountryHud hud) {
        int distance = game.computeOnClient(client -> client.options.renderDistance().get());
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(client -> { client.options.guiScale().set(2); client.options.renderDistance().set(10); });
        LoadingServerChecks.register();
        LoadingServerChecks.onPlayer(game, player -> { LoadingServerChecks.play(player, hud); LoadingServerChecks.move(player, "army"); });
        game.waitFor(client -> seen(client, "army") && whole(client));
        game.waitTicks(40);
        var samples = new LinkedHashMap<String, List<Sample>>();
        for (int time = 0; time < TIMES; time++) for (String mode : MODES) {
            long start = System.nanoTime();
            game.runOnClient(client -> { if (!MapModeHud.request(mode, "", null)) throw new AssertionError("The map must change to " + mode); });
            int frames = game.waitFor(client -> seen(client, mode));
            double seen = (System.nanoTime() - start) / 1e6;
            int more = game.waitFor(LoadingTimeTest::whole);
            samples.computeIfAbsent(mode, key -> new ArrayList<>()).add(new Sample(seen, (System.nanoTime() - start) / 1e6, frames, frames + more));
            game.waitTicks(20);
        }
        samples.forEach((mode, list) -> System.out.println(String.format(Locale.ROOT, "LOADING-TIME %s seen %.0f/%.0f ms %d/%d ticks whole %.0f/%.0f ms %d/%d ticks", mode,
                middle(list.stream().mapToDouble(Sample::seen).toArray()), list.stream().mapToDouble(Sample::seen).max().orElseThrow(),
                (int)middle(list.stream().mapToDouble(Sample::seenFrames).toArray()), list.stream().mapToInt(Sample::seenFrames).max().orElseThrow(),
                middle(list.stream().mapToDouble(Sample::whole).toArray()), list.stream().mapToDouble(Sample::whole).max().orElseThrow(),
                (int)middle(list.stream().mapToDouble(Sample::wholeFrames).toArray()), list.stream().mapToInt(Sample::wholeFrames).max().orElseThrow())));
        game.runOnClient(client -> client.options.renderDistance().set(distance));
    }
    private static double middle(double[] values) {
        java.util.Arrays.sort(values);
        return (values[values.length / 2] + values[(values.length - 1) / 2]) / 2;
    }
}
