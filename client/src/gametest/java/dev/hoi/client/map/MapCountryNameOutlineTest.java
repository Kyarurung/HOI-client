package dev.hoi.client.map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;

final class MapCountryNameOutlineTest {
    private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    static List<String> run(ClientGameTestContext context, Consumer<String> command, JsonObject scene) {
        int width = scene.get("width").getAsInt(), depth = scene.get("depth").getAsInt();
        double normal = Math.max(depth * .95, width * .6);
        var small = StreamSupport.stream(scene.getAsJsonArray("labels").spliterator(), false).map(JsonElement::getAsJsonObject)
                .filter(label -> label.get("tag").getAsString().equals("SIG")).findFirst().orElseThrow();
        double scale = small.get("scale").getAsDouble();
        var failures = new ArrayList<String>();
        failures.addAll(view(context, command, scene, "country-names-outline-far", width / 2.0, depth / 2.0, normal * 1.35, 110, .9));
        failures.addAll(view(context, command, scene, "country-names-outline-normal", width / 2.0, depth / 2.0, normal, 110, .9));
        failures.addAll(view(context, command, scene, "country-names-outline-near-singapore", small.get("x").getAsDouble(), small.get("z").getAsDouble(), scale * 1.8, 110, .9));
        return failures;
    }
    static List<String> view(ClientGameTestContext context, Consumer<String> command, JsonObject scene, String view, double x, double z, double height, int black, double share) {
        int[] window = {1920, 1080}, white = new int[4], dark = new int[4];
        var failures = new ArrayList<String>();
        context.getInput().resizeWindow(window[0], window[1]);
        for (int step = 0; step < white.length; step++) {
            command.accept("execute as @a in hoi:atlas_distant_test run tp @s " + x + " " + (66 + height * (1 + step * .004)) + " " + z + " 180 90");
            context.waitTicks(step == 0 ? 40 : 6);
            String shot = "hoi-" + view + "-" + step + "-1920x1080-gui2";
            var frame = MapCountryNamePlacementTest.read(context.takeScreenshot(shot));
            var glyphs = context.computeOnClient(c -> MapCountryNamePlacementTest.letters(c, scene.getAsJsonArray("names"), window)).stream().filter(glyph -> glyph.height() >= 4).toList();
            int[] ends = new int[4], edged = new int[4];
            var letters = new boolean[window[0] * window[1]];
            for (var glyph : glyphs) {
                int radius = (int)Math.ceil(glyph.radius() * 1.6);
                for (int py = Math.max(80, glyph.y() - radius); py < Math.min(window[1] - 4, glyph.y() + radius); py++)
                    for (int px = Math.max(4, glyph.x() - radius); px < Math.min(window[0] - 4, glyph.x() + radius); px++) letters[py * window[0] + px] = true;
            }
            for (int i = 0; i < letters.length; i++) {
                if (!letters[i]) continue;
                int px = i % window[0], py = i / window[0];
                if (high(frame, px, py) < black) dark[step]++;
                if (!light(frame, px, py)) continue;
                white[step]++;
                for (int side = 0; side < 4; side++) {
                    int dx = SIDES[side][0], dy = SIDES[side][1];
                    if (light(frame, px + dx, py + dy) || light(frame, px + 2 * dx, py + 2 * dy) || light(frame, px + 3 * dx, py + 3 * dy)) continue;
                    ends[side]++;
                    if (edged(frame, px, py, dx, dy, black)) edged[side]++;
                }
            }
            System.out.println("HOI_COUNTRY_NAME_OUTLINE " + shot + " letters=" + glyphs.size() + " white=" + white[step] + " black=" + dark[step] + " ends=" + Arrays.toString(ends) + " edged=" + Arrays.toString(edged));
            for (int side = 0; side < 4; side++)
                if (ends[side] < 20 || edged[side] < ends[side] * share) failures.add(shot + ": side " + side + " has a black edge on " + edged[side] + " of " + ends[side] + " stroke ends");
        }
        for (int[] counts : new int[][]{white, dark}) {
            int least = Arrays.stream(counts).min().orElseThrow(), most = Arrays.stream(counts).max().orElseThrow();
            if (least < most * .85) failures.add(view + ": letters flicker between close heights " + Arrays.toString(counts));
        }
        return failures;
    }
    private static boolean light(BufferedImage image, int x, int y) {
        int rgb = image.getRGB(x, y);
        return Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)) >= 190;
    }
    private static int high(BufferedImage image, int x, int y) {
        int rgb = image.getRGB(x, y);
        return Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
    }
    private static boolean edged(BufferedImage image, int x, int y, int dx, int dy, int black) {
        for (int step = 1, last = 255; step <= 12 && x + step * dx >= 0 && x + step * dx < image.getWidth() && y + step * dy >= 0 && y + step * dy < image.getHeight(); step++) {
            int rgb = image.getRGB(x + step * dx, y + step * dy), high = high(image, x + step * dx, y + step * dy);
            if (high < black) return true;
            if (high < 100 || high - Math.min(rgb >> 16 & 255, Math.min(rgb >> 8 & 255, rgb & 255)) > 8 || high > last + 20) return false;
            last = high;
        }
        return false;
    }
    private MapCountryNameOutlineTest() {}
}
