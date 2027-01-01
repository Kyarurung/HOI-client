package dev.hoi.client.loading;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Util;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class LoadingPicture {
    record Fit(float y, float height) {}
    private static CompletableFuture<NativeImage> next;
    private static DynamicTexture shown;
    private LoadingPicture() {}
    static void prepare() {
        if (next == null) next = CompletableFuture.supplyAsync(() -> decode(LoadingTexts.any(LoadingTexts.ALL.images())), Util.backgroundExecutor());
    }
    static boolean prepared() { return next != null && next.isDone(); }
    static void turn() {
        prepare();
        var image = next.join();
        next = null;
        release();
        shown = new DynamicTexture(() -> "HOI loading picture", image);
    }
    static void release() {
        if (shown != null) shown.close();
        shown = null;
    }
    static void discard() {
        release();
        if (next != null) next.thenAccept(NativeImage::close);
        next = null;
    }
    static NativeImage decode(String name) {
        try (var input = LoadingPicture.class.getResourceAsStream("/assets/hoi/loading/" + name + ".jpg"); var stack = MemoryStack.stackPush()) {
            var bytes = input.readAllBytes();
            var data = MemoryUtil.memAlloc(bytes.length);
            try {
                var width = stack.mallocInt(1);
                var height = stack.mallocInt(1);
                var pixels = STBImage.stbi_load_from_memory(data.put(bytes).flip(), width, height, stack.mallocInt(1), 4);
                if (pixels == null) throw new IOException(name + ": " + STBImage.stbi_failure_reason());
                return new NativeImage(NativeImage.Format.RGBA, width.get(0), height.get(0), true, MemoryUtil.memAddress(pixels));
            } finally { MemoryUtil.memFree(data); }
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    static Fit fit(int screenWidth, int screenHeight, int width, int height) {
        float fitted = Math.max((float)screenWidth * height / width, screenHeight);
        return new Fit((screenHeight - fitted) / 2, fitted);
    }
    static void draw(GuiGraphicsExtractor g) {
        var image = shown.getPixels();
        var fit = fit(g.guiWidth(), g.guiHeight(), image.getWidth(), image.getHeight());
        float top = -fit.y() / fit.height();
        g.blit(shown.getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR), 0, 0, g.guiWidth(), g.guiHeight(), 0, 1, top, 1 - top);
    }
}
