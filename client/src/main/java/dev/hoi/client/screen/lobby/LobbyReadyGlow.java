package dev.hoi.client.screen.lobby;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class LobbyReadyGlow {
    private static final String BASE = "play_button_ready", MASK = "play_button_mask", PATTERN = "play_button_scroll";
    private static final Identifier ID = Identifier.fromNamespaceAndPath("hoi", "lobby/ready_glow");
    private static final long SWEEP = 2000, REST = 200;
    private static DynamicTexture texture;
    private static int[] base;
    private static float[] light, pattern;
    private static int width, height, period;
    private static double shown = -1;
    private LobbyReadyGlow() {}
    public static void clear() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(ID);
        texture = null;
        base = null;
        light = pattern = null;
        shown = -1;
    }
    static double phase(long millis) { return Math.min(1, Math.floorMod(millis, SWEEP + REST) / (double)SWEEP); }
    static boolean draw(GuiGraphicsExtractor g, long millis, float x, float y, float w, float h) {
        if (base == null && !load()) return false;
        double phase = phase(millis);
        if (phase != shown) paint(phase);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(w / width, h / height);
        g.blit(ID, 0, 0, width, height, 0, 1, 0, 1);
        g.pose().popMatrix();
        return true;
    }
    private static NativeImage read(String name) throws IOException {
        try (var input = Minecraft.getInstance().getResourceManager().open(Identifier.fromNamespaceAndPath("hoi", "textures/gui/lobby/" + name + ".png"))) { return NativeImage.read(input); }
    }
    private static boolean load() {
        try (var face = read(BASE); var mask = read(MASK); var sweep = read(PATTERN)) {
            width = face.getWidth();
            height = face.getHeight();
            period = sweep.getHeight();
            int[] pixels = face.getPixels();
            float[] lit = new float[width * height], beam = new float[height * period * 3];
            for (int i = 0; i < lit.length; i++) lit[i] = (mask.getPixel(i % width * mask.getWidth() / width, i / width * mask.getHeight() / height) >>> 24) / 255f;
            for (int row = 0; row < height; row++) {
                double across = Mth.positiveModulo(row + .5 - height / 2.0 + sweep.getWidth() / 2.0 - .5, sweep.getWidth());
                int left = (int)across;
                float part = (float)(across - left);
                for (int step = 0; step < period; step++) {
                    int near = sweep.getPixel(left, step), far = sweep.getPixel((left + 1) % sweep.getWidth(), step);
                    for (int channel = 0; channel < 3; channel++)
                        beam[(row * period + step) * 3 + channel] = Mth.lerp(part, glow(near, channel), glow(far, channel));
                }
            }
            texture = new DynamicTexture(ID::getPath, width, height, false);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
            base = pixels;
            light = lit;
            pattern = beam;
            return true;
        } catch (IOException missing) { return false; }
    }
    private static float glow(int pixel, int channel) { return (pixel >>> 16 - channel * 8 & 255) * (pixel >>> 24) / 255f; }
    private static void paint(double phase) {
        var pixels = texture.getPixels();
        for (int column = 0; column < width; column++) {
            double down = Mth.positiveModulo(period / 2.0 - .5 - (column + .5 - width / 2.0 - period * phase), period);
            int from = (int)down, to = (from + 1) % period;
            float part = (float)(down - from);
            for (int row = 0; row < height; row++) {
                int index = row * width + column, color = base[index];
                float lit = light[index];
                if (lit > 0) {
                    int mixed = color & 0xFF000000;
                    for (int channel = 0; channel < 3; channel++) {
                        int shift = 16 - channel * 8;
                        float added = Mth.lerp(part, pattern[(row * period + from) * 3 + channel], pattern[(row * period + to) * 3 + channel]) * lit;
                        mixed |= Math.min(255, Math.round((color >>> shift & 255) + added)) << shift;
                    }
                    color = mixed;
                }
                pixels.setPixel(column, row, color);
            }
        }
        texture.upload();
        shown = phase;
    }
}
