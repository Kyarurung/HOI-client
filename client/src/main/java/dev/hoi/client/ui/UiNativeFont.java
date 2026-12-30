package dev.hoi.client.ui;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public enum UiNativeFont {
    VCR_14("native_vcr02_14", true), VCR_18("native_vcr02_18", true), VCR_20("native_vcr02_20", true), HOI_20B("native_hoi_20b", false), TYPEWRITER_16("native_typewriter16_inverted", false);
    private record Metrics(int left, Map<Integer, String> adjust) {}
    public static final int WHITE = 0xFFFFFFFF;
    private static final int STEP = 0xE140;
    private static final Map<UiNativeFont, Map<Integer, String>> GLYPHS = new HashMap<>();
    private static Map<String, Metrics> metrics;
    public final FontDescription description;
    public final boolean edged;
    UiNativeFont(String name, boolean edged) { description = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", name)); this.edged = edged; }
    public static boolean edged(FontDescription font) {
        for (var value : values()) if (value.edged && value.description.equals(font)) return true;
        return false;
    }
    public static boolean black(FontDescription font) { return TYPEWRITER_16.description.equals(font); }
    public static void clear() { metrics = null; GLYPHS.clear(); }
    private static Map<String, Metrics> metrics() {
        if (metrics != null) return metrics;
        try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(Identifier.parse("hoi:ui/native_fonts.json"))) {
            metrics = new Gson().fromJson(reader, new TypeToken<Map<String, Metrics>>() {}.getType());
        } catch (IOException missing) { metrics = Map.of(); }
        return metrics;
    }
    private static String step(int pixels) { return Character.toString(STEP + pixels); }
    private Map<Integer, String> glyphs() {
        return GLYPHS.computeIfAbsent(this, font -> {
            var found = new HashMap<Integer, String>();
            var source = metrics().get(((FontDescription.Resource)description).id().getPath());
            if (source == null) return found;
            found.put((int)' ', " ");
            source.adjust().forEach((adjust, characters) -> characters.codePoints().forEach(code -> found.put(code, step(-source.left()) + Character.toString(code) + step(adjust))));
            return found;
        });
    }
    public void draw(GuiGraphicsExtractor g, Font font, Component text, float x, double middle, float width, int color, int align) {
        UiText.marquee(g, font, text(text).getVisualOrderText(), UiText.pixelY(x), UiText.middleY(middle, 1), width, 1, color, false, align);
    }
    public boolean covers(int code) { return glyphs().containsKey(code); }
    public Component text(String text) { return text(Component.literal(text)); }
    public Component text(Component text) {
        var result = Component.empty();
        text.visit((style, part) -> {
            if (!FontDescription.DEFAULT.equals(style.getFont())) { result.append(Component.literal(part).withStyle(style)); return Optional.empty(); }
            var run = new StringBuilder();
            boolean[] original = {false};
            part.codePoints().forEach(code -> {
                String glyph = glyphs().get(code);
                if (original[0] != (glyph != null)) { append(result, run, style, original[0]); original[0] = glyph != null; }
                if (glyph == null) run.appendCodePoint(code); else run.append(glyph);
            });
            append(result, run, style, original[0]);
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }
    private void append(MutableComponent result, StringBuilder run, Style style, boolean original) {
        if (!run.isEmpty()) result.append(Component.literal(run.toString()).withStyle(original ? style.withFont(description).withBold(false) : style));
        run.setLength(0);
    }
}
