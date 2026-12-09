package dev.hoi.client.ui.tooltip;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TooltipsTest {
    private static final int P = Tooltips.PADDING, M = Tooltips.MARGIN;
    @Test void paddingIsTheOriginalEighteenPixelBorderAtGuiScaleTwo() {
        assertEquals(18, P * 2);
        assertEquals(1, M - P);
    }
    @Test void wrapWidthKeepsThePaddedFrameInsideTheCommonCap() {
        assertEquals(282, Tooltips.width(1280));
        assertEquals(282, Tooltips.width(640));
        assertEquals(Tooltips.MAX_WIDTH, Tooltips.width(640) + 2 * P);
        assertEquals(200 - 10, Tooltips.width(200) + 2 * P);
        assertEquals(1, Tooltips.width(0));
        assertEquals(Tooltips.MAX_WIDTH, Tooltips.wideWidth(1280));
        assertEquals(320 - 10, Tooltips.wideWidth(320) + 2 * P);
        assertEquals(1, Tooltips.wideWidth(0));
    }
    @Test void textHeightEndsAtTheLastLineOfTheFont() {
        assertEquals(0, Tooltips.textHeight(0, 9));
        assertEquals(9, Tooltips.textHeight(1, 9));
        assertEquals(199, Tooltips.textHeight(20, 9));
        for (int lines = 1; lines <= 40; lines++) assertEquals(Tooltips.textHeight(lines, 9), Tooltips.vanillaHeight(lines * 10 - 2));
    }
    @Test void frameCornerKeepsItsDistanceFromTheCursor() {
        var below = Tooltips.position(1280, 720, 100, 200, 120, 59);
        assertEquals(100 + 4 + P, below.x());
        assertEquals(200 + 7 + P, below.y());
        var beside = Tooltips.sidePosition(1280, 720, 100, 200, 120, 59);
        assertEquals(100 + 8 + P, beside.x());
        assertEquals(200 - 16 + P, beside.y());
        var moved = Tooltips.position(1280, 720, 106, 206, 120, 59);
        assertEquals(6, moved.x() - below.x());
        assertEquals(6, moved.y() - below.y());
    }
    @Test void paddedFrameLeavesOneUnitAtEveryViewportEdge() {
        int[][] viewports = {{1280, 720}, {640, 360}, {960, 540}, {427, 240}};
        int[][] sizes = {{1, 9}, {120, 59}, {282, 199}};
        for (int[] viewport : viewports) for (int[] size : sizes) for (int mouseX = -40; mouseX <= viewport[0] + 40; mouseX += 37) for (int mouseY = -40; mouseY <= viewport[1] + 40; mouseY += 31) {
            for (var origin : java.util.List.of(Tooltips.position(viewport[0], viewport[1], mouseX, mouseY, size[0], size[1]), Tooltips.sidePosition(viewport[0], viewport[1], mouseX, mouseY, size[0], size[1]), Tooltips.inside(viewport[0], viewport[1], mouseX, mouseY, size[0], size[1]))) {
                String at = viewport[0] + "x" + viewport[1] + " " + size[0] + "x" + size[1] + " @" + mouseX + "," + mouseY;
                assertTrue(origin.x() - P >= 1 && origin.y() - P >= 1, at);
                assertTrue(origin.x() + size[0] + P <= viewport[0] - 1, at);
                assertTrue(origin.y() + size[1] + P <= viewport[1] - 1, at);
            }
        }
        var corner = Tooltips.position(1280, 720, 1279, 719, 120, 59);
        assertFalse(new Tooltips.ScrolledTooltip(corner.x(), corner.y(), 120, 59, 0, 0).contains(1279, 719));
        var oversized = Tooltips.position(200, 100, 50, 50, 400, 300);
        assertEquals(M, oversized.x());
        assertEquals(M, oversized.y());
    }
    @Test void scrolledTooltipHitAreaIsThePaddedFrame() {
        var tip = new Tooltips.ScrolledTooltip(50, 60, 100, 40, 0, 0);
        assertTrue(tip.contains(50 - P, 60 - P));
        assertTrue(tip.contains(149 + P, 99 + P));
        assertTrue(tip.contains(100, 80));
        assertFalse(tip.contains(50 - P - 1, 80));
        assertFalse(tip.contains(100, 60 - P - 1));
        assertFalse(tip.contains(150 + P, 80));
        assertFalse(tip.contains(100, 100 + P));
    }
}
