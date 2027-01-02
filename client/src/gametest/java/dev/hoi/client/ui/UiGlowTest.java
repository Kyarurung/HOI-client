package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ui.hud.HudMenuGlowTest;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;

public final class UiGlowTest {
    public record Picture(int width, int height, int[] texels) {}
    public record Fit(double x, double y, double error) {}
    private UiGlowTest() {}
    public static Picture picture(ClientGameTestContext context, String path) {
        return context.computeOnClient(client -> {
            try (var input = client.getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "textures/gui/" + path + ".png")).orElseThrow().open(); var image = NativeImage.read(input)) {
                return new Picture(image.getWidth(), image.getHeight(), image.getPixels());
            } catch (IOException failure) { throw new AssertionError(failure); }
        });
    }
    public static Picture glow(ClientGameTestContext context, String path, double phase) {
        int frames = context.computeOnClient(client -> UiGlow.frames(path)), from = (int)phase % frames, step = (int)Math.round((phase - (int)phase) * 255);
        var first = picture(context, path + "/frame_" + from);
        var second = picture(context, path + "/frame_" + (from + 1) % frames);
        var texels = new int[first.texels().length];
        Arrays.setAll(texels, i -> UiGlow.blendTexel(first.texels()[i], second.texels()[i], step));
        return new Picture(first.width(), first.height(), texels);
    }
    public static List<BufferedImage> cycle(ClientGameTestContext context, String name, String path, double fps, List<int[]> areas) {
        int frames = context.computeOnClient(client -> UiGlow.frames(path)), steps = frames * 2;
        var shots = new ArrayList<BufferedImage>();
        try {
            for (int i = 0; i <= steps; i++) {
                long time = Math.round(i * 500 / fps);
                context.runOnClient(client -> UiGlow.hold(time));
                context.waitTicks(2);
                shots.add(HudMenuGlowTest.read(context, name + "-" + time + "ms-gui2"));
            }
        } finally { context.runOnClient(client -> UiGlow.hold(0)); }
        for (int[] area : areas) for (int i = 0; i <= steps; i++) for (int j = i + 1; j <= steps; j++) {
            boolean same = j - i == steps || frames == 2 && i + j == steps;
            int changed = changed(shots.get(i), shots.get(j), area);
            if (same ? changed != 0 : changed < 20)
                throw new AssertionError(name + " differs by " + changed + " pixels between half frames " + i + " and " + j + " in " + Arrays.toString(area));
        }
        return shots;
    }
    public static int changed(BufferedImage before, BufferedImage after, int[] area) {
        int changed = 0;
        for (int y = Math.max(0, area[1]); y < Math.min(before.getHeight(), area[1] + area[3]); y++) for (int x = Math.max(0, area[0]); x < Math.min(before.getWidth(), area[0] + area[2]); x++)
            if (HudMenuGlowTest.difference(before.getRGB(x, y), after.getRGB(x, y)) > 3) changed++;
        return changed;
    }
    public static BufferedImage crop(BufferedImage image, int[] area) {
        var crop = new BufferedImage(area[2], area[3], BufferedImage.TYPE_INT_RGB);
        crop.setRGB(0, 0, area[2], area[3], image.getRGB(area[0], area[1], area[2], area[3], null, 0, area[2]), 0, area[2]);
        return crop;
    }
    public static void layer(BufferedImage image, Picture picture, double x, double y, double width, double height) {
        for (int py = Math.max(0, (int)Math.ceil(y - .5)); py < Math.min(image.getHeight(), y + height - .5); py++) for (int px = Math.max(0, (int)Math.ceil(x - .5)); px < Math.min(image.getWidth(), x + width - .5); px++) {
            int column = Math.clamp((int)((px + .5 - x) * picture.width() / width), 0, picture.width() - 1), row = Math.clamp((int)((py + .5 - y) * picture.height() / height), 0, picture.height() - 1);
            image.setRGB(px, py, HudMenuGlowTest.composite(picture.texels()[row * picture.width() + column], image.getRGB(px, py)));
        }
    }
    public static void smooth(BufferedImage image, Picture picture, double x, double y, double width, double height) {
        for (int py = Math.max(0, (int)Math.ceil(y - .5)); py < Math.min(image.getHeight(), y + height - .5); py++) for (int px = Math.max(0, (int)Math.ceil(x - .5)); px < Math.min(image.getWidth(), x + width - .5); px++) {
            double column = (px + .5 - x) * picture.width() / width - .5, row = (py + .5 - y) * picture.height() / height - .5;
            int left = (int)Math.floor(column), top = (int)Math.floor(row);
            double[] mixed = new double[4];
            for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) {
                int texel = picture.texels()[Math.clamp(top + dy, 0, picture.height() - 1) * picture.width() + Math.clamp(left + dx, 0, picture.width() - 1)];
                double weight = (dx == 0 ? 1 - column + left : column - left) * (dy == 0 ? 1 - row + top : row - top);
                for (int channel = 0; channel < 4; channel++) mixed[channel] += weight * (texel >>> 8 * channel & 0xFF);
            }
            int texel = 0;
            for (int channel = 0; channel < 4; channel++) texel |= (int)Math.round(mixed[channel]) << 8 * channel;
            image.setRGB(px, py, HudMenuGlowTest.composite(texel, image.getRGB(px, py)));
        }
    }
    public static double error(BufferedImage expected, BufferedImage shown, List<int[]> covered) {
        long sum = 0;
        int count = 0;
        for (int y = 0; y < shown.getHeight(); y++) for (int x = 0; x < shown.getWidth(); x++) {
            int px = x, py = y;
            if (covered.stream().anyMatch(box -> px >= box[0] && px < box[0] + box[2] && py >= box[1] && py < box[1] + box[3])) continue;
            sum += HudMenuGlowTest.difference(expected.getRGB(x, y), shown.getRGB(x, y));
            count++;
        }
        return count == 0 ? Double.MAX_VALUE : (double)sum / count;
    }
    public static Fit fit(BufferedImage plain, BufferedImage shown, Picture glow, List<double[]> places, List<int[]> covered) {
        int left = (int)places.stream().mapToDouble(place -> place[0]).min().orElseThrow() - 4, top = (int)places.stream().mapToDouble(place -> place[1]).min().orElseThrow() - 4;
        int right = (int)places.stream().mapToDouble(place -> place[0] + place[2]).max().orElseThrow() + 5, bottom = (int)places.stream().mapToDouble(place -> place[1] + place[3]).max().orElseThrow() + 5;
        int[] area = {left, top, right - left, bottom - top};
        var skipped = covered.stream().map(box -> new int[]{box[0] - left, box[1] - top, box[2], box[3]}).toList();
        var target = crop(shown, area);
        var best = new Fit(0, 0, Double.MAX_VALUE);
        for (int dy = -6; dy <= 6; dy++) for (int dx = -6; dx <= 6; dx++) {
            var expected = crop(plain, area);
            for (double[] place : places) layer(expected, glow, place[0] - left + dx / 2., place[1] - top + dy / 2., place[2], place[3]);
            double error = error(expected, target, skipped);
            if (error < best.error() || error == best.error() && Math.abs(dx) + Math.abs(dy) < 2 * (Math.abs(best.x()) + Math.abs(best.y()))) best = new Fit(dx / 2., dy / 2., error);
        }
        return best;
    }
}
