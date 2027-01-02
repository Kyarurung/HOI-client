package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class UiGlow {
    private record Animation(int width, int height, List<int[]> frames, List<Blend> blends) {}
    private static final class Blend {
        private final Identifier id;
        private final DynamicTexture texture;
        private int shade = -1, used;
        private Blend(Identifier id, DynamicTexture texture) { this.id = id; this.texture = texture; }
    }
    private static final int LONGEST_STEP = 250;
    private static final Map<String, Animation> ANIMATIONS = new HashMap<>();
    private static final Map<String, long[]> CLOCKS = new HashMap<>();
    private static GuiGraphicsExtractor canvas;
    private static long now, held = -1;
    private static int turn;
    private UiGlow() {}
    public static void clear() {
        ANIMATIONS.values().forEach(animation -> animation.blends().forEach(blend -> Minecraft.getInstance().getTextureManager().release(blend.id)));
        ANIMATIONS.clear(); CLOCKS.clear(); canvas = null; now = turn = 0;
    }
    public static void hold(long millis) { held = millis; }
    public static long clock() { return held < 0 ? Util.getMillis() : held; }
    public static long shown(String key) { return CLOCKS.containsKey(key) ? CLOCKS.get(key)[1] : 0; }
    public static int frames(String path) { return animation(path).frames().size(); }
    public static void draw(GuiGraphicsExtractor g, String key, String path, float x, float y, float w, float h) { draw(g, key, path, 1, x, y, w, h, 0xFFFFFFFF); }
    public static void drawSmooth(GuiGraphicsExtractor g, String key, String path, float x, float y, float w, float h) {
        var id = shown(g, key, path, 1);
        if (id != null) UiAssets.smooth(g, id, x, y, w, h);
    }
    public static void draw(GuiGraphicsExtractor g, String key, String path, double fps, float x, float y, float w, float h, int tint) {
        var id = shown(g, key, path, fps);
        if (id == null) return;
        var animation = animation(path);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / animation.width(), h / animation.height());
        g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, animation.width(), animation.height(), animation.width(), animation.height(), animation.width(), animation.height(), tint);
        g.pose().popMatrix();
    }
    public static void border(GuiGraphicsExtractor g, String key, String path, double fps, float x, float y, int w, int h, int inset, int edge, int foot, float scale) {
        var id = shown(g, key, path, fps);
        if (id == null) return;
        var animation = animation(path);
        int right = animation.width() - inset, bottom = animation.height() - inset - edge + foot;
        int[] xs = {0, edge, w - edge, w}, ys = {0, edge, h - foot, h}, us = {inset, inset + edge, right - edge, right}, vs = {inset, inset + edge, bottom - foot, bottom};
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++)
            if (row != 1 || col != 1) g.blit(id, xs[col], ys[row], xs[col + 1], ys[row + 1], us[col] / (float)animation.width(), us[col + 1] / (float)animation.width(), vs[row] / (float)animation.height(), vs[row + 1] / (float)animation.height());
        g.pose().popMatrix();
    }
    private static Identifier shown(GuiGraphicsExtractor g, String key, String path, double fps) {
        if (g != canvas) { canvas = g; now = Util.getMillis(); turn++; }
        long[] clock = CLOCKS.computeIfAbsent(key, ignored -> new long[]{now, 0});
        clock[1] += Math.min(now - clock[0], LONGEST_STEP);
        clock[0] = now;
        var animation = animation(path);
        return animation.frames().isEmpty() ? null : blend(path, animation, (held < 0 ? clock[1] : held) * fps / 1000 % animation.frames().size());
    }
    public static int blendTexel(int from, int to, int step) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8)
            out |= ((from >>> shift & 0xFF) * (255 - step) + (to >>> shift & 0xFF) * step + 127) / 255 << shift;
        return out;
    }
    private static Identifier blend(String path, Animation animation, double phase) {
        int from = (int)phase, step = (int)Math.round((phase - from) * 255), shade = from << 8 | step;
        Blend blend = null;
        for (var each : animation.blends()) {
            if (each.shade == shade) { blend = each; break; }
            if (each.used != turn) blend = each;
        }
        if (blend == null) {
            var id = Identifier.fromNamespaceAndPath("hoi", "glow/" + path + "/" + animation.blends().size());
            blend = new Blend(id, new DynamicTexture(id::getPath, animation.width(), animation.height(), false));
            Minecraft.getInstance().getTextureManager().register(id, blend.texture);
            animation.blends().add(blend);
        }
        blend.used = turn;
        if (blend.shade == shade) return blend.id;
        int[] first = animation.frames().get(from), second = animation.frames().get((from + 1) % animation.frames().size());
        var pixels = blend.texture.getPixels();
        for (int i = 0; i < first.length; i++) pixels.setPixel(i % animation.width(), i / animation.width(), blendTexel(first[i], second[i], step));
        blend.texture.upload();
        blend.shade = shade;
        return blend.id;
    }
    private static Animation animation(String path) { return ANIMATIONS.computeIfAbsent(path, UiGlow::load); }
    private static Animation load(String path) {
        var frames = new ArrayList<int[]>();
        int width = 0, height = 0;
        while (true) {
            var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("hoi", "textures/gui/" + path + "/frame_" + frames.size() + ".png"));
            if (resource.isEmpty()) return new Animation(width, height, frames, new ArrayList<>());
            try (var input = resource.get().open(); var image = NativeImage.read(input)) {
                if (!frames.isEmpty() && (image.getWidth() != width || image.getHeight() != height)) throw new IOException("Glow frames differ in size: " + path);
                width = image.getWidth(); height = image.getHeight();
                frames.add(image.getPixels());
            } catch (IOException failure) {
                return new Animation(0, 0, List.of(), List.of());
            }
        }
    }
}
