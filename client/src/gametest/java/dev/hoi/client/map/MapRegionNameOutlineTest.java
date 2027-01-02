package dev.hoi.client.map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.hoi.client.loading.LoadingScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MapRegionNameOutlineTest {
    private static final Map<String, String> REGIONS = new LinkedHashMap<>();
    static {
        REGIONS.put("77", "황해"); REGIONS.put("79", "동해"); REGIONS.put("72", "믈라카 해협"); REGIONS.put("154", "일본 열도");
    }
    public static void run(ClientGameTestContext context) {
        JsonObject scenes;
        try (var input = MapRegionNameOutlineTest.class.getResourceAsStream("/region-names-client-scene.json")) {
            if (input == null) throw new AssertionError("Region name fixture missing");
            scenes = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        var failures = new ArrayList<String>();
        int distance = context.computeOnClient(c -> c.options.renderDistance().get());
        int fov = context.computeOnClient(c -> c.options.fov().get());
        context.getInput().resizeWindow(1920, 1080);
        try (var world = context.worldBuilder().adjustSettings(settings -> settings.setGameMode(
                net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
            var server = world.getServer();
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("time set day"); server.runCommand("weather clear"); server.runCommand("gamemode spectator @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            context.setScreen(() -> null);
            context.runOnClient(c -> { c.options.renderDistance().set(12); c.options.fov().set(70); c.options.guiScale().set(2); c.options.broadcastOptions(); });
            for (var region : REGIONS.entrySet()) {
                var scene = scenes.getAsJsonObject(region.getKey());
                if (!scene.get("name").getAsString().equals(region.getValue())) throw new AssertionError("Region " + region.getKey() + " is " + scene.get("name"));
                int width = scene.get("width").getAsInt(), depth = scene.get("depth").getAsInt();
                double normal = Math.max(depth * .95, width * .6);
                server.runCommand("execute in hoi:atlas_distant_test run worldborder center " + width / 2.0 + " " + depth / 2.0);
                server.runCommand("execute as @a in hoi:atlas_distant_test run tp @s " + width / 2.0 + " " + (66 + normal) + " " + depth / 2.0 + " 180 90");
                context.waitFor(c -> c.level != null && MapCountryNameVisibility.atlas(c.level));
                context.waitFor(c -> !LoadingScreen.shown(), 400);
                context.waitTicks(20);
                server.runCommand("kill @e[type=minecraft:text_display]");
                for (int y = 65; y <= 67; y++) server.runCommand("execute in hoi:atlas_distant_test run fill 0 " + y + " 0 127 " + y + " 127 minecraft:air strict");
                for (var entry : scene.getAsJsonArray("runs")) {
                    var row = entry.getAsJsonArray(); int y = row.get(3).getAsInt(), z = row.get(2).getAsInt();
                    server.runCommand("execute in hoi:atlas_distant_test run fill " + row.get(0).getAsInt() + " " + y + " " + z + " " + row.get(1).getAsInt() + " " + y + " " + z + " " + row.get(4).getAsString() + " strict");
                }
                var names = scene.getAsJsonArray("names");
                for (var entry : names) {
                    var row = entry.getAsJsonArray();
                    server.runCommand("execute in hoi:atlas_distant_test run summon minecraft:text_display " + row.get(0).getAsDouble() + " " + row.get(1).getAsDouble() + " " + row.get(2).getAsDouble() + " " + row.get(3));
                }
                var first = names.get(0).getAsJsonArray();
                double scale = first.get(3).getAsJsonObject().getAsJsonObject("transformation").getAsJsonArray("scale").get(0).getAsDouble();
                String shot = "region-name-outline-" + region.getKey() + "-";
                failures.addAll(MapCountryNameOutlineTest.view(context, server::runCommand, scene, shot + "far", width / 2.0, depth / 2.0, normal * 1.35));
                failures.addAll(MapCountryNameOutlineTest.view(context, server::runCommand, scene, shot + "normal", width / 2.0, depth / 2.0, normal));
                failures.addAll(MapCountryNameOutlineTest.view(context, server::runCommand, scene, shot + "near", first.get(0).getAsDouble(), first.get(2).getAsDouble(), Math.min(normal * .7, scale * 1.8)));
            }
            server.runCommand("kill @e[type=minecraft:text_display]");
            if (!failures.isEmpty()) throw new AssertionError("Region names are not visible or have an added edge: " + failures);
        } finally {
            context.runOnClient(c -> { c.options.renderDistance().set(distance); c.options.fov().set(fov); });
            context.getInput().resizeWindow(1400, 1000);
        }
    }
    private MapRegionNameOutlineTest() {}
}
