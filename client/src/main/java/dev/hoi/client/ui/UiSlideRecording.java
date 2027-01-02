package dev.hoi.client.ui;

import dev.hoi.client.mixin.gui.GuiTextStateAccess;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;

final class UiSlideRecording extends GuiRenderState {
    private enum Mark { STRATUM, UP, BLUR }
    private final List<Object> parts = new ArrayList<>();
    private final BitSet still = new BitSet();
    private int stillDepth;
    void still(Runnable draw) {
        stillDepth++;
        try { draw.run(); } finally { stillDepth--; }
    }
    private void add(Object part) {
        if (parts == null) return;
        if (stillDepth > 0) still.set(parts.size());
        parts.add(part);
    }
    @Override public void nextStratum() { add(Mark.STRATUM); }
    @Override public void up() { add(Mark.UP); }
    @Override public void blurBeforeThisStratum() { add(Mark.BLUR); }
    @Override public void addGuiElement(GuiElementRenderState element) { add(element); }
    @Override public void addText(GuiTextRenderState text) { add(text); }
    @Override public void addItem(GuiItemRenderState item) { add(item); }
    @Override public void addPicturesInPictureState(PictureInPictureRenderState picture) { add(picture); }
    boolean empty() { return parts.stream().allMatch(Mark.class::isInstance); }
    void replay(GuiRenderState to, int dx, int dy, double alpha, boolean leaving) {
        for (int i = 0; i < parts.size(); i++) {
            var part = parts.get(i);
            if (leaving && part == Mark.BLUR) continue;
            if (part instanceof Mark || !leaving && (still.get(i) || alpha >= 1 && dx == 0 && dy == 0)) put(to, part);
            else if (!still.get(i)) move(to, part, dx, dy, (float)alpha);
        }
    }
    void replay(GuiRenderState to) { for (var part : parts) put(to, part); }
    void replay(GuiRenderState to, int dx, int dy, Predicate<ScreenRectangle> moving) {
        for (int i = 0; i < parts.size(); i++) {
            var part = parts.get(i);
            if (part instanceof Mark) put(to, part);
            else if (!still.get(i) && part instanceof ScreenArea area && area.bounds() != null && moving.test(area.bounds())) move(to, part, dx, dy, 1);
        }
    }
    void replayStill(GuiRenderState to, Predicate<ScreenRectangle> moving) {
        for (int i = 0; i < parts.size(); i++) {
            var part = parts.get(i);
            if (part instanceof Mark || still.get(i) || part instanceof ScreenArea area && area.bounds() != null && !moving.test(area.bounds())) put(to, part);
        }
    }
    private static void put(GuiRenderState to, Object part) {
        switch (part) {
            case Mark mark -> { switch (mark) { case STRATUM -> to.nextStratum(); case UP -> to.up(); case BLUR -> to.blurBeforeThisStratum(); } }
            case GuiElementRenderState element -> to.addGuiElement(element);
            case GuiTextRenderState text -> to.addText(text);
            case GuiItemRenderState item -> to.addItem(item);
            case PictureInPictureRenderState picture -> to.addPicturesInPictureState(picture);
            default -> throw new IllegalStateException();
        }
    }
    private static void move(GuiRenderState to, Object part, int dx, int dy, float alpha) {
        switch (part) {
            case GuiElementRenderState element -> {
                if (UiSlideElement.hidden(element.scissorArea(), dx, dy)) return;
                var textures = element.textureSetup();
                if (closed(textures.texure0()) || closed(textures.texure1()) || closed(textures.texure2())) return;
                to.addGuiElement(new UiSlideElement(element, dx, dy, alpha));
            }
            case GuiTextRenderState text -> {
                if (UiSlideElement.hidden(text.scissor, dx, dy)) return;
                var state = (GuiTextStateAccess)(Object)text;
                to.addText(new GuiTextRenderState(state.hoiFont(), state.hoiText(), new Matrix3x2f(text.pose).translateLocal(dx, dy), state.hoiX(), state.hoiY(),
                        UiSlideElement.faded(state.hoiColor(), alpha), UiSlideElement.faded(state.hoiBackground(), alpha), state.hoiShadow(), state.hoiEmpty(), UiSlideElement.clipped(text.scissor, dx, dy)));
            }
            case GuiItemRenderState item -> {
                if (UiSlideElement.hidden(item.scissorArea(), dx, dy)) return;
                to.addItem(new GuiItemRenderState(new Matrix3x2f(item.pose()).translateLocal(dx, dy), item.itemStackRenderState(),
                        item.x(), item.y(), UiSlideElement.clipped(item.scissorArea(), dx, dy)));
            }
            default -> put(to, part);
        }
    }
    private static boolean closed(com.mojang.renderpearl.api.textures.GpuTextureView texture) { return texture != null && texture.isClosed(); }
}
