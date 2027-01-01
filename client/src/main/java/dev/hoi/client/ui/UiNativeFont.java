package dev.hoi.client.ui;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.font.GlyphInfo;
import dev.hoi.client.mixin.gui.GuiFontAccess;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.IOException;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import org.joml.Matrix3x2f;

public enum UiNativeFont {
    VCR02_10("vcr02_10"), VCR02_14("vcr02_14"), VCR02_16("vcr02_16"), VCR02_18("vcr02_18"), VCR02_20("vcr02_20"), VCR02_24("vcr02_24"), VCR02_26("vcr02_26"), VCR02_36("vcr02_36"),
    VCR01_32_GLOW("vcr01_32_glow"), VCR01_36_GLOW("vcr01_36_glow"), VCR01_72_GLOW("vcr01_72_wt_glow"), ELECTRO("electro_0"), ELECTRO_20("electro_20"), KENYAN_28("kenya28"), PROTOTYPE("prototype"),
    HOI_16MBS("hoi_16mbs"), HOI_18MBS("hoi_18mbs"), HOI_18("hoi_18"), HOI_20B("hoi_20b"), HOI_20BS("hoi_20bs"), HOI_22TECH("hoi_22tech"), HOI_24HEADER("hoi_24header"),
    HOI_30("hoi_30"), HOI_30HEADER("hoi_30header"), HOI_33("hoi_33"), HOI_36HEADER("hoi_36header"), TYPEWRITER16("hoi_16typewriter"), TYPEWRITER16_INVERTED("hoi4_typewriter16_inverted"), TYPEWRITER22("hoi4_typewriter22"),
    MAIN_14("garamond_14"), MAIN_14_BLACK("garamond_14_bold"), MAIN_16("garamond_16_bold"), ARIAL12("arial12"), CG_16B("cg_18b"), VIC_18("vic_18"), VIC_22("vic_22");
    public static final UiNativeFont TOOLTIP = VCR02_14;
    private static final List<List<UiNativeFont>> FAMILIES = List.of(List.of(VCR02_10, VCR02_14, VCR02_16, VCR02_18, VCR02_20, VCR02_24, VCR02_26, VCR02_36),
            List.of(HOI_16MBS, HOI_18MBS, HOI_20BS, HOI_20B, HOI_24HEADER, HOI_30HEADER, HOI_36HEADER));
    private static final Set<UiNativeFont> BORDERED = EnumSet.of(VCR02_10, VCR02_14, VCR02_16, VCR02_18, VCR02_20, VCR02_24, VCR02_26, VCR01_32_GLOW, VCR01_36_GLOW,
            HOI_16MBS, HOI_18MBS, HOI_20BS, HOI_22TECH, HOI_24HEADER, HOI_30HEADER, HOI_33, HOI_36HEADER);
    public static final int WHITE = 0xFFFFFFFF;
    public static final float MIDDLE = 4.5f;
    public record Ink(float left, float right, float advance) { public float width() { return right - left; } }
    private record Metrics(int left, int top, int line, int height, float digits, Map<String, String> glyphs) {}
    private static final Metrics MISSING = new Metrics(0, 0, 2 * (UiText.MIN_HEIGHT + 1), 14, 9, Map.of());
    private static final Map<UiNativeFont, Int2ObjectOpenHashMap<Letter>> GLYPHS = new EnumMap<>(UiNativeFont.class);
    private static Map<String, Metrics> metrics;
    public final FontDescription description;
    private final String name;
    private final Face font = new Face();
    private Style style, nativeStyle;
    UiNativeFont(String face) {
        name = "native_" + face;
        description = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", name));
    }
    public Font font() { return font; }
    public static UiNativeFont of(Font font) { return font instanceof Face face ? face.face() : null; }
    public static void clear() { metrics = null; GLYPHS.clear(); }
    private Metrics metrics() {
        if (metrics == null) try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(Identifier.parse("hoi:ui/native_fonts.json"))) {
            metrics = new Gson().fromJson(reader, new TypeToken<Map<String, Metrics>>() {}.getType());
        } catch (IOException missing) { metrics = Map.of(); }
        return metrics.getOrDefault(name, MISSING);
    }
    private Int2ObjectOpenHashMap<Letter> glyphs() {
        return GLYPHS.computeIfAbsent(this, font -> {
            var found = new Int2ObjectOpenHashMap<Letter>();
            float left = metrics().left() / 2f;
            metrics().glyphs().forEach((shape, characters) -> {
                int[] edges = java.util.Arrays.stream(shape.split(" ")).mapToInt(Integer::parseInt).toArray();
                characters.codePoints().forEach(code -> found.put(code, new Letter(this, code, edges[0] / 2f, left, edges[1] / 2f, edges[2] / 2f)));
            });
            return found;
        });
    }
    private float hangul() { return glyphs().get('가').advance(); }
    public UiNativeFont scaled(double ratio) {
        if (ratio < 1.06 || FAMILIES.stream().noneMatch(family -> family.contains(this))) return this;
        double target = hangul() * ratio;
        return FAMILIES.stream().filter(family -> family.contains(this)).flatMap(List::stream).min(Comparator.comparingDouble(face -> Math.abs(face.hangul() - target))).orElse(this);
    }
    public UiNativeFont scaled(double ratio, FormattedCharSequence text, double width) {
        var largest = scaled(ratio);
        var family = FAMILIES.stream().filter(faces -> faces.contains(this)).findFirst().orElseThrow();
        return family.subList(0, family.indexOf(largest) + 1).stream().filter(face -> face != VCR02_16 && ink(face.font, text).width() <= width).reduce((smaller, larger) -> larger).orElse(family.getFirst());
    }
    public boolean bordered() { return BORDERED.contains(this); }
    public boolean covers(int code) { return glyphs().containsKey(code); }
    public float line() { return metrics().line() / 2f; }
    public float top() { return metrics().top() / 2f; }
    public float letters() { return metrics().height() / 2f; }
    public float digits() { return metrics().digits() / 2f; }
    public float cursor(double lineTop) { return (float)lineTop - top(); }
    public static float line(Font font) {
        var face = of(font);
        return face == null ? font.lineHeight + 1 : face.line();
    }
    public static float cursor(Font font, double lineTop) {
        var face = of(font);
        return face == null ? (float)lineTop : face.cursor(lineTop);
    }
    public static Ink ink(Font font, FormattedCharSequence text) {
        var provider = ((GuiFontAccess)font).getProvider();
        float[] edges = {0, Float.MAX_VALUE, -Float.MAX_VALUE};
        text.accept((index, style, code) -> {
            var info = provider.glyphs(style.getFont()).getGlyph(code).info();
            float advance = info.getAdvance(style.isBold()), from = info instanceof Letter letter ? letter.from() : 0, to = info instanceof Letter letter ? letter.to() : advance - 1;
            if (to > from) { edges[1] = Math.min(edges[1], edges[0] + from); edges[2] = Math.max(edges[2], edges[0] + to); }
            edges[0] += advance;
            return true;
        });
        return edges[1] > edges[2] ? new Ink(0, edges[0], edges[0]) : new Ink(edges[1], edges[2], edges[0]);
    }
    public static void snap(Matrix3x2f pose) {
        if (pose.m01 != 0 || pose.m10 != 0) return;
        pose.m20 = UiText.pixel(pose.m20);
        pose.m21 = UiText.pixel(pose.m21);
    }
    public void draw(GuiGraphicsExtractor g, Component text, float x, double middle, float width, int color, int align) {
        UiText.marquee(g, font, text, x, UiText.middleY(middle, 1), width, 1, color, false, align);
    }
    private static Font.Provider base() { return ((GuiFontAccess)Minecraft.getInstance().font).getProvider(); }
    private Style styled(Style value) {
        if (value != style) { style = value; nativeStyle = value.withFont(description).withBold(false); }
        return nativeStyle;
    }
    private final class Face extends Font {
        Face() { super(new Letters()); }
        UiNativeFont face() { return UiNativeFont.this; }
    }
    private final class Letters implements Font.Provider, GlyphSource {
        @Override public GlyphSource glyphs(FontDescription requested) { return FontDescription.DEFAULT.equals(requested) ? this : base().glyphs(requested); }
        @Override public EffectGlyph effect() { return base().effect(); }
        @Override public BakedGlyph getGlyph(int code) {
            var letter = UiNativeFont.this.glyphs().get(code);
            return letter == null ? base().glyphs(FontDescription.DEFAULT).getGlyph(code) : letter;
        }
        @Override public BakedGlyph getRandomGlyph(RandomSource random, int width) { return base().glyphs(FontDescription.DEFAULT).getRandomGlyph(random, width); }
    }
    private record Letter(UiNativeFont face, int code, float advance, float left, float from, float to) implements BakedGlyph, GlyphInfo {
        @Override public GlyphInfo info() { return this; }
        @Override public float getAdvance() { return advance; }
        @Override public float getBoldOffset() { return 0; }
        @Override public TextRenderable.Styled createGlyph(float x, float y, int color, int shadowColor, Style style, float boldOffset, float shadowOffset) {
            return base().glyphs(face.description).getGlyph(code).createGlyph(x - left, y, color, shadowColor, face.styled(style), 0, shadowOffset);
        }
    }
}
