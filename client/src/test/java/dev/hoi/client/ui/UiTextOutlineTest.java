package dev.hoi.client.ui;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.hoi.client.ui.hud.HudVisibility;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiTextOutlineTest {
    private record Drawn(int point, int color, float x, float y) {}
    private record Glyph(int point, float x, float y, int color, int shadow, Style style, List<Drawn> drawn) implements TextRenderable.Styled {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            var at = pose.transformPosition(new Vector3f(x, y, 0));
            drawn.add(new Drawn(point, color, at.x, at.y));
        }
        @Override public RenderType renderType(Font.DisplayMode mode) { return null; }
        @Override public GpuTextureView textureView() { return null; }
        @Override public RenderPipeline guiPipeline() { return null; }
        @Override public float left() { return x; }
        @Override public float top() { return y; }
        @Override public float right() { return x + 5; }
        @Override public float bottom() { return y + 7; }
    }
    private final List<Drawn> drawn = new ArrayList<>();
    private final Font font = new Font(new Font.Provider() {
        @Override public GlyphSource glyphs(FontDescription description) {
            return new GlyphSource() {
                @Override public BakedGlyph getGlyph(int point) {
                    return new BakedGlyph() {
                        @Override public GlyphInfo info() { return GlyphInfo.simple(6); }
                        @Override public TextRenderable.Styled createGlyph(float x, float y, int color, int shadow, Style style, float bold, float offset) { return new Glyph(point, x, y, color, shadow, style, drawn); }
                    };
                }
                @Override public BakedGlyph getRandomGlyph(RandomSource random, int width) { return getGlyph('?'); }
            };
        }
        @Override public EffectGlyph effect() { return null; }
    });
    private List<Drawn> draw(FormattedCharSequence text, int color, Matrix4f pose, float pixel) {
        drawn.clear();
        UiTextOutline.prepare(font, text, 0, 0, color, false, false, 0, pixel).visit(new Font.GlyphVisitor() {
            @Override public void acceptRenderable(TextRenderable part) { part.render(pose, null, 0, true); }
        });
        return List.copyOf(drawn);
    }
    private static List<Integer> edges(List<Drawn> drawn, int point) {
        var colors = drawn.stream().filter(value -> value.point() == point).map(Drawn::color).toList();
        return colors.subList(0, colors.size() - 1);
    }
    @Test void onlyBlackTextTakesTheWhiteEdge() {
        for (int black : new int[]{0xFF000000, 0xFF13170E, 0xFF171717, 0xFF202020, 0xFF2F2F2F}) assertEquals(0xFFFFFF, UiTextOutline.color(black), Integer.toHexString(black));
        for (int other : new int[]{0xFF300000, 0xFF414141, 0xFF4D2C6E, 0xFF584D51, 0xFF70706A, 0xFF808080, 0xFFFFFFFF, 0xFF952523, 0xFF009F03, 0xFF94BA8A, 0xFFCB9292, 0xFFFFBD00, 0xFF0000FF}) assertEquals(0, UiTextOutline.color(other), Integer.toHexString(other));
    }
    @Test void eachGlyphOfOneLineTakesItsOwnEdge() {
        var line = Component.literal("a").append(Component.literal("b").withStyle(style -> style.withColor(0xFF3232))).getVisualOrderText();
        var result = draw(line, 0xFF000000, new Matrix4f(), .5f);
        assertEquals(java.util.Collections.nCopies(8, 0xFFFFFFFF), edges(result, 'a'));
        assertEquals(java.util.Collections.nCopies(8, 0xFF000000), edges(result, 'b'));
        assertEquals(List.of(0xFF000000, 0xFFFF3232), result.subList(16, 18).stream().map(Drawn::color).toList());
    }
    @Test void edgeKeepsTheOpacityAndDropsTheShadow() {
        var line = Component.literal("a").withStyle(style -> style.withShadowColor(0xFF123456)).getVisualOrderText();
        assertEquals(java.util.Collections.nCopies(8, 0x80000000), edges(draw(line, 0x80FFFFFF, new Matrix4f(), .5f), 'a'));
        UiTextOutline.edge(line, 0xFFFFFFFF).accept((index, style, point) -> { assertEquals(0, style.getShadowColor()); return true; });
    }
    @Test void pictureGlyphsHaveNoEdge() {
        for (String picture : List.of("keywords", "decision_flags", "native_flags")) {
            var font = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", picture));
            var line = Component.literal("a").append(Component.literal("\uE000").withStyle(style -> style.withFont(font))).append("b").getVisualOrderText();
            var result = draw(line, 0xFFFFFFFF, new Matrix4f(), .5f);
            assertEquals(1, result.stream().filter(value -> value.point() == 0xE000).count());
            assertEquals(9, result.stream().filter(value -> value.point() == 'a').count());
            assertEquals(9, result.stream().filter(value -> value.point() == 'b').count());
        }
    }
    @Test void nativeFontsWithTheirOwnEdgeTakeNoSecondEdge() {
        assertEquals(List.of("native_vcr02_14", "native_vcr02_18", "native_vcr02_20"), java.util.Arrays.stream(UiNativeFont.values()).filter(font -> UiNativeFont.edged(font.description))
                .map(font -> ((FontDescription.Resource)font.description).id().getPath()).toList());
        for (var font : UiNativeFont.values()) {
            var line = Component.literal("a").withStyle(style -> style.withFont(font.description)).append(Component.literal("b").withStyle(style -> style.withFont(FontDescription.DEFAULT))).getVisualOrderText();
            var result = draw(line, 0xFF000000, new Matrix4f(), .5f);
            assertEquals(font.edged ? List.of() : java.util.Collections.nCopies(8, 0xFFFFFFFF), edges(result, 'a'));
            assertEquals(java.util.Collections.nCopies(8, 0xFFFFFFFF), edges(result, 'b'));
        }
    }
    @Test void blackFontPictureLendsOnlyItsShapeToTheEdge() {
        for (var font : UiNativeFont.values()) {
            var parts = new ArrayList<TextRenderable>();
            UiTextOutline.prepare(this.font, Component.literal("a").withStyle(style -> style.withFont(font.description)).getVisualOrderText(), 0, 0, 0xFF000000, false, false, 0, .5f)
                    .visit(new Font.GlyphVisitor() { @Override public void acceptRenderable(TextRenderable part) { parts.add(part); } });
            assertEquals(font == UiNativeFont.TYPEWRITER_16 ? 1 : 0, parts.stream().filter(part -> part.guiPipeline() == UiTextOutline.SHAPE).count(), font.toString());
        }
    }
    @Test void edgeIsOneScreenPixelAtEveryScaleAndAngle() {
        var line = Component.literal("a").getVisualOrderText();
        for (var pose : List.of(new Matrix4f(), new Matrix4f().translate(30, 12, 0).scale(.4f), new Matrix4f().scale(3), new Matrix4f().rotateZ(.7f).scale(1.5f))) {
            var result = draw(line, 0xFFFFFFFF, pose, .5f);
            var body = result.getLast();
            var offsets = result.subList(0, 8).stream().map(edge -> Math.round((edge.x() - body.x()) * 1000) + "," + Math.round((edge.y() - body.y()) * 1000)).sorted().toList();
            assertEquals(java.util.stream.Stream.of("-500,-500", "0,-500", "500,-500", "-500,0", "500,0", "-500,500", "0,500", "500,500").sorted().toList(), offsets);
        }
    }
    @Test void outlineLeavesTheTextBounds() {
        var line = Component.literal("abc").getVisualOrderText();
        assertEquals(font.prepareText(line, 2, 3, -1, false, false, 0).bounds(), UiTextOutline.prepare(font, line, 2, 3, -1, false, false, 0, .5f).bounds());
    }
    @Test void onlyHoiDrawingIsOutlined() {
        assertFalse(HudVisibility.outlined());
        HudVisibility.draw(() -> assertTrue(HudVisibility.outlined()));
        assertFalse(HudVisibility.outlined());
    }
}
