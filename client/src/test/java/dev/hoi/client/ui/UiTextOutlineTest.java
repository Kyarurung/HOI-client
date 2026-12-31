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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiTextOutlineTest {
    private record Vertex(float x, float y, float u, float v, int color, int step, int flags) {}
    private record Drawn(RenderPipeline pipeline, List<Vertex> at) {
        int point() { return (int) Math.floor((at.get(0).u + at.get(2).u) / 2); }
        int color() { return at.getFirst().color; }
        boolean edge() { return at.getFirst().flags != 0; }
    }
    private static final class Capture implements VertexConsumer {
        final List<Vertex> at = new ArrayList<>();
        private float x, y, u, v;
        private int color;
        @Override public VertexConsumer addVertex(float x, float y, float z) { this.x = x; this.y = y; return this; }
        @Override public VertexConsumer setColor(int color) { this.color = color; return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { this.u = u; this.v = v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { at.add(new Vertex(x, y, this.u, this.v, color, u, v)); return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
    private record Glyph(int point, float x, float y, int color, int shadow, Style style, float bold) implements TextRenderable.Styled {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            for (int copy = 0; copy < (style.isBold() ? 2 : 1); copy++) for (int i = 0; i < 4; i++) {
                boolean right = i > 1, below = i == 1 || i == 2;
                buffer.addVertex(pose, x + copy * bold + (right ? 5 : 0), y + (below ? 7 : 0), 0).setColor(color).setUv(point + (right ? 1 : 0), below ? 1 : 0).setLight(light);
            }
        }
        @Override public RenderType renderType(Font.DisplayMode mode) { return null; }
        @Override public GpuTextureView textureView() { return null; }
        @Override public RenderPipeline guiPipeline() { return RenderPipelines.GUI_TEXT; }
        @Override public float left() { return x; }
        @Override public float top() { return y; }
        @Override public float right() { return x + 5; }
        @Override public float activeRight() { return x + 6; }
        @Override public float bottom() { return y + 7; }
    }
    private final Font font = new Font(new Font.Provider() {
        @Override public GlyphSource glyphs(FontDescription description) {
            return new GlyphSource() {
                @Override public BakedGlyph getGlyph(int point) {
                    return new BakedGlyph() {
                        @Override public GlyphInfo info() { return GlyphInfo.simple(6); }
                        @Override public TextRenderable.Styled createGlyph(float x, float y, int color, int shadow, Style style, float bold, float offset) { return new Glyph(point, x, y, color, shadow, style, bold); }
                    };
                }
                @Override public BakedGlyph getRandomGlyph(RandomSource random, int width) { return getGlyph('?'); }
            };
        }
        @Override public EffectGlyph effect() { return null; }
    });
    private List<Drawn> draw(FormattedCharSequence text, int color, Matrix4f pose, float pixel) {
        var drawn = new ArrayList<Drawn>();
        UiTextOutline.prepare(font, text, 0, 0, color, false, false, 0, pixel).visit(new Font.GlyphVisitor() {
            @Override public void acceptRenderable(TextRenderable part) { var quad = new Capture(); part.render(pose, quad, 15728880, true); drawn.add(new Drawn(part.guiPipeline(), quad.at)); }
        });
        return List.copyOf(drawn);
    }
    private static List<Integer> edges(List<Drawn> drawn, int point) { return drawn.stream().filter(value -> value.point() == point && value.edge()).map(Drawn::color).toList(); }
    private static long bodies(List<Drawn> drawn, int point) { return drawn.stream().filter(value -> value.point() == point && !value.edge()).count(); }
    @Test void everyEdgeIsBlackAndOnlyBlackTextHasItsOwnStrength() {
        int soft = 0x59000000;
        for (int black : new int[]{0xFF000000, 0xFF13170E, 0xFF171717, 0xFF202020, 0xFF2F2F2F}) assertEquals(soft, UiTextOutline.color(black), Integer.toHexString(black));
        for (int other : new int[]{0xFF300000, 0xFF414141, 0xFF4D2C6E, 0xFF584D51, 0xFF70706A, 0xFF808080, 0xFFFFFFFF, 0xFF952523, 0xFF009F03, 0xFF94BA8A, 0xFFCB9292, 0xFFFFBD00, 0xFF0000FF}) assertEquals(0xFF000000, UiTextOutline.color(other), Integer.toHexString(other));
    }
    @Test void eachGlyphOfOneLineTakesItsOwnEdge() {
        var line = Component.literal("a").append(Component.literal("b").withStyle(style -> style.withColor(0xFF3232))).getVisualOrderText();
        var result = draw(line, 0xFF000000, new Matrix4f(), .5f);
        assertEquals(List.of(UiTextOutline.color(0xFF000000)), edges(result, 'a'));
        assertEquals(List.of(0xFF000000), edges(result, 'b'));
        assertEquals(List.of(0xFF000000, 0xFFFF3232), result.subList(2, 4).stream().map(Drawn::color).toList());
    }
    @Test void edgeKeepsTheOpacityAndDropsTheShadow() {
        var line = Component.literal("a").withStyle(style -> style.withShadowColor(0xFF123456)).getVisualOrderText();
        assertEquals(List.of(0x80000000), edges(draw(line, 0x80FFFFFF, new Matrix4f(), .5f), 'a'));
        UiTextOutline.edge(line).accept((index, style, point) -> { assertEquals(0, style.getShadowColor()); return true; });
    }
    @Test void linesTakeOneWidenedBarSoTheStrengthNeverAddsUp() {
        for (int color : new int[]{0xFF000000, 0xFFFF3232, 0x80FF3232}) {
            var bar = new Capture();
            new UiTextOutline.Edge(new Glyph('a', 10, 20, color, 0, Style.EMPTY, 0), .5f, false, Float.MAX_VALUE, Float.MAX_VALUE).render(new Matrix4f(), bar, 0, true);
            assertEquals(4, bar.at.size());
            assertTrue(bar.at.stream().allMatch(vertex -> vertex.color() == UiTextOutline.color(color) && vertex.flags() == 0 && vertex.step() == 0));
            assertEquals(List.of(9.5f, 9.5f, 15.5f, 15.5f), bar.at.stream().map(Vertex::x).toList());
            assertEquals(List.of(19.5f, 27.5f, 27.5f, 19.5f), bar.at.stream().map(Vertex::y).toList());
            assertEquals(List.of(97f, 97f, 98f, 98f), bar.at.stream().map(Vertex::u).toList());
            assertEquals(List.of(0f, 1f, 1f, 0f), bar.at.stream().map(Vertex::v).toList());
        }
    }
    @Test void pictureGlyphsHaveNoEdge() {
        for (String picture : List.of("keywords", "decision_flags", "native_flags")) {
            var font = new FontDescription.Resource(Identifier.fromNamespaceAndPath("hoi", picture));
            var line = Component.literal("a").append(Component.literal("\uE000").withStyle(style -> style.withFont(font))).append("b").getVisualOrderText();
            var result = draw(line, 0xFFFFFFFF, new Matrix4f(), .5f);
            for (int point : new int[]{0xE000, 'a', 'b'}) {
                assertEquals(1, bodies(result, point));
                assertEquals(point == 0xE000 ? 0 : 1, edges(result, point).size());
            }
        }
    }
    @Test void originalFontsTakeNoAddedEdge() {
        for (var font : UiNativeFont.values()) {
            var line = Component.literal("a").withStyle(style -> style.withFont(font.description)).append(Component.literal("b").withStyle(style -> style.withFont(FontDescription.DEFAULT))).getVisualOrderText();
            for (int color : new int[]{0xFF000000, 0xFFFFFFFF}) {
                var result = draw(line, color, new Matrix4f(), .5f);
                assertEquals(List.of(), edges(result, 'a'), font.toString());
                assertEquals(1, bodies(result, 'a'), font.toString());
                assertEquals(1, edges(result, 'b').size(), font.toString());
            }
        }
    }
    @Test void everyLetterAndItsEdgeShareOneDraw() {
        for (var font : UiNativeFont.values()) assertTrue(draw(Component.literal("ab").withStyle(style -> style.withFont(font.description)).getVisualOrderText(), 0xFF000000, new Matrix4f(), .5f)
                .stream().allMatch(value -> value.pipeline() == UiTextOutline.COLOR), font.toString());
    }
    private static float length(Vertex from, Vertex to) { return (float) Math.hypot(to.x - from.x, to.y - from.y); }
    @Test void edgeReachesTwoScreenPixelsPastTheLetterAtEveryScaleAndAngle() {
        for (boolean bold : new boolean[]{false, true}) {
            var line = Component.literal("a").withStyle(style -> style.withBold(bold)).getVisualOrderText();
            for (float scale : new float[]{1, .4f, 3}) for (float angle : new float[]{0, .7f}) {
                var result = draw(line, 0xFFFFFFFF, new Matrix4f().translate(30, 12, 0).rotateZ(angle).scale(scale), .5f);
                assertEquals(2, result.size());
                var edge = result.getFirst().at();
                var body = result.getLast().at();
                float shift = bold ? length(body.get(0), body.get(4)) : 0;
                assertEquals(5 * scale + shift + 2, length(edge.get(0), edge.get(3)), .001f);
                assertEquals(7 * scale + 2, length(edge.get(0), edge.get(1)), .001f);
                assertEquals(length(edge.get(0), edge.get(2)), length(edge.get(1), edge.get(3)), .001f);
                assertEquals(Math.round(shift * 2 * UiTextOutline.STEP), edge.getFirst().step());
                assertEquals(1 / (5 * scale), (edge.get(3).u() - edge.get(0).u()) / length(edge.get(0), edge.get(3)), .001f);
                assertEquals(1 / (7 * scale), (edge.get(1).v() - edge.get(0).v()) / length(edge.get(0), edge.get(1)), .001f);
                assertEquals(List.of(1, 5, 7, 3), edge.stream().map(Vertex::flags).toList());
                assertEquals(bold ? List.of(0, 4, 6, 2, 0, 4, 6, 2) : List.of(0, 4, 6, 2), body.stream().map(Vertex::flags).toList());
                assertEquals(List.of(9, 13, 15, 11), draw(line, 0xFF202020, new Matrix4f().scale(scale), .5f).getFirst().at().stream().map(Vertex::flags).toList());
            }
        }
    }
    @Test void darkLettersCloseTogetherLeaveTheSpaceBetweenThemClear() {
        var line = Component.literal("abc").getVisualOrderText();
        for (int color : new int[]{0xFF000000, 0xFF414141, 0xFF4D2C6E, 0xFF7C4324, 0xFFA2231D, 0xFF3333FF}) {
            assertEquals(List.of(41, 57, 25), draw(line, color, new Matrix4f(), .5f).stream().filter(value -> value.at().getFirst().flags() % 2 == 1).map(value -> value.at().getFirst().flags()).toList(), Integer.toHexString(color));
            assertEquals(List.of(9, 9, 9), draw(line, color, new Matrix4f().scale(1.5f), .5f).stream().filter(value -> value.at().getFirst().flags() % 2 == 1).map(value -> value.at().getFirst().flags()).toList(), Integer.toHexString(color));
        }
        for (int color : new int[]{0xFF3659D9, 0xFFCD3737, 0xFF009F03, 0xFF9B9D97, 0xFFFFBD00, 0xFFFFFFFF})
            assertEquals(List.of(1, 1, 1), draw(line, color, new Matrix4f(), .5f).stream().filter(value -> value.at().getFirst().flags() % 2 == 1).map(value -> value.at().getFirst().flags()).toList(), Integer.toHexString(color));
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
