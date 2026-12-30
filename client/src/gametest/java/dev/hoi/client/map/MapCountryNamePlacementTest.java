package dev.hoi.client.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class MapCountryNamePlacementTest {
    public static void run(ClientGameTestContext context) {
        JsonObject scenes;
        try (var input = MapCountryNamePlacementTest.class.getResourceAsStream("/country-names-client-scene.json")) {
            if (input == null) throw new AssertionError("Country name placement fixture missing");
            scenes = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        var order = scenes.keySet();
        if (!order.containsAll(List.of("bangladesh", "korea", "southeast-asia", "sri-lanka"))) throw new AssertionError("Missing country name scenes: " + order);
        int clearWidth = 0, clearDepth = 0;
        for (String name : order) {
            var scene = scenes.getAsJsonObject(name);
            if (scene.getAsJsonArray("names").isEmpty()) throw new AssertionError("Missing country name scene: " + name);
            clearWidth = Math.max(clearWidth, scene.get("width").getAsInt()); clearDepth = Math.max(clearDepth, scene.get("depth").getAsInt());
        }
        var missing = new ArrayList<String>();
        int distance = context.computeOnClient(c -> c.options.renderDistance().get());
        int fov = context.computeOnClient(c -> c.options.fov().get());
        context.getInput().resizeWindow(1400, 1000);
        try (var world = context.worldBuilder().adjustSettings(settings -> settings.setGameMode(
                net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
            var server = world.getServer();
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("time set day"); server.runCommand("weather clear"); server.runCommand("gamemode spectator @a");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            context.setScreen(() -> null);
            context.runOnClient(c -> { c.options.renderDistance().set(12); c.options.fov().set(70); c.options.guiScale().set(2); c.options.broadcastOptions(); });
            for (String name : order) {
                var scene = scenes.getAsJsonObject(name);
                int width = scene.get("width").getAsInt(), depth = scene.get("depth").getAsInt();
                double height = 68 + Math.max(depth * .95, width * .6);
                server.runCommand("execute in hoi:atlas_distant_test run worldborder center " + width / 2.0 + " " + depth / 2.0);
                server.runCommand("execute as @a in hoi:atlas_distant_test run tp @s " + width / 2.0 + " " + height + " " + depth / 2.0 + " 180 90");
                context.waitFor(c -> c.level != null && MapCountryNameVisibility.atlas(c.level));
                context.waitTicks(20);
                server.runCommand("kill @e[type=minecraft:text_display]");
                for (int y = 65; y <= 67; y++) for (int x = 0; x < clearWidth; x += 128) for (int z = 0; z < clearDepth; z += 128)
                    server.runCommand("execute in hoi:atlas_distant_test run fill " + x + " " + y + " " + z + " " + Math.min(clearWidth - 1, x + 127) + " " + y + " " + Math.min(clearDepth - 1, z + 127) + " minecraft:air strict");
                var runs = scene.getAsJsonArray("runs");
                for (var entry : runs) {
                    var row = entry.getAsJsonArray(); int y = row.get(3).getAsInt(), z = row.get(2).getAsInt();
                    server.runCommand("execute in hoi:atlas_distant_test run fill " + row.get(0).getAsInt() + " " + y + " " + z + " " + row.get(1).getAsInt() + " " + y + " " + z + " " + row.get(4).getAsString() + " strict");
                }
                var names = scene.getAsJsonArray("names");
                var plain = new BufferedImage[2];
                for (boolean labelled : new boolean[]{false, true}) {
                    server.runCommand("kill @e[type=minecraft:text_display]");
                    if (labelled) for (var entry : names) {
                        var row = entry.getAsJsonArray();
                        server.runCommand("execute in hoi:atlas_distant_test run summon minecraft:text_display " + row.get(0).getAsDouble() + " " + row.get(1).getAsDouble() + " " + row.get(2).getAsDouble() + " " + row.get(3));
                    }
                    int[][] windows = {{1920, 1080}, {2560, 1440}};
                    for (int w = 0; w < windows.length; w++) {
                        int[] window = windows[w];
                        context.getInput().resizeWindow(window[0], window[1]);
                        context.waitTicks(40);
                        context.runOnClient(c -> { if (c.getWindow().getGuiScale() != 2) throw new AssertionError("Country name capture requires GUI scale 2"); });
                        String shot = "hoi-country-names-" + name + (labelled ? "-names-" : "-") + window[0] + "x" + window[1] + "-gui2";
                        var frame = read(context.takeScreenshot(shot));
                        if (!labelled) plain[w] = frame;
                        else {
                            var letters = context.computeOnClient(c -> letters(c, names, window));
                            var glyphs = letters.stream().filter(glyph -> glyph.height() >= 4).toList();
                            var small = letters.stream().filter(glyph -> glyph.height() < 4).map(Glyph::text).toList();
                            System.out.println("HOI_COUNTRY_NAME_LETTERS " + shot + " judged=" + glyphs.size() + " smaller=" + small.size() + " " + small);
                            if (glyphs.size() * 2 < names.size()) throw new AssertionError(shot + ": only " + glyphs.size() + " of " + names.size() + " letters are large enough to judge");
                            var before = plain[w]; var hidden = glyphs.stream().filter(glyph -> !lit(before, frame, glyph)).toList();
                            if (!hidden.isEmpty()) missing.add(shot + ": " + hidden.size() + " of " + glyphs.size() + " " + hidden);
                        }
                        var frames = new long[240];
                        for (int i = 0; i < frames.length; i++) { context.waitTick(); frames[i] = context.computeOnClient(c -> c.getFrameTimeNs()); }
                        double mean = Arrays.stream(frames).average().orElseThrow() / 1e6;
                        Arrays.sort(frames);
                        String line = String.format(Locale.ROOT, "%s frames=%d mean=%.3f median=%.3f p95=%.3f p99=%.3f max=%.3f ms runs=%d glyphs=%d%n", shot, frames.length, mean,
                                frames[frames.length / 2] / 1e6, frames[(int)Math.ceil(frames.length * .95) - 1] / 1e6, frames[(int)Math.ceil(frames.length * .99) - 1] / 1e6, frames[frames.length - 1] / 1e6,
                                runs.size(), labelled ? names.size() : 0);
                        System.out.print("HOI_COUNTRY_NAME_FRAME_TIME " + line);
                        try { Files.writeString(Path.of("hoi-country-name-frame-times.txt"), line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
                        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
                    }
                }
                if (name.equals("southeast-asia")) missing.addAll(MapCountryNameOutlineTest.run(context, server::runCommand, scene));
            }
            server.runCommand("kill @e[type=minecraft:text_display]");
            if (!missing.isEmpty()) throw new AssertionError("Country name letters are not visible or not outlined: " + missing);
        } finally {
            context.runOnClient(c -> { c.options.renderDistance().set(distance); c.options.fov().set(fov); });
            context.getInput().resizeWindow(1400, 1000);
        }
    }
    record Glyph(String text, int x, int y, int radius, double height) {}
    static List<Glyph> letters(Minecraft client, JsonArray names, int[] window) {
        var camera = client.gameRenderer.mainCamera(); var eye = camera.position();
        var projection = camera.getViewRotationProjectionMatrix(new Matrix4f()); var result = new ArrayList<Glyph>();
        for (var entry : names) {
            var row = entry.getAsJsonArray(); var display = row.get(3).getAsJsonObject();
            String text = display.getAsJsonObject("text").get("text").getAsString();
            if (text.isBlank()) continue;
            double scale = display.getAsJsonObject("transformation").getAsJsonArray("scale").get(0).getAsDouble();
            var center = new Vector3f((float)(row.get(0).getAsDouble() - eye.x), (float)(row.get(1).getAsDouble() - eye.y), (float)(row.get(2).getAsDouble() - eye.z));
            var edge = projection.transformProject(new Vector3f(center).add((float)(scale * .1), 0, 0)); projection.transformProject(center);
            double radius = Math.abs(edge.x - center.x) * window[0] / 2;
            result.add(new Glyph(text, (int)((center.x + 1) * window[0] / 2), (int)((1 - center.y) * window[1] / 2), Math.max(3, (int)radius), radius * 2.5));
        }
        return result;
    }
    private static boolean lit(BufferedImage plain, BufferedImage labelled, Glyph glyph) {
        int count = 0, edge = 0, side = glyph.radius() * 2 + 1;
        for (int y = Math.max(0, glyph.y() - glyph.radius()); y <= Math.min(plain.getHeight() - 1, glyph.y() + glyph.radius()); y++)
            for (int x = Math.max(0, glyph.x() - glyph.radius()); x <= Math.min(plain.getWidth() - 1, glyph.x() + glyph.radius()); x++) {
                int change = darkest(labelled.getRGB(x, y)) - darkest(plain.getRGB(x, y));
                if (change > 40) count++; else if (change < -20) edge++;
            }
        return (glyph.height() < 5 && count > 0 ? count + edge : count) * 20 >= side * side;
    }
    private static int darkest(int rgb) { return Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)); }
    static BufferedImage read(Path path) {
        try { return javax.imageio.ImageIO.read(path.toFile()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    private MapCountryNamePlacementTest() {}
}
