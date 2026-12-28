package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.ColoredRectangleRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.renderer.state.gui.TiledBlitRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

final class HudPieceChecks {
    static final String IMAGE = "그림", TEXT = "글자", FILL = "바탕색", ITEM = "물건", OTHER = "기타";
    static final String LOST = "사라짐", CHANGED = "바뀜", TWICE = "두 번", FILM = "어두운 막", BURIED = "가려짐", PRESSED = "눌린 모양";
    private static final int SOLID = 235, INK = 24, LEAST = 4;
    private static final Alpha NONE = new Alpha(0, 0, new byte[0]);
    private static final Map<String, Alpha> images = new HashMap<>();
    private static final Field LABEL = field(GuiTextRenderState.class, "text"), INKED = field(GuiTextRenderState.class, "color");
    private HudPieceChecks() {}
    private record Alpha(int width, int height, byte[] values) {}
    record Piece(String kind, String name, int x, int y, int w, int h, int color, int order, BitSet ink, BitSet solid) {
        String key() { return kind + "|" + name.replaceAll("frame_\\d+(_[a-z]+)?$", "frame"); }
        boolean near(Piece other) { return Math.abs(x - other.x) <= 1 && Math.abs(y - other.y) <= 1 && Math.abs(w - other.w) <= 1 && Math.abs(h - other.h) <= 1; }
        boolean same(Piece other) { return name.equals(other.name) && color == other.color; }
        String place() { return x + "\t" + y + "\t" + w + "\t" + h; }
    }
    record Change(String type, Piece piece, String now, int visible, int total) {
        String line() { return type + "\t" + piece.kind() + "\t" + piece.name() + "\t" + piece.place() + "\t" + Integer.toHexString(piece.color()) + "\t" + 100 * visible / Math.max(1, total) + "\t" + now; }
    }
    private static Field field(Class<?> owner, String name) {
        try {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    static Object read(Object node, String name) {
        try { return field(node.getClass(), name).get(node); }
        catch (IllegalAccessException failure) { throw new AssertionError(failure); }
    }
    static void write(Object node, String name, Object value) {
        try { field(node.getClass(), name).set(node, value); }
        catch (IllegalAccessException failure) { throw new AssertionError(failure); }
    }
    static List<Piece> capture(ClientGameTestContext game) {
        var taken = new ArrayList<List<Piece>>();
        game.runOnClient(client -> HudFrameChecks.observer = state -> { if (taken.isEmpty()) taken.add(pieces(state)); });
        game.waitTicks(2);
        game.runOnClient(client -> HudFrameChecks.observer = null);
        if (taken.isEmpty()) throw new AssertionError("No frame was drawn");
        return taken.getFirst();
    }
    static List<Object> nodes(GuiRenderState state) {
        var result = new ArrayList<Object>();
        for (Object stratum : (List<?>) read(state, "strata")) for (Object node = stratum; node != null; node = read(node, "up")) result.add(node);
        return result;
    }
    private static List<Piece> pieces(GuiRenderState state) {
        var result = new ArrayList<Piece>();
        try {
            for (Object node : nodes(state)) {
                if (read(node, "elementStates") instanceof List<?> elements) for (Object element : elements) add(result, (GuiElementRenderState) element);
                if (read(node, "itemStates") instanceof List<?> items) for (Object item : items) block(result, ITEM, item.getClass().getSimpleName(), (ScreenArea) item, 0xFFFFFFFF);
                if (read(node, "picturesInPictureStates") instanceof List<?> pictures) for (Object picture : pictures) block(result, OTHER, picture.getClass().getSimpleName(), (ScreenArea) picture, 0xFFFFFFFF);
                if (read(node, "textStates") instanceof List<?> texts) for (Object text : texts) block(result, TEXT, label((FormattedCharSequence) LABEL.get(text)), (ScreenArea) text, INKED.getInt(text));
            }
        } catch (IllegalAccessException failure) { throw new AssertionError(failure); }
        return result;
    }
    private static String label(FormattedCharSequence text) {
        var label = new StringBuilder();
        text.accept((index, style, point) -> { label.appendCodePoint(point); return true; });
        return label.toString().replace('\t', ' ').replace('\n', ' ');
    }
    private static int[] box(ScreenArea area) {
        var bounds = area.bounds();
        if (bounds == null) return null;
        var window = Minecraft.getInstance().getWindow();
        int left = Math.max(0, bounds.left()), top = Math.max(0, bounds.top()), right = Math.min(window.getGuiScaledWidth(), bounds.right()), bottom = Math.min(window.getGuiScaledHeight(), bounds.bottom());
        return right <= left || bottom <= top ? null : new int[]{left, top, right - left, bottom - top};
    }
    private static void block(List<Piece> result, String kind, String name, ScreenArea area, int color) {
        var box = box(area);
        if (box == null || kind.equals(TEXT) && (name.isBlank() || color >>> 24 < INK && color >>> 24 != 0)) return;
        var ink = new BitSet();
        ink.set(0, box[2] * box[3]);
        result.add(new Piece(kind, name, box[0], box[1], box[2], box[3], color, result.size(), ink, new BitSet()));
    }
    private static void add(List<Piece> result, GuiElementRenderState element) {
        var box = box(element);
        if (box == null) return;
        if (element instanceof ColoredRectangleRenderState fill) {
            int low = Math.min(fill.col1() >>> 24, fill.col2() >>> 24), high = Math.max(fill.col1() >>> 24, fill.col2() >>> 24);
            if (high < INK) return;
            var ink = new BitSet();
            ink.set(0, box[2] * box[3]);
            result.add(new Piece(FILL, "#" + Integer.toHexString(fill.col1()) + "/" + Integer.toHexString(fill.col2()), box[0], box[1], box[2], box[3], fill.col1(), result.size(), ink, low >= SOLID ? ink : new BitSet()));
            return;
        }
        var view = element.textureSetup().texure0();
        String name = view == null ? element.getClass().getSimpleName() : HudFrameChecks.name(view);
        if (name.isEmpty()) name = element.getClass().getSimpleName();
        if (name.contains("textures/misc/vignette")) return;
        name = name.replaceAll("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}(/\\d+)?", "*");
        if (element instanceof BlitRenderState blit) image(result, name, box, blit.pose(), blit.x0(), blit.y0(), blit.x1(), blit.y1(), blit.x1() - blit.x0(), blit.y1() - blit.y0(), blit.u0(), blit.u1(), blit.v0(), blit.v1(), blit.color());
        else if (element instanceof TiledBlitRenderState tiled) image(result, name, box, tiled.pose(), tiled.x0(), tiled.y0(), tiled.x1(), tiled.y1(), tiled.tileWidth(), tiled.tileHeight(), tiled.u0(), tiled.u1(), tiled.v0(), tiled.v1(), tiled.color());
        else block(result, OTHER, name, element, 0xFFFFFFFF);
    }
    private static void image(List<Piece> result, String name, int[] box, Matrix3x2fc pose, float x0, float y0, float x1, float y1, float tileWidth, float tileHeight, float u0, float u1, float v0, float v1, int color) {
        var alpha = alpha(name);
        var back = new Matrix3x2f(pose).invert();
        var point = new Vector2f();
        var ink = new BitSet();
        var solid = new BitSet();
        for (int y = 0; y < box[3]; y++) for (int x = 0; x < box[2]; x++) {
            back.transformPosition(box[0] + x + .5f, box[1] + y + .5f, point);
            if (point.x < Math.min(x0, x1) || point.x >= Math.max(x0, x1) || point.y < Math.min(y0, y1) || point.y >= Math.max(y0, y1)) continue;
            int value = 255;
            if (alpha.width() > 0) {
                float u = u0 + (point.x - x0) % tileWidth / tileWidth * (u1 - u0), v = v0 + (point.y - y0) % tileHeight / tileHeight * (v1 - v0);
                value = alpha.values()[Math.clamp((int) (v * alpha.height()), 0, alpha.height() - 1) * alpha.width() + Math.clamp((int) (u * alpha.width()), 0, alpha.width() - 1)] & 255;
            }
            value = value * (color >>> 24) / 255;
            if (value >= INK) ink.set(y * box[2] + x);
            if (alpha.width() > 0 && value >= SOLID) solid.set(y * box[2] + x);
        }
        if (!ink.isEmpty()) result.add(new Piece(IMAGE, name.replace("hoi:textures/gui/", "").replace(".png", ""), box[0], box[1], box[2], box[3], color, result.size(), ink, solid));
    }
    private static Alpha alpha(String name) {
        return images.computeIfAbsent(name, key -> {
            var id = Identifier.tryParse(key);
            var resource = id == null ? java.util.Optional.<net.minecraft.server.packs.resources.Resource>empty() : Minecraft.getInstance().getResourceManager().getResource(id);
            if (resource.isEmpty() || !key.endsWith(".png")) return NONE;
            try (var input = resource.get().open(); var image = NativeImage.read(input)) {
                var values = new byte[image.getWidth() * image.getHeight()];
                for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) values[y * image.getWidth() + x] = (byte) (image.getPixel(x, y) >>> 24);
                return new Alpha(image.getWidth(), image.getHeight(), values);
            } catch (IOException failure) { throw new UncheckedIOException(failure); }
        });
    }
    private static Map<String, List<Piece>> index(List<Piece> pieces) {
        var result = new HashMap<String, List<Piece>>();
        for (var piece : pieces) result.computeIfAbsent(piece.key(), key -> new ArrayList<>()).add(piece);
        return result;
    }
    private static List<Piece> beside(Map<String, List<Piece>> index, Piece piece) { return index.getOrDefault(piece.key(), List.of()).stream().filter(piece::near).toList(); }
    private static void paint(BitSet cover, Piece piece, int width) {
        for (int i = piece.solid().nextSetBit(0); i >= 0; i = piece.solid().nextSetBit(i + 1)) cover.set((piece.y() + i / piece.w()) * width + piece.x() + i % piece.w());
    }
    private static int visible(BitSet cover, Piece piece, int width) {
        int count = 0;
        for (int i = piece.ink().nextSetBit(0); i >= 0; i = piece.ink().nextSetBit(i + 1)) if (!cover.get((piece.y() + i / piece.w()) * width + piece.x() + i % piece.w())) count++;
        return count;
    }
    static boolean shown(List<Piece> pieces, String name, int x, int y, int width) {
        var above = new BitSet();
        for (var piece : pieces.reversed()) {
            if (piece.name().equals(name) && x >= piece.x() && x < piece.x() + piece.w() && y >= piece.y() && y < piece.y() + piece.h()) return !above.get(y * width + x);
            paint(above, piece, width);
        }
        return false;
    }
    static List<Piece> absent(List<Piece> first, List<Piece> expected, List<Piece> actual) {
        var steady = index(first);
        var now = index(actual);
        return expected.stream().filter(piece -> beside(steady, piece).stream().anyMatch(piece::same) && beside(now, piece).stream().noneMatch(piece::same)).toList();
    }
    static List<Change> changes(List<Piece> first, List<Piece> before, List<Piece> after, BitSet cover, int width, int height) {
        var result = new ArrayList<Change>();
        var steady = index(first);
        var old = index(before);
        var now = index(after);
        var fresh = after.stream().filter(piece -> beside(old, piece).isEmpty()).toList();
        fresh.forEach(piece -> paint(cover, piece, width));
        for (var piece : before) {
            if (beside(steady, piece).stream().noneMatch(piece::same)) continue;
            int total = piece.ink().cardinality(), visible = visible(cover, piece, width);
            if (visible < LEAST || visible * 100 < total * 3) continue;
            var matches = beside(now, piece);
            if (matches.isEmpty()) result.add(new Change(now.containsKey(piece.kind() + "|" + piece.name() + "_selected") ? PRESSED : LOST, piece, "", visible, total));
            else if (matches.stream().noneMatch(piece::same)) result.add(new Change(CHANGED, piece, matches.getFirst().name() + " " + Integer.toHexString(matches.getFirst().color()), visible, total));
            else if (matches.size() > beside(old, piece).size()) result.add(new Change(TWICE, piece, Integer.toString(matches.size()), visible, total));
        }
        for (var piece : fresh) if (piece.w() * piece.h() >= width * height * .9 && piece.ink().cardinality() >= width * height * .9 && piece.solid().cardinality() < width * height * .5) result.add(new Change(FILM, piece, "", piece.ink().cardinality(), width * height));
        var above = new BitSet();
        var own = new java.util.HashSet<>(fresh);
        for (var piece : after.reversed()) {
            int total = piece.ink().cardinality(), visible = visible(above, piece, width);
            if (own.contains(piece) && visible * 100 <= total * 5 && (piece.kind().equals(TEXT) || piece.w() * piece.h() <= 4096)) result.add(new Change(BURIED, piece, "", visible, total));
            paint(above, piece, width);
        }
        return result;
    }
}
