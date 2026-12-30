package dev.hoi.client.screen.focus;

import dev.hoi.protocol.focus.FocusPayloads.Node;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

final class FocusLinks {
    record Piece(Identifier texture, int x, int y, int width, int height, float u, float v) {}
    private static final int COLUMN = 96, ROW = 145, SIZE = 16, STEM = 13, ARROW = 32;
    private List<Node> nodes;
    private List<Piece> pieces;
    void draw(GuiGraphicsExtractor g, List<Node> current, float panX, float panY, float zoom, int width, int top, int bottom) {
        if (nodes != current) { nodes = current; pieces = pieces(current); }
        float scale = zoom / 2;
        g.pose().pushMatrix(); g.pose().translate(panX, panY); g.pose().scale(scale);
        for (var piece : pieces) {
            float x = panX + piece.x() * scale, y = panY + piece.y() * scale;
            if (x < width && x + piece.width() * scale > 0 && y < bottom && y + piece.height() * scale > top)
                g.blit(piece.texture(), piece.x(), piece.y(), piece.x() + piece.width(), piece.y() + piece.height(), 0, piece.u(), 0, piece.v());
        }
        g.pose().popMatrix();
    }
    static List<Piece> pieces(List<Node> nodes) {
        var children = new HashMap<Integer, NavigableMap<Integer, Map<Integer, Boolean>>>();
        for (int child = 0; child < nodes.size(); child++) for (var group : nodes.get(child).parents()) for (int parent : group)
            if (nodes.get(child).y() > nodes.get(parent).y()) children.computeIfAbsent(parent, key -> new TreeMap<>())
                    .computeIfAbsent(column(nodes.get(child)), key -> new TreeMap<>()).merge(child, group.size() > 1, Boolean::logicalAnd);
        var closed = new HashMap<Integer, Set<Integer>>();
        for (int i = 0; i < nodes.size(); i++) for (int other : nodes.get(i).exclusive()) {
            closed.computeIfAbsent(i, key -> new TreeSet<>()).add(other);
            closed.computeIfAbsent(other, key -> new TreeSet<>()).add(i);
        }
        var result = new ArrayList<Piece>();
        for (int parent = 0; parent < nodes.size(); parent++) if (children.containsKey(parent)) links(result, nodes, nodes.get(parent), children.get(parent));
        for (int i = 0; i < nodes.size(); i++) exclusive(result, nodes.get(i), closed.getOrDefault(i, Set.of()).stream().map(nodes::get).toList());
        return List.copyOf(result);
    }
    private static void links(List<Piece> result, List<Node> nodes, Node parent, NavigableMap<Integer, Map<Integer, Boolean>> columns) {
        int start = column(parent), top = row(parent) + 157, color = done(parent) ? 0 : 2;
        var before = columns.headMap(start, false).descendingMap(); var after = columns.tailMap(start, false);
        result.add(link("up_down", color + dotted(columns), start, top - STEM, SIZE, STEM));
        result.add(link(shape(true, columns.containsKey(start), !before.isEmpty(), !after.isEmpty()), color + dotted(columns), start, top, SIZE, SIZE));
        for (var side : List.of(before, after)) {
            int from = start;
            for (int x : side.keySet()) {
                int frame = color + dotted(side.tailMap(x, true)); boolean further = side.higherKey(x) != null;
                result.add(link("left_right", frame, Math.min(from, x) + SIZE, top, Math.abs(x - from) - SIZE, SIZE));
                result.add(link(shape(false, true, side == after || further, side == before || further), frame, x, top, SIZE, SIZE));
                from = x;
            }
        }
        columns.forEach((x, below) -> below.forEach((child, dotted) ->
                result.add(link("up_down", color + (dotted ? 1 : 0), x, top + SIZE, SIZE, row(nodes.get(child)) + 76 - top - SIZE))));
    }
    private static void exclusive(List<Piece> result, Node node, List<Node> others) {
        var next = others.stream().filter(other -> other.y() == node.y() && other.x() > node.x()).min(Comparator.comparingDouble(Node::x)).orElse(null);
        if (next == null) return;
        boolean first = done(node), second = !first && done(next), closed = first || others.stream().anyMatch(FocusLinks::done);
        int x = column(node) + 88, end = column(next) - 72, y = row(node) + 108;
        if (end - x > ARROW) result.add(piece(closed ? "focus/link/exclusive_done" : "focus/link/exclusive", x + ARROW / 2, y + 10, end - x - ARROW, 12, 1, 1));
        if (first || !closed) result.add(piece("focus/link/exclusive_mark/frame_1", x, y, ARROW, ARROW, 1, 1));
        if (second || !closed) result.add(piece("focus/link/exclusive_mark/frame_2", end - ARROW, y, ARROW, ARROW, 1, 1));
        if (!closed) result.add(piece("focus/link/exclusive_mark/frame_0", (x + end - ARROW) / 2, y, ARROW, ARROW, 1, 1));
    }
    private static Piece link(String shape, int frame, int x, int y, int width, int height) {
        return piece("focus/link/" + shape + "/frame_" + frame, x, y, width, height, width / (float) SIZE, height / (float) SIZE);
    }
    private static Piece piece(String path, int x, int y, int width, int height, float u, float v) {
        return new Piece(Identifier.parse("hoi:textures/gui/" + path + ".png"), x, y, width, height, u, v);
    }
    private static String shape(boolean up, boolean down, boolean left, boolean right) {
        var sides = new StringJoiner("_");
        if (up) sides.add("up");
        if (down) sides.add("down");
        if (left) sides.add("left");
        if (right) sides.add("right");
        return sides.toString();
    }
    private static int dotted(Map<Integer, Map<Integer, Boolean>> columns) {
        return columns.values().stream().allMatch(below -> below.values().stream().allMatch(value -> value)) ? 1 : 0;
    }
    private static boolean done(Node node) { return node.status().equals("완료"); }
    private static int column(Node node) { return (int) Math.round(node.x() * COLUMN) - 9; }
    private static int row(Node node) { return (int) Math.round(node.y() * ROW); }
}
