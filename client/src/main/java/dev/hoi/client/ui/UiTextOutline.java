package dev.hoi.client.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class UiTextOutline {
    private static final int BLACK = 0x30;
    static final RenderPipeline SHAPE = RenderPipeline.builder(RenderPipelines.TEXT_SNIPPET).withLocation(Identifier.parse("hoi:pipeline/text_edge"))
            .withFragmentShader(Identifier.parse("hoi:core/text_edge")).withShaderDefine("IS_GUI").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty()).build();
    private UiTextOutline() {}
    public static void register() { RenderPipelines.register(SHAPE); }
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
    private static boolean bare(FontDescription font) { return TooltipKeywordIcons.picture(font) || TooltipKeywordIcons.smallFlag(font) || UiNativeFont.edged(font); }
    record Outlined(Font.PreparedText edge, Font.PreparedText text, float pixel) implements Font.PreparedText {
        @Override public void visit(Font.GlyphVisitor visitor) {
            edge.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { if (!bare(glyph.style().getFont())) visitor.acceptRenderable(new Edge(glyph, pixel, UiNativeFont.black(glyph.style().getFont()) ? SHAPE : glyph.guiPipeline())); }
                @Override public void acceptRenderable(TextRenderable part) { visitor.acceptRenderable(new Edge(part, pixel, part.guiPipeline())); }
            });
            text.visit(visitor);
        }
        @Override public ScreenRectangle bounds() { return text.bounds(); }
    }
    record Edge(TextRenderable part, float pixel, RenderPipeline guiPipeline) implements TextRenderable {
        @Override public void render(Matrix4fc pose, VertexConsumer buffer, int light, boolean flat) {
            for (int i = 0; i < 9; i++) if (i != 4) part.render(new Matrix4f(pose).translateLocal((i % 3 - 1) * pixel, (i / 3 - 1) * pixel, 0), buffer, light, flat);
        }
        @Override public RenderType renderType(Font.DisplayMode mode) { return part.renderType(mode); }
        @Override public GpuTextureView textureView() { return part.textureView(); }
        @Override public float left() { return part.left(); }
        @Override public float top() { return part.top(); }
        @Override public float right() { return part.right(); }
        @Override public float bottom() { return part.bottom(); }
    }
}
