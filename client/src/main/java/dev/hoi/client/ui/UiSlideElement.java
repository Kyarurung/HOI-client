package dev.hoi.client.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

record UiSlideElement(GuiElementRenderState element, int dx, int dy, float alpha, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
    UiSlideElement(GuiElementRenderState element, int dx, int dy, float alpha) { this(element, dx, dy, alpha, clipped(element.scissorArea(), dx, dy), moved(element.bounds(), dx, dy)); }
    static ScreenRectangle moved(ScreenRectangle area, int dx, int dy) { return area == null ? null : new ScreenRectangle(area.left() + dx, area.top() + dy, area.width(), area.height()); }
    static ScreenRectangle clipped(ScreenRectangle scissor, int dx, int dy) {
        if (scissor == null) return null;
        var visible = moved(scissor, dx, dy).intersection(UiPanelSlide.screen());
        return visible == null ? ScreenRectangle.empty() : visible;
    }
    static int faded(int color, float alpha) { return Math.round((color >>> 24) * alpha) << 24 | color & 0xFFFFFF; }
    static boolean hidden(ScreenRectangle scissor, int dx, int dy) {
        if (scissor == null) return false;
        var visible = clipped(scissor, dx, dy);
        return visible.width() <= 0 || visible.height() <= 0;
    }
    @Override public void buildVertices(VertexConsumer consumer) { element.buildVertices(new SlideVertices(consumer, dx, dy, alpha)); }
    @Override public RenderPipeline pipeline() { return element.pipeline(); }
    @Override public TextureSetup textureSetup() { return element.textureSetup(); }
    private record SlideVertices(VertexConsumer to, int dx, int dy, float alpha) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x + dx, y + dy, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(r, g, b, Math.round(a * alpha)); return this; }
        @Override public VertexConsumer setColor(int color) { to.setColor(faded(color, alpha)); return this; }
        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setUv3(float u, float v) { to.setUv3(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
        @Override public VertexConsumer setLineWidth(float width) { to.setLineWidth(width); return this; }
    }
}
