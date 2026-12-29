package dev.hoi.client.ui;

import dev.hoi.protocol.dialog.DialogView.TraitNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UiTraitLinesTest {
    private static final int BLUE = 0xFFABBFED, YELLOW = 0xFFFFFF00, GREEN = 0xFF78EDA6;
    private static TraitNode node(int row, int column, boolean owned, int needed, String... parents) {
        return new TraitNode(row, column, false, List.of(parents), List.of(), owned, true, false, "", needed);
    }
    private static List<String> drawn(UiTraitLines lines, Map<String, TraitNode> nodes) {
        return lines.pieces(nodes, "").stream().map(piece -> piece.picture() + " " + piece.x() + "," + piece.y() + " " + piece.width() + "x" + piece.height()).toList();
    }
    private static List<Integer> colors(Map<String, TraitNode> nodes, String hovered) {
        return UiTraitLines.MANUFACTURER.pieces(nodes, hovered).stream().map(UiTraitLines.Piece::color).toList();
    }
    @Test void commanderLinesFollowTheParentRowBeforeTurning() {
        assertEquals(List.of("horizontal 84,15 101x8", "horizontal 193,15 101x8", "mid/frame_3 185,15 8x8",
                "horizontal 292,15 101x8", "horizontal 401,15 101x8", "vertical 393,23 8x24", "mid/frame_11 393,15 8x8",
                "horizontal 401,70 101x8", "vertical 393,46 8x24", "mid/frame_6 393,70 8x8"),
                drawn(UiTraitLines.COMMANDER, Map.of("organizer", node(0, 0, false, 0), "wizard", node(0, 2, false, 0, "organizer"), "planner", node(1, 2, false, 0, "organizer"))));
    }
    @Test void oneOfSeveralParentsIsDottedUntilASolidLineSharesTheCell() {
        assertEquals(List.of("dotted 84,15 101x8", "dotted 193,15 101x8", "dotted 185,23 8x24", "mid/frame_0 185,15 8x8",
                "horizontal 84,70 101x8", "horizontal 193,70 101x8", "dotted 185,46 8x24", "mid/frame_7 185,70 8x8"),
                drawn(UiTraitLines.COMMANDER, Map.of("armor", node(0, 0, false, 0), "cavalry", node(1, 0, false, 0), "combined", node(0, 1, false, 0, "armor", "cavalry"), "leader", node(1, 1, false, 0, "cavalry"))));
        assertEquals(List.of("horizontal", "horizontal", "vertical", "mid/frame_11", "horizontal", "vertical", "mid/frame_5"),
                UiTraitLines.COMMANDER.pieces(Map.of("a", node(0, 0, false, 0), "b", node(1, 0, false, 0), "both", node(0, 1, false, 2, "a", "b")), "").stream().map(UiTraitLines.Piece::picture).toList());
    }
    @Test void manufacturerLinesEnterTheChildFromAbove() {
        assertEquals(List.of("horizontal 50,102 41x8", "vertical 42,49 8x53", "vertical 42,110 8x53", "mid/frame_14 42,102 8x8",
                "horizontal 89,102 41x8", "vertical 130,110 8x53", "mid/frame_9 130,102 8x8", "vertical 42,161 8x53", "vertical 42,222 8x53", "mid/frame_12 42,214 8x8"),
                drawn(UiTraitLines.MANUFACTURER, Map.of("top", node(0, 0, false, 0), "below", node(2, 0, false, 1, "top"), "side", node(1, 1, false, 1, "top"))));
    }
    @Test void ownedPairsAreGreenAndTheHoveredTraitIsYellow() {
        var nodes = Map.of("top", node(0, 0, true, 0), "left", node(1, 0, true, 1, "top"), "right", node(1, 1, false, 1, "top"));
        assertEquals(List.of(BLUE, GREEN, GREEN, GREEN, BLUE, BLUE, BLUE), colors(nodes, ""));
        assertEquals(List.of(YELLOW, GREEN, GREEN, GREEN, YELLOW, YELLOW, YELLOW), colors(nodes, "right"));
        assertEquals(colors(nodes, ""), colors(nodes, "left"));
        assertEquals(colors(nodes, ""), colors(nodes, "top"));
    }
    @Test void unknownAndBackwardParentsDrawNothing() {
        assertEquals(List.of(), UiTraitLines.COMMANDER.pieces(Map.of("a", node(0, 1, false, 0), "b", node(1, 0, false, 0, "a", "missing")), ""));
        assertEquals(List.of(), UiTraitLines.MANUFACTURER.pieces(Map.of("a", node(1, 0, false, 0), "b", node(1, 1, false, 0, "a")), ""));
    }
}
