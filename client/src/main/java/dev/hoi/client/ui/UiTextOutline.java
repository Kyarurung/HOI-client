package dev.hoi.client.ui;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import java.util.ArrayList;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4fc;

public final class UiTextOutline {
    private static final int BLACK = 0x30;
    static final float BLACK_STRENGTH = .35f;
    static final int EDGE = 1, RIGHT = 2, DOWN = 4, DARK = 8, JOINED_LEFT = 16, JOINED_RIGHT = 32, STEP = 256, ROOM = 2;
    static final RenderPipeline COLOR = pipeline("text_outline").build(), GRAY = pipeline("text_outline_gray").withShaderDefine("IS_GRAYSCALE").build();
    private static boolean letters;
    private UiTextOutline() {}
    private static RenderPipeline.Builder pipeline(String name) {
        return RenderPipeline.builder(RenderPipelines.TEXT_SNIPPET).withLocation(Identifier.fromNamespaceAndPath("hoi", "pipeline/" + name))
                .withVertexShader(Identifier.parse("hoi:core/text_outline")).withFragmentShader(Identifier.parse("hoi:core/text_outline"))
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR).withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(Optional.empty());
    }
    public static void register() { RenderPipelines.register(COLOR); RenderPipelines.register(GRAY); }
    private static RenderPipeline pipeline(TextRenderable part) {
        var original = part.guiPipeline();
        return original == RenderPipelines.GUI_TEXT ? COLOR : original == RenderPipelines.GUI_TEXT_GRAYSCALE ? GRAY : original;
    }
    static boolean dark(int text) {
        float red = (text >> 16 & 255) / 255f, green = (text >> 8 & 255) / 255f, blue = (text & 255) / 255f;
        return .2126f * red * red + .7152f * green * green + .0722f * blue * blue < .12f;
    }
    static boolean black(int text) { return Math.max(text >> 16 & 255, Math.max(text >> 8 & 255, text & 255)) < BLACK; }
    static int color(int text) { return Math.round((text >>> 24) * (black(text) ? BLACK_STRENGTH : 1)) << 24; }
    static FormattedCharSequence edge(FormattedCharSequence text) {
        return sink -> text.accept((index, style, point) -> sink.accept(index, style.withShadowColor(0), point));
    }
    public static Font.PreparedText prepare(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background, float pixel) {
        return new Outlined(letters ? null : font.prepareText(edge(text), x, y, color, false, false, 0), font.prepareText(text, x, y, color, shadow, empty, background), pixel);
    }
    public static void letters(Runnable content) {
        boolean outer = letters;
        letters = true;
        try { content.run(); } finally { letters = outer; }
    }
    private static float end(TextRenderable.Styled letter) { return Math.min(letter.right(), letter.activeRight() - 1); }
    private static boolean bare(FontDescription font) { return TooltipKeywordIcons.picture(font) || TooltipKeywordIcons.smallFlag(font) || UiNativeFont.original(font); }
    record Outlined(Font.PreparedText edge, Font.PreparedText text, float pixel) implements Font.PreparedText {
        @Override public void visit(Font.GlyphVisitor visitor) {
            var letters = new ArrayList<TextRenderable.Styled>();
            if (edge != null) edge.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { if (!bare(glyph.style().getFont())) letters.add(glyph); }
                @Override public void acceptRenderable(TextRenderable part) { visitor.acceptRenderable(new Edge(part, pixel, false, Float.MAX_VALUE, Float.MAX_VALUE)); }
            });
            for (int i = 0; i < letters.size(); i++) {
                var letter = letters.get(i);
                visitor.acceptRenderable(new Edge(letter, pixel, true, i == 0 ? Float.MAX_VALUE : letter.left() - end(letters.get(i - 1)), i + 1 == letters.size() ? Float.MAX_VALUE : letters.get(i + 1).left() - end(letter)));
            }
            text.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { visitor.acceptGlyph(new Body(glyph)); }
                @Override public void acceptEffect(TextRenderable part) { visitor.acceptEffect(new Line(part)); }
                @Override public void acceptRenderable(TextRenderable part) { visitor.acceptRenderable(new Line(part)); }
                @Override public void acceptEmptyArea(EmptyArea area) { visitor.acceptEmptyArea(area); }
            });
        }
        @Override public ScreenRectangle bounds() { return text.bounds(); }
    }
    interface Part extends TextRenderable {
        TextRenderable part();
        @Override default RenderType renderType(Font.DisplayMode mode) { return part().renderType(mode); }
        @Override default GpuTextureView textureView() { return part().textureView(); }
        @Override default RenderPipeline guiPipeline() { return pipeline(part()); }
        @Override default float left() { return part().left(); }
        @Override default float top() { return part().top(); }
        @Override default float right() { return part().right(); }
        @Override default float bottom() { return part().bottom(); }
    }
    record Body(TextRenderable.Styled part) implements Part, TextRenderable.Styled {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            var quad = new UiTextQuad();
            part.render(pose, quad, 0, flat);
            quad.place(buffer);
        }
        @Override public Style style() { return part.style(); }
        @Override public float activeLeft() { return part.activeLeft(); }
        @Override public float activeTop() { return part.activeTop(); }
        @Override public float activeRight() { return part.activeRight(); }
        @Override public float activeBottom() { return part.activeBottom(); }
    }
    record Line(TextRenderable part) implements Part {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) { part.render(pose, buffer, 0, flat); }
    }
    record Edge(TextRenderable part, float pixel, boolean letter, float before, float after) implements Part {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            var quad = new UiTextQuad();
            part.render(pose, quad, 0, flat);
            float scale = (float)Math.hypot(pose.m00(), pose.m01()), near = (ROOM + .01f) * pixel / scale;
            float reach = part instanceof TextRenderable.Styled styled && after <= near ? (end(styled) - part.left()) * scale : Float.MAX_VALUE;
            quad.widen(buffer, pixel, letter, (before <= near ? JOINED_LEFT : 0) | (after <= near ? JOINED_RIGHT : 0), reach);
        }
    }
}
