package dev.hoi.client.ui;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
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
    static final int EDGE = 1, RIGHT = 2, DOWN = 4, STEP = 256, ROOM = 2;
    static final RenderPipeline COLOR = pipeline("text_outline").build(), GRAY = pipeline("text_outline_gray").withShaderDefine("IS_GRAYSCALE").build();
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
    static int color(int text) {
        boolean black = Math.max(text >> 16 & 255, Math.max(text >> 8 & 255, text & 255)) < BLACK;
        return Math.round((text >>> 24) * (black ? BLACK_STRENGTH : 1)) << 24;
    }
    static FormattedCharSequence edge(FormattedCharSequence text) {
        return sink -> text.accept((index, style, point) -> sink.accept(index, style.withShadowColor(0), point));
    }
    public static Font.PreparedText prepare(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background, float pixel) {
        return new Outlined(font.prepareText(edge(text), x, y, color, false, false, 0), font.prepareText(text, x, y, color, shadow, empty, background), pixel);
    }
    private static boolean bare(FontDescription font) { return TooltipKeywordIcons.picture(font) || TooltipKeywordIcons.smallFlag(font) || UiNativeFont.original(font); }
    record Outlined(Font.PreparedText edge, Font.PreparedText text, float pixel) implements Font.PreparedText {
        @Override public void visit(Font.GlyphVisitor visitor) {
            edge.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { if (!bare(glyph.style().getFont())) visitor.acceptRenderable(new Edge(glyph, pixel, true)); }
                @Override public void acceptRenderable(TextRenderable part) { visitor.acceptRenderable(new Edge(part, pixel, false)); }
            });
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
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) { part.render(pose, buffer, 0, flat); }
        @Override public Style style() { return part.style(); }
        @Override public float activeLeft() { return part.activeLeft(); }
        @Override public float activeTop() { return part.activeTop(); }
        @Override public float activeRight() { return part.activeRight(); }
        @Override public float activeBottom() { return part.activeBottom(); }
    }
    record Line(TextRenderable part) implements Part {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) { part.render(pose, buffer, 0, flat); }
    }
    record Edge(TextRenderable part, float pixel, boolean letter) implements Part {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            var quad = new UiTextQuad();
            part.render(pose, quad, 0, flat);
            quad.widen(buffer, pixel, letter);
        }
    }
}
