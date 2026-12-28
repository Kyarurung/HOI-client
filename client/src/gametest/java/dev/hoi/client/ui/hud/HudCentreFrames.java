package dev.hoi.client.ui.hud;

import com.google.gson.JsonArray;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.renderer.state.gui.TiledBlitRenderState;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fc;

public final class HudCentreFrames {
    private static final String FOLDER = System.getenv("HOI_CENTRE");
    public static final boolean ON = FOLDER != null;
    private static final int SCALE = 2, ABOVE = 90, BESIDE = 24, SMALL = 260;
    private HudCentreFrames() {}
    public static void take(Minecraft client, String name) {
        if (client.getWindow().getGuiScale() == SCALE) untimed(client, () -> record(client, name));
    }
    private static void untimed(Minecraft client, Runnable work) {
        long start = Util.getMillis();
        work.run();
        long now = Util.getMillis();
        var timer = client.getDeltaTracker();
        HudPieceChecks.write(timer, "lastMs", Math.min(now, (long) HudPieceChecks.read(timer, "lastMs") + now - start));
    }
    private static void record(Minecraft client, String name) {
        var held = new GuiRenderState[1];
        var before = HudFrameChecks.observer;
        HudFrameChecks.observer = state -> held[0] = state;
        client.gameRenderer.extract(DeltaTracker.ONE, true);
        HudFrameChecks.observer = before;
        var pieces = new JsonArray();
        var near = new ArrayList<int[]>();
        if (held[0] != null) {
            for (Object node : HudPieceChecks.nodes(held[0])) {
                if (HudPieceChecks.read(node, "elementStates") instanceof List<?> elements) for (Object element : elements) element(pieces, near, (GuiElementRenderState) element);
                if (HudPieceChecks.read(node, "itemStates") instanceof List<?> items) for (Object item : items) other(pieces, (ScreenArea) item);
                if (HudPieceChecks.read(node, "picturesInPictureStates") instanceof List<?> pictures) for (Object picture : pictures) other(pieces, (ScreenArea) picture);
                if (HudPieceChecks.read(node, "textStates") instanceof List<?> texts) {
                    for (Object text : texts) text(pieces, near, (GuiTextRenderState) text);
                    texts.clear();
                }
            }
        }
        client.gameRenderer.render();
        RenderSystem.getDevice().createCommandEncoder().submit();
        var target = Path.of(FOLDER, System.getProperty("hoi.testSuite", "all"));
        try {
            Files.createDirectories(target);
            Files.writeString(target.resolve(name + ".json"), pieces.toString());
        } catch (IOException failure) { throw new UncheckedIOException(failure); }
        Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> untimed(client, () -> { try (image) { save(target.resolve(name + ".gz"), image, near); } }));
    }
    private static void save(Path path, NativeImage image, List<int[]> near) {
        int width = image.getWidth(), height = image.getHeight();
        int[] pixels = image.getPixelsABGR();
        var keep = new boolean[pixels.length];
        for (int[] box : near)
            for (int y = Math.max(0, box[1] - ABOVE), bottom = Math.min(height, box[3] + ABOVE); y < bottom; y++)
                java.util.Arrays.fill(keep, y * width + Math.clamp(box[0] - BESIDE, 0, width), y * width + Math.clamp(box[2] + BESIDE, 0, width), true);
        var bytes = ByteBuffer.allocate(8 + pixels.length * 3).putInt(width).putInt(height);
        for (int i = 0; i < pixels.length; i++) {
            int pixel = keep[i] ? pixels[i] : 0;
            bytes.put((byte) pixel).put((byte) (pixel >> 8)).put((byte) (pixel >> 16));
        }
        try (var out = new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(path))) {{ def.setLevel(Deflater.BEST_SPEED); }}) { out.write(bytes.array()); }
        catch (IOException failure) { throw new UncheckedIOException(failure); }
    }
    private static void element(JsonArray pieces, List<int[]> near, GuiElementRenderState element) {
        var bounds = element.bounds();
        if (bounds == null) return;
        var piece = new JsonArray();
        if (element instanceof ColoredRectangleRenderState fill) {
            piece.add("f");
            piece.add(Integer.toHexString(fill.col1()) + "/" + Integer.toHexString(fill.col2()));
            quad(piece, fill.pose(), fill.x0(), fill.y0(), fill.x1(), fill.y1());
            area(piece, bounds);
            pieces.add(piece);
            return;
        }
        var view = element.textureSetup().texure0();
        String name = view == null ? element.getClass().getSimpleName() : HudFrameChecks.name(view);
        if (element instanceof BlitRenderState blit) {
            piece.add("p");
            piece.add(name);
            quad(piece, blit.pose(), blit.x0(), blit.y0(), blit.x1(), blit.y1());
            area(piece, bounds);
            numbers(piece, blit.u0(), blit.u1(), blit.v0(), blit.v1());
            piece.add(Integer.toHexString(blit.color()));
        } else if (element instanceof TiledBlitRenderState tiled) {
            piece.add("p");
            piece.add(name);
            quad(piece, tiled.pose(), tiled.x0(), tiled.y0(), tiled.x1(), tiled.y1());
            area(piece, bounds);
            numbers(piece, tiled.u0(), tiled.u1(), tiled.v0(), tiled.v1());
            piece.add(Integer.toHexString(tiled.color()));
            numbers(piece, tiled.tileWidth(), tiled.tileHeight());
        } else {
            piece.add("o");
            piece.add(name.isEmpty() ? element.getClass().getSimpleName() : name);
            quad(piece, null, bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
            area(piece, bounds);
        }
        pieces.add(piece);
        if (bounds.width() <= SMALL && bounds.height() <= SMALL) near(near, bounds);
    }
    private static void other(JsonArray pieces, ScreenArea item) {
        var bounds = item.bounds();
        if (bounds == null) return;
        var piece = new JsonArray();
        piece.add("o");
        piece.add(item.getClass().getSimpleName());
        quad(piece, null, bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
        area(piece, bounds);
        pieces.add(piece);
    }
    private static void text(JsonArray pieces, List<int[]> near, GuiTextRenderState state) {
        var bounds = state.bounds();
        if (bounds == null) return;
        var font = (Font) HudPieceChecks.read(state, "font");
        var text = (FormattedCharSequence) HudPieceChecks.read(state, "text");
        int x = (int) HudPieceChecks.read(state, "x"), y = (int) HudPieceChecks.read(state, "y"), color = (int) HudPieceChecks.read(state, "color");
        var label = new StringBuilder();
        var stops = new JsonArray();
        var colors = new JsonArray();
        var end = new float[1];
        text.accept((index, style, point) -> {
            label.appendCodePoint(point);
            stops.add(Math.round((x + end[0]) * 100) / 100.);
            end[0] += font.getSplitter().stringWidth(FormattedCharSequence.codepoint(point, style));
            colors.add(style.getColor() == null ? color & 0xFFFFFF : style.getColor().getValue());
            return true;
        });
        stops.add(Math.round((x + end[0]) * 100) / 100.);
        var piece = new JsonArray();
        piece.add("t");
        piece.add(label.toString());
        quad(piece, state.pose, x, y, x + end[0], y + font.lineHeight);
        area(piece, bounds);
        piece.add(stops);
        piece.add(colors);
        piece.add(Integer.toHexString(color));
        pieces.add(piece);
        near(near, bounds);
    }
    private static void near(List<int[]> near, ScreenRectangle bounds) { near.add(new int[]{bounds.left() * SCALE, bounds.top() * SCALE, bounds.right() * SCALE, bounds.bottom() * SCALE}); }
    private static void quad(JsonArray piece, Matrix3x2fc pose, float x0, float y0, float x1, float y1) {
        var values = new JsonArray();
        if (pose == null) numbers(values, 1, 0, 0, 1, 0, 0);
        else numbers(values, pose.m00(), pose.m01(), pose.m10(), pose.m11(), pose.m20(), pose.m21());
        numbers(values, x0, y0, x1, y1);
        piece.add(values);
    }
    private static void area(JsonArray piece, ScreenRectangle bounds) {
        var values = new JsonArray();
        numbers(values, bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
        piece.add(values);
    }
    private static void numbers(JsonArray to, float... values) { for (float value : values) to.add(Math.round(value * 100000d) / 100000d); }
}
