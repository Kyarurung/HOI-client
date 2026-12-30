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
        assertEquals(List.of("up_down/2 87,144 16x13", "up_down_left_right/2 87,157 16x16",
                "left_right/2 7,157 80x16", "down_right/2 -9,157 16x16",
                "left_right/3 103,157 176x16", "down_left_right/3 279,157 16x16", "left_right/3 295,157 176x16", "down_left/3 471,157 16x16",
                "up_down/2 -9,173 16x48", "up_down/2 87,173 16x48", "up_down/3 279,173 16x48", "up_down/3 471,173 16x193",
                "up_down/1 663,144 16x13", "up_left/1 663,157 16x16", "left_right/1 487,157 176x16", "down_left_right/1 471,157 16x16", "left_right/1 295,157 176x16", "down_right/1 279,157 16x16",
                "up_down/1 279,173 16x48", "up_down/1 471,173 16x193"),
                drawn(parent, node(0, 1, false, List.of(List.of(0))), node(1, 1, false, List.of(List.of(0))), node(3, 1, false, either), node(5, 2, false, either), completed));
    }
    @Test void exclusiveMarksShowTheCompletedSide() {
        assertEquals(List.of("exclusive 95,118 96x12", "exclusive_mark/1 79,108 32x32", "exclusive_mark/2 175,108 32x32", "exclusive_mark/0 127,108 32x32"), row(false, false));
        assertEquals(List.of("exclusive_done 95,118 96x12", "exclusive_mark/1 79,108 32x32"), row(true, false));
        assertEquals(List.of("exclusive_done 95,118 96x12", "exclusive_mark/2 175,108 32x32"), row(false, true));
        assertEquals(List.of("exclusive_done 95,118 96x12", "exclusive_done 383,118 96x12", "exclusive_mark/2 463,108 32x32"),
                drawn(node(0, 0, false, List.of(), 1, 2), node(3, 0, false, List.of(), 0, 2), node(6, 0, true, List.of(), 0, 1), node(3, 1, false, List.of(), 0)));
    }
    @Test void inlaysKeepTheSourceDistanceFromTheLeftmostFocus() {
        assertEquals(173, FocusScreen.inlayShift(List.of(node(18, 12, false, List.of()), node(5, 4, false, List.of()))));
        assertEquals(0, FocusScreen.inlayShift(List.of()));
    }
    @Test void onlyNamesWiderThanTheSourceBoxTakeTwoLines() {
        assertEquals(161, FocusScreen.sourceWidth("접촉 추적 격리문자 발송"));
        assertEquals(203, FocusScreen.sourceWidth("인민해방군 해군 경계태세 발령"));
        assertEquals(140, FocusScreen.sourceWidth("21세기의 새로운 10년"));
    }
    private static List<String> row(boolean first, boolean second) { return drawn(node(0, 0, first, List.of()), node(3, 0, second, List.of(), 0)); }
}
