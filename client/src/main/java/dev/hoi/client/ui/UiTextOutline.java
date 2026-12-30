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
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class UiTextOutline {
    private static final int BLACK = 0x30;
    static final int EDGE = 1, RIGHT = 2, DOWN = 4, STEP = 256;
    private static final float ROOM = 2;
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
    public static int color(int text) {
        return Math.max(text >> 16 & 255, Math.max(text >> 8 & 255, text & 255)) < BLACK ? 0xFFFFFF : 0;
    }
    static FormattedCharSequence edge(FormattedCharSequence text, int color) {
        return sink -> text.accept((index, style, point) ->
                sink.accept(index, style.withColor(color(style.getColor() == null ? color : style.getColor().getValue())).withShadowColor(0), point));
    }
    public static Font.PreparedText prepare(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background, float pixel) {
        return new Outlined(font.prepareText(edge(text, color), x, y, color, false, false, 0), font.prepareText(text, x, y, color, shadow, empty, background), pixel);
    }
    private static boolean bare(FontDescription font) { return TooltipKeywordIcons.picture(font) || TooltipKeywordIcons.smallFlag(font) || UiNativeFont.original(font); }
    record Outlined(Font.PreparedText edge, Font.PreparedText text, float pixel) implements Font.PreparedText {
        @Override public void visit(Font.GlyphVisitor visitor) {
            edge.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { if (!bare(glyph.style().getFont())) visitor.acceptRenderable(pipeline(glyph) == glyph.guiPipeline() ? new Line(glyph, pixel) : new Edge(glyph, pixel)); }
                @Override public void acceptRenderable(TextRenderable part) { visitor.acceptRenderable(new Line(part, pixel)); }
            });
            text.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { visitor.acceptGlyph(new Body(glyph)); }
                @Override public void acceptEffect(TextRenderable part) { visitor.acceptEffect(new Line(part, 0)); }
                @Override public void acceptRenderable(TextRenderable part) { visitor.acceptRenderable(new Line(part, 0)); }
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
    record Line(TextRenderable part, float pixel) implements Part {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            if (pixel == 0) { part.render(pose, buffer, 0, flat); return; }
            for (int i = 0; i < 9; i++) if (i != 4) part.render(new Matrix4f(pose).translateLocal((i % 3 - 1) * pixel, (i / 3 - 1) * pixel, 0), buffer, 0, flat);
        }
    }
    record Edge(TextRenderable part, float pixel) implements Part {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            var glyph = new UiTextQuad();
            part.render(pose, glyph, 0, flat);
            glyph.widen(buffer, ROOM * pixel, pixel);
        }
    }
}
