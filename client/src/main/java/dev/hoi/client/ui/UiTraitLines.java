package dev.hoi.client.ui;

import dev.hoi.protocol.dialog.DialogView.TraitNode;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public enum UiTraitLines {
    COMMANDER(208, 55, 185, 15, true), MANUFACTURER(88, 112, 42, 102, false);
    record Piece(String picture, int x, int y, int width, int height, int color) {}
    private static final int SIZE = 8, LEFT = 0, RIGHT = 1, UP = 2, DOWN = 3, DRAWN = 1, SOLID = 2, HOVERED = 4, OWNED = 8;
    private final int width, height, jointX, jointY;
    private final boolean across;
    UiTraitLines(int width, int height, int jointX, int jointY, boolean across) {
        this.width = width; this.height = height; this.jointX = jointX; this.jointY = jointY; this.across = across;
    }
    public void draw(GuiGraphicsExtractor g, Map<String, TraitNode> nodes, String hovered) {
        for (var piece : pieces(nodes, hovered))
            g.blit(RenderPipelines.GUI_TEXTURED, Identifier.parse("hoi:textures/gui/commander/tree/line/" + piece.picture() + ".png"),
                    piece.x(), piece.y(), 0, 0, piece.width(), piece.height(), SIZE, SIZE, piece.color());
    }
    List<Piece> pieces(Map<String, TraitNode> nodes, String hovered) {
        var cells = new TreeMap<Integer, Map<Integer, int[]>>();
        nodes.forEach((id, child) -> {
            for (String name : child.parents()) {
                var parent = nodes.get(name);
                if (parent == null || (across ? child.column() <= parent.column() : child.row() <= parent.row())) continue;
                int style = DRAWN | (Math.max(1, child.needed()) >= child.parents().size() ? SOLID : 0) | (id.equals(hovered) ? HOVERED : 0) | (child.owned() && parent.owned() ? OWNED : 0);
                int column = child.column() - (across ? 1 : 0), row = child.row() - (across ? 0 : 1);
                mark(cells, parent.row(), parent.column(), across ? LEFT : UP, style);
                for (int x = Math.min(parent.column(), column); x < Math.max(parent.column(), column); x++) { mark(cells, parent.row(), x, RIGHT, style); mark(cells, parent.row(), x + 1, LEFT, style); }
                for (int y = Math.min(parent.row(), row); y < Math.max(parent.row(), row); y++) { mark(cells, y, column, DOWN, style); mark(cells, y + 1, column, UP, style); }
                mark(cells, row, column, across ? RIGHT : DOWN, style);
            }
        });
        var result = new ArrayList<Piece>();
        cells.forEach((row, columns) -> columns.forEach((column, sides) -> {
            int x = column * width + jointX, y = row * height + jointY, longX = width / 2 - 3, longY = height / 2 - 3, frame = 0, all = 0;
            for (int side = LEFT; side <= DOWN; side++) {
                int style = sides[side]; if (style == 0) continue;
                boolean flat = side < UP; frame |= 1 << side; all |= style;
                result.add(new Piece((style & SOLID) == 0 ? "dotted" : flat ? "horizontal" : "vertical", side == LEFT ? x - longX : side == RIGHT ? x + SIZE : x,
                        side == UP ? y - longY : side == DOWN ? y + SIZE : y, flat ? longX : SIZE, flat ? SIZE : longY, color(style)));
            }
            result.add(new Piece("mid/frame_" + ((all & SOLID) == 0 ? 0 : frame), x, y, SIZE, SIZE, color(all)));
        }));
        return result;
    }
    private static void mark(Map<Integer, Map<Integer, int[]>> cells, int row, int column, int side, int style) {
        cells.computeIfAbsent(row, key -> new TreeMap<>()).computeIfAbsent(column, key -> new int[4])[side] |= style;
    }
    private static int color(int style) { return (style & OWNED) != 0 ? 0xFF78EDA6 : (style & HOVERED) != 0 ? 0xFFFFFF00 : 0xFFABBFED; }
}
