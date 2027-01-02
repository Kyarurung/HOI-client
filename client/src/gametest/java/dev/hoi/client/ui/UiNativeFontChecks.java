package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fc;

public final class UiNativeFontChecks {
    private static final int FAINTEST = 26, DARKEST = 64;
    private static final Map<String, String> USES = new TreeMap<>();
    private static final Set<String> DEFAULT = new TreeSet<>(), SMEARED = new TreeSet<>();
    private static final Map<String, Set<String>> MISSING = new TreeMap<>();
    private static final Map<String, BufferedImage> PAGES = new HashMap<>();
    private static final Set<Drawn> DRAWN = new LinkedHashSet<>();
    public record Drawn(String text, UiNativeFont face, float left, float right, float middle) {
        public boolean inside(double x, double y, double right, double bottom) { return left >= x - 3 && left < right && middle > y && middle < bottom; }
    }
    private UiNativeFontChecks() {}
    public static void watch(ClientGameTestContext context) { context.runOnClient(client -> UiTextOutline.watch = UiNativeFontChecks::text); }
    private static void text(Font font, FormattedCharSequence text, float x, float y, int color, Matrix3x2fc pose) {
        var screen = Minecraft.getInstance().gui.screen();
        String name = screen == null ? "HUD" : screen.getClass().getName().replaceAll(".*[.]", "").replaceAll("[$].*", "");
        var face = UiNativeFont.of(font); var shown = new StringBuilder(); var missing = new StringBuilder(); var dark = new StringBuilder();
        text.accept((index, style, code) -> {
            if (!FontDescription.DEFAULT.equals(style.getFont())) return true;
            shown.appendCodePoint(code);
            if (face != null && !face.covers(code)) missing.appendCodePoint(code);
            int ink = style.getColor() == null ? color : style.getColor().getValue();
            if (face != null && face.bordered() && Math.max(ink >> 16 & 255, Math.max(ink >> 8 & 255, ink & 255)) < DARKEST) dark.appendCodePoint(code);
            return true;
        });
        if (shown.toString().isBlank()) return;
        float gui = Minecraft.getInstance().getWindow().getGuiScale(); var ink = UiNativeFont.ink(font, text);
        DRAWN.add(new Drawn(shown.toString(), face, (pose.m20() + (x + ink.left()) * pose.m00()) * gui, (pose.m20() + (x + ink.right()) * pose.m00()) * gui, (pose.m21() + (y + UiText.inkMiddle(font, text)) * pose.m11()) * gui));
        String words = shown.toString().replaceAll("[\\t\\r\\n]", " ");
        if (!dark.toString().isBlank()) SMEARED.add(name + "\t" + face + "\t" + words);
        boolean own = screen != null && screen.getClass().getSuperclass() == Screen.class && name.matches(".*(Test|Checks)");
        if (face == null && own) return;
        if (face == null) DEFAULT.add(name + "\t" + words);
        else if (!missing.isEmpty()) MISSING.computeIfAbsent(missing.toString(), key -> new TreeSet<>()).add(name + "\t" + face + "\t" + words);
        USES.putIfAbsent(name + "\t" + face + "\t" + Math.round(Math.hypot(pose.m00(), pose.m01()) * 1000) / 1000f, words);
    }
    public static List<Drawn> drawn(ClientGameTestContext context) {
        context.runOnClient(client -> DRAWN.clear());
        context.waitTick();
        return context.computeOnClient(client -> List.copyOf(DRAWN));
    }
    private static BufferedImage page(Identifier file) {
        return PAGES.computeIfAbsent(file.toString(), key -> {
            try (var input = Minecraft.getInstance().getResourceManager().open(file); var source = NativeImage.read(input)) {
                var page = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < page.getHeight(); y++) for (int x = 0; x < page.getWidth(); x++) if (source.getPixel(x, y) >>> 24 >= FAINTEST) page.setRGB(x, y, source.getPixel(x, y));
                return page;
            } catch (IOException error) { throw new UncheckedIOException(error); }
        });
    }
    public static BufferedImage image(ClientGameTestContext context, UiNativeFont face, String text, int color) {
        return context.computeOnClient(client -> {
            var resources = client.getResourceManager(); String name = ((FontDescription.Resource)face.description).id().getPath();
            try (var metrics = resources.openAsReader(Identifier.parse("hoi:ui/native_fonts.json")); var font = resources.openAsReader(Identifier.parse("hoi:font/" + name + ".json"))) {
                int left = JsonParser.parseReader(metrics).getAsJsonObject().getAsJsonObject(name).get("left").getAsInt();
                var providers = JsonParser.parseReader(font).getAsJsonObject().getAsJsonArray("providers");
                var result = new BufferedImage(40 * (text.length() + 2), 120, BufferedImage.TYPE_INT_ARGB); var drawing = result.createGraphics();
                for (int i = 0; i < text.length(); i++) for (var entry : providers) {
                    var provider = entry.getAsJsonObject(); if (!provider.has("chars")) continue;
                    var rows = provider.getAsJsonArray("chars").asList().stream().map(row -> row.getAsString()).toList(); char letter = text.charAt(i);
                    int row = IntStream.range(0, rows.size()).filter(index -> rows.get(index).indexOf(letter) >= 0).findFirst().orElse(-1); if (row < 0) continue;
                    var page = page(Identifier.parse(provider.get("file").getAsString()).withPrefix("textures/"));
                    int width = page.getWidth() / rows.getFirst().length(), height = page.getHeight() / rows.size(), x = 40 - left + Math.round(face.font().getSplitter().stringWidth(text.substring(0, i)) * 2);
                    drawing.drawImage(page.getSubimage(rows.get(row).indexOf(letter) * width, row * height, width, height), x, 60 - provider.get("ascent").getAsInt() * 2, null); break;
                }
                drawing.dispose();
                int first = result.getWidth(), last = -1, above = result.getHeight(), below = -1;
                for (int y = 0; y < result.getHeight(); y++) for (int x = 0; x < result.getWidth(); x++) {
                    int rgb = result.getRGB(x, y); if (rgb >>> 24 == 0) continue;
                    result.setRGB(x, y, rgb & 0xFF000000 | (rgb >> 16 & 255) * (color >> 16 & 255) / 255 << 16 | (rgb >> 8 & 255) * (color >> 8 & 255) / 255 << 8 | (rgb & 255) * (color & 255) / 255);
                    first = Math.min(first, x); last = Math.max(last, x); above = Math.min(above, y); below = Math.max(below, y);
                }
                return result.getSubimage(first, above, last - first + 1, below - above + 1);
            } catch (IOException error) { throw new UncheckedIOException(error); }
        });
    }
    public static int[] find(BufferedImage image, BufferedImage text, int left, int top, int right, int bottom, int clear) {
        int[] best = {left, top, Integer.MAX_VALUE};
        for (int y = top; y <= bottom - text.getHeight(); y++) for (int x = left; x <= right - text.getWidth(); x++) {
            int wrong = 0;
            for (int row = 0; row < text.getHeight() && wrong < best[2]; row++) for (int column = 0; column < text.getWidth() && x + column < clear; column++) {
                int expected = text.getRGB(column, row), shown = image.getRGB(x + column, y + row); if (expected >>> 24 < 250) continue;
                if (Math.abs((expected >> 16 & 255) - (shown >> 16 & 255)) > 4 || Math.abs((expected >> 8 & 255) - (shown >> 8 & 255)) > 4 || Math.abs((expected & 255) - (shown & 255)) > 4) wrong++;
            }
            if (wrong < best[2]) best = new int[]{x, y, wrong};
        }
        return best;
    }
    public static void finish(ClientGameTestContext context) {
        context.runOnClient(client -> UiTextOutline.watch = null);
        try {
            Files.write(Path.of("native-font-uses.tsv"), USES.entrySet().stream().map(use -> use.getKey() + "\t" + use.getValue()).toList());
            Files.write(Path.of("native-font-default.tsv"), DEFAULT);
            Files.write(Path.of("native-font-smeared.tsv"), SMEARED);
            Files.write(Path.of("native-font-missing.tsv"), MISSING.entrySet().stream().flatMap(glyph -> glyph.getValue().stream().map(use -> glyph.getKey() + "\t" + use)).toList());
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
    public static void check() {
        if (!DEFAULT.isEmpty()) throw new AssertionError("HOI screens must not draw text in the default font: " + DEFAULT.size() + " " + DEFAULT.stream().limit(20).toList());
        if (!SMEARED.isEmpty()) throw new AssertionError("Dark text must use an original font without an outline: " + SMEARED.size() + " " + SMEARED.stream().limit(20).toList());
    }
}
