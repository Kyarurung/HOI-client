package dev.hoi.client.screen.focus;

import dev.hoi.protocol.focus.FocusPayloads.Node;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FocusLinksTest {
    private static Node node(double x, double y, boolean done, List<List<Integer>> parents, Integer... exclusive) {
        return new Node("focus", "중점", "", "", x, y, parents, List.of(exclusive), done ? "완료" : "잠김", 0, false);
    }
    private static List<String> drawn(Node... nodes) {
        return FocusLinks.pieces(List.of(nodes)).stream().map(piece -> piece.texture().getPath().replaceAll("textures/gui/|focus/link/|frame_|[.]png", "")
                + " " + piece.x() + "," + piece.y() + " " + piece.width() + "x" + piece.height()).toList();
    }
    @Test void linksUseTheSourceCornersAndColours() {
        var parent = node(1, 0, false, List.of()); var completed = node(7, 0, true, List.of()); var either = List.of(List.of(0, 5));
        assertEquals(List.of("up_down_left_right/2 87,155 16x16",
                "left_right/2 7,155 80x16", "down_right/2 -9,155 16x16",
                "left_right/3 103,155 176x16", "down_left_right/3 279,155 16x16", "left_right/3 295,155 176x16", "down_left/3 471,155 16x16",
                "up_down/2 -9,171 16x57", "up_down/2 87,171 16x57", "up_down/3 279,171 16x57", "up_down/3 471,171 16x225",
                "up_left/1 663,155 16x16", "left_right/1 487,155 176x16", "down_left_right/1 471,155 16x16", "left_right/1 295,155 176x16", "down_right/1 279,155 16x16",
                "up_down/1 279,171 16x57", "up_down/1 471,171 16x225"),
                drawn(parent, node(0, 1, false, List.of(List.of(0))), node(1, 1, false, List.of(List.of(0))), node(3, 1, false, either), node(5, 2, false, either), completed));
    }
    @Test void exclusiveMarksShowTheCompletedSide() {
        assertEquals(List.of("exclusive 95,130 96x12", "exclusive_mark/1 79,120 32x32", "exclusive_mark/2 175,120 32x32", "exclusive_mark/0 127,120 32x32"), row(false, false));
        assertEquals(List.of("exclusive_done 95,130 96x12", "exclusive_mark/1 79,120 32x32"), row(true, false));
        assertEquals(List.of("exclusive_done 95,130 96x12", "exclusive_mark/2 175,120 32x32"), row(false, true));
        assertEquals(List.of("exclusive_done 95,130 96x12", "exclusive_done 383,130 96x12", "exclusive_mark/2 463,120 32x32"),
                drawn(node(0, 0, false, List.of(), 1, 2), node(3, 0, false, List.of(), 0, 2), node(6, 0, true, List.of(), 0, 1), node(3, 1, false, List.of(), 0)));
    }
    private static List<String> row(boolean first, boolean second) { return drawn(node(0, 0, first, List.of()), node(3, 0, second, List.of(), 0)); }
}
