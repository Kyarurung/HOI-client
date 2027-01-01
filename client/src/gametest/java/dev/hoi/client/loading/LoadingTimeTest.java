package dev.hoi.client.loading;

import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.ui.hud.HudFrameChecks;
import dev.hoi.protocol.country.CountryHud;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

public final class LoadingTimeTest {
    private static final List<String> MODES = List.of("navy", "air", "supply", "operatives", "raids", "army");
    private static final int TIMES = 10, KEPT = 12;
    private record Sample(double changed, double whole, double uncovered) {}
    private LoadingTimeTest() {}
    private static boolean changed(Minecraft client, String mode) {
        return client.level != null && client.level.dimension().equals(LoadingServerChecks.key(mode));
    }
    private static boolean whole(Minecraft client) {
        var chunks = LoadingMap.chunks(client);
        return chunks.arrived() && chunks.compiled();
    }
    public static void run(ClientGameTestContext game, CountryHud hud) {
        int distance = game.computeOnClient(client -> client.options.renderDistance().get());
        game.getInput().resizeWindow(2560, 1440);
        game.runOnClient(client -> { client.options.guiScale().set(2); client.options.renderDistance().set(10); client.options.broadcastOptions(); });
        LoadingServerChecks.register();
        LoadingServerChecks.onPlayer(game, player -> { LoadingServerChecks.play(player, hud); LoadingServerChecks.move(player, "army"); });
        for (String mode : MODES) LoadingServerChecks.onPlayer(game, player -> {
            var level = player.level().getServer().getLevel(LoadingServerChecks.key(mode));
            for (int x = -KEPT; x <= KEPT; x++) for (int z = -KEPT; z <= KEPT; z++) level.setChunkForced(x, z, true);
        });
        wait(game, "first", client -> changed(client, "army") && whole(client) && !HudFrameChecks.loading(client));
        game.waitTicks(40);
        var samples = new LinkedHashMap<String, List<Sample>>();
        for (int time = 0; time <= TIMES; time++) for (String mode : MODES) {
            String name = mode + " " + time;
            long start = System.nanoTime();
            game.runOnClient(client -> { if (!MapModeHud.request(mode, "", null)) throw new AssertionError("The map must change to " + mode); });
            wait(game, name + " changed", client -> changed(client, mode));
            double changed = (System.nanoTime() - start) / 1e6;
            wait(game, name + " whole", LoadingTimeTest::whole);
            double whole = (System.nanoTime() - start) / 1e6;
            wait(game, name + " uncovered", client -> !HudFrameChecks.loading(client));
            var sample = new Sample(changed, whole, (System.nanoTime() - start) / 1e6);
            if (time == 0) System.out.println("LOADING-TIME warm up " + mode + " " + sample);
            else samples.computeIfAbsent(mode, key -> new ArrayList<>()).add(sample);
            game.waitTicks(20);
        }
        samples.forEach((mode, list) -> System.out.println("LOADING-TIME " + mode + " changed " + middle(list, Sample::changed) + " whole " + middle(list, Sample::whole) + " uncovered " + middle(list, Sample::uncovered)
                + " after whole " + middle(list, sample -> sample.uncovered() - sample.whole())));
        game.runOnClient(client -> { client.options.renderDistance().set(distance); client.options.broadcastOptions(); });
    }
    private static void wait(ClientGameTestContext game, String name, Predicate<Minecraft> done) {
        try {
            game.waitFor(done, 1200);
        } catch (AssertionError failure) {
            throw new AssertionError(name + ": " + game.computeOnClient(client -> client.level == null ? "no level" : client.level.dimension().identifier() + " " + LoadingMap.chunks(client) + " sections " + client.levelRenderer.hasRenderedAllSections()
                    + " player " + client.player.position() + " camera " + client.gameRenderer.mainCamera().position() + " distance " + client.options.getEffectiveRenderDistance() + " screen " + client.gui.screen() + " loading " + HudFrameChecks.loading(client)
                    + " server " + client.getSingleplayerServer().getPlayerList().getPlayers().getFirst().getChunkTrackingView()), failure);
        }
    }
    private static String middle(List<Sample> list, ToDoubleFunction<Sample> part) {
        double[] values = list.stream().mapToDouble(part).sorted().toArray();
        return String.format(Locale.ROOT, "%.0f/%.0f ms", (values[values.length / 2] + values[(values.length - 1) / 2]) / 2, values[values.length - 1]);
    }
}
