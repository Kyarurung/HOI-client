package dev.hoi.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.hoi.client.mixin.gui.GuiRenderStateAccess;
import dev.hoi.client.ui.country.CountryDisplays;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;

public final class UiSpriteMotion {
    enum Kind { SCROLL, CLOCKWISE, COUNTERCLOCKWISE, PULSE }
    public record Layer(String mask, String texture, Kind kind, double rotation, double seconds, double delay, boolean looping) {
        private boolean clipped() { return !looping || delay > 0; }
        private double time(double shown) { return looping && delay > 0 ? shown % (seconds + delay) : shown; }
        double pulse(double shown) { return .5 - .5 * Math.cos(2 * Math.PI * Math.clamp((looping ? shown % (seconds + delay) : shown) / seconds, 0, 1)); }
        double[] place(double u, double v, int w, int h, int textureW, int textureH, double shown) {
            double ratioX = w < h ? (double)w / h : 1, ratioY = w < h ? 1 : (double)h / w, spanX = (double)w / textureW, spanY = (double)h / textureH;
            boolean scrolling = kind == Kind.SCROLL;
            double turned = scrolling ? Math.toRadians(rotation) : (kind == Kind.CLOCKWISE ? -2 : 2) * Math.PI * Math.clamp((looping ? shown % (seconds + delay) : shown) / seconds, 0, 1);
            double cos = Math.cos(turned), sin = Math.sin(turned), x = (u - .5) * ratioX, y = (v - .5) * ratioY;
            double placedX = (cos * x - sin * y) / ratioX * spanX + .5, placedY = (sin * x + cos * y) / ratioY * spanY;
            if (!scrolling) return new double[]{placedX, placedY + .5};
            double longer = (double)Math.max(w, h) / Math.min(w, h), reach = 1.4142 * spanY;
            return new double[]{placedX, placedY + time(shown) * (reach * longer + 1) / seconds - (longer + 1) / 2 * reach + .5 * spanY};
        }
    }
    private static final Layer ONGOING = new Layer("focus_ongoing_mask2", "focus_ongoing_texture", Kind.CLOCKWISE, 0, 20, .2, true);
    public static final List<Layer> FOCUS_CURRENT = List.of(ONGOING, new Layer("focus_ongoing_mask4", "focus_ongoing_texture", Kind.COUNTERCLOCKWISE, 0, 15, .2, true));
    public static final List<Layer> UPGRADE_CURRENT = List.of(ONGOING);
    public static final List<Layer> COMPLETED = List.of(new Layer("focus_completed_mask", "focus_completed_texture", Kind.SCROLL, 0, 26, 0, true));
    public static final List<Layer> CRYPTO = List.of(new Layer("", "", Kind.PULSE, 0, 5, 0, true));
    public static final List<Layer> DECISION_FOCUS = List.of(new Layer("", "", Kind.PULSE, 0, 2, .2, true));
    public static final List<Layer> DECISION_UNIT = List.of(shine(-90, 2, true), shine(90, 2, true));
    public static final List<Layer> SHINE = List.of(shine(-90, .75, false), shine(90, .75, false));
    public static final int SHINE_TIME = 750;
    private static final int FIXED = 2048;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.TEXT_SNIPPET).withLocation(Identifier.fromNamespaceAndPath("hoi", "pipeline/sprite_motion"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1).withVertexShader(Identifier.parse("hoi:core/sprite_motion")).withFragmentShader(Identifier.parse("hoi:core/sprite_motion"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR).withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
            .withDepthStencilState(Optional.empty()).build();
    private static final Capture CAPTURE = new Capture();
    private UiSpriteMotion() {}
    public static void register() { RenderPipelines.register(PIPELINE); }
    private static Layer shine(double rotation, double seconds, boolean looping) { return new Layer("", "shine_overlay", Kind.SCROLL, rotation, seconds, 0, looping); }
    public static void draw(GuiGraphicsExtractor g, List<Layer> layers, String own, float x, float y, float w, float h) { draw(g, layers, own, x, y, w, h, UiGlow.clock()); }
    public static void draw(GuiGraphicsExtractor g, List<Layer> layers, String own, float x, float y, float w, float h, long millis) {
        for (var layer : layers) draw(g, layer, own, x, y, w, h, millis / 1000.0);
    }
    private static void draw(GuiGraphicsExtractor g, Layer layer, String own, float x, float y, float w, float h, double shown) {
        boolean pulse = layer.kind() == Kind.PULSE;
        if (shown < 0 || !layer.looping() && shown >= layer.seconds() || w <= 0 || h <= 0) return;
        String sprite = CountryDisplays.texture(own), mask = layer.mask().isEmpty() ? sprite : "effect/" + layer.mask(), texture = pulse ? mask : "effect/" + layer.texture();
        int[] size = UiAssets.imageSize(sprite), painted = UiAssets.imageSize(texture);
        if (size[0] <= 0 || size[1] <= 0 || UiAssets.imageSize(mask)[0] <= 0 || painted[0] <= 0 || painted[1] <= 0) return;
        var access = (GuiRenderStateAccess)g;
        var state = access.hoiRenderState();
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / size[0], h / size[1]);
        access.hoiRenderState(CAPTURE);
        try { g.blit(id(mask), 0, 0, size[0], size[1], 0, 1, 0, 1); } finally { access.hoiRenderState(state); g.pose().popMatrix(); }
        var blit = CAPTURE.element;
        CAPTURE.element = null;
        if (blit == null) return;
        var textures = Minecraft.getInstance().getTextureManager();
        var samplers = RenderSystem.getSamplerCache();
        var setup = TextureSetup.doubleTexture(textures.getTexture(id(mask)).getTextureView(), samplers.getClampToEdge(FilterMode.LINEAR), textures.getTexture(id(texture)).getTextureView(), samplers.getRepeat(FilterMode.LINEAR));
        int color = 0xFF000000 | (layer.mask().isEmpty() ? 0xFF : 0) | (pulse ? 0x800000 | (int)Math.round(layer.pulse(shown) * 255) << 8 : layer.clipped() ? 0xFF0000 : 0);
        state.addGuiElement(new Element(blit, setup, layer, size, painted, shown, color));
    }
    private static Identifier id(String path) { return Identifier.parse("hoi:textures/gui/" + path + ".png"); }
    public static final class Wave {
        private static final int EVERY = 10000;
        private long last = -1, next = -1;
        public long shown(double delay) {
            long now = UiGlow.clock();
            if (next < 0 || now >= next) {
                if (next >= 0) last = now;
                next = now + EVERY + (long)(Math.random() * EVERY);
            }
            return last < 0 ? -1 : now - last - Math.round(delay * 1000);
        }
    }
    private static final class Capture extends GuiRenderState {
        private GuiElementRenderState element;
        @Override public void addGuiElement(GuiElementRenderState added) { element = added; }
    }
    private record Element(GuiElementRenderState blit, TextureSetup textureSetup, Layer layer, int[] size, int[] painted, double shown, int color) implements GuiElementRenderState {
        @Override public RenderPipeline pipeline() { return PIPELINE; }
        @Override public ScreenRectangle scissorArea() { return blit.scissorArea(); }
        @Override public ScreenRectangle bounds() { return blit.bounds(); }
        @Override public void buildVertices(VertexConsumer to) {
            double[] middle = layer.place(.5, .5, size[0], size[1], painted[0], painted[1], shown);
            blit.buildVertices(new Vertices(to, this, layer.clipped() ? 0 : Math.floor(middle[1])));
        }
    }
    private record Vertices(VertexConsumer to, Element element, double turns) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(element.color); return this; }
        @Override public VertexConsumer setColor(int ignored) { to.setColor(element.color); return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            double[] at = element.layer.place(u, v, element.size[0], element.size[1], element.painted[0], element.painted[1], element.shown);
            to.setUv(u, v).setUv2((int)Math.round(at[0] * FIXED), (int)Math.round((at[1] - turns) * FIXED));
            return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
