package dev.hoi.client.screen.decision;

import dev.hoi.protocol.decision.DecisionPanelView;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelPixelTest {
    @Test
    void vcr20UsesTheNearestPixelAndOtherFontsRoundUp() {
        assertEquals(2, DecisionPanel.physical(2.04, 2, "VCR02_20"));
        assertEquals(3, DecisionPanel.physical(3.18, 3, "VCR02_20"));
        assertEquals(3, DecisionPanel.physical(2.6, 2, "VCR02_20"));
        assertEquals(3, DecisionPanel.physical(2.45, 2, "VCR02_24"));
        assertEquals(6, DecisionPanel.physical(5.41, 3, "VCR02_36"));
        assertEquals(12, DecisionPanel.physical(11.46, 3, "VCR01_72_WT_glow"));
    }
    @Test
    void enlargedLettersKeepTheMiddleOfTheirSourceLine() {
        assertEquals(-4, DecisionPanel.lift(11, 18, 1));
        assertEquals(-2, DecisionPanel.lift(15, 18, 1));
        assertEquals(-1, DecisionPanel.lift(17, 18, 1));
        assertEquals(-1, DecisionPanel.lift(16, 18, 1));
        assertEquals(-2, DecisionPanel.lift(24, 27, 1));
        for (double[] roomy : new double[][]{{18, 18}, {19, 18}, {20, 18}, {27, 27}}) assertEquals(0, DecisionPanel.lift(roomy[0], roomy[1], 1));
    }
    @Test
    void onlyFixedSizeBoxesCutTheLinesTheSourceTextNeeds() {
        assertEquals(54, DecisionPanel.boxHeight(false, 40, 18, 54));
        assertEquals(40, DecisionPanel.boxHeight(true, 40, 18, 54));
        assertEquals(26, DecisionPanel.boxHeight(false, 20, 26, 26));
        assertEquals(26, DecisionPanel.boxHeight(true, 20, 26, 26));
        assertEquals(155, DecisionPanel.boxHeight(false, 155, 18, 54));
    }
    @Test
    void liftedLettersStayOnWholePixelsAtOtherPanelScales() {
        for (double pixel : new double[]{.48, .75, 1, 1.5, 2}) for (double line : new double[]{11, 15, 17, 24}) {
            double lift = DecisionPanel.lift(line, 18 / pixel, pixel) * pixel;
            assertEquals(Math.rint(lift), lift, 1e-9);
            assertTrue(lift <= 0);
        }
    }
    @Test
    void windowRowsKeepTheSourceLineHeightUnlessTheLettersNeedMore() {
        assertEquals(15, DecisionPanel.pitch(15, 2, 1));
        assertEquals(15, DecisionPanel.pitch(11, 2, 1));
        assertEquals(19, DecisionPanel.pitch(19, 2, 1));
        assertEquals(24, DecisionPanel.pitch(24, 3, 1));
        assertEquals(22 / 1.5, DecisionPanel.pitch(11, 2, 1.5), 1e-9);
    }
    @Test
    void variantHeadKeepsTwoRowsAboveTheDividerAndTheCountInTheMiddleOfTheBand() {
        assertArrayEquals(new double[]{31, 46, 81}, rows(DecisionPanel.MIDDLE_LINE, 34, 45, null, 3), 1e-9);
        assertArrayEquals(new double[]{32}, rows(DecisionPanel.MIDDLE_LINE, 34, 45, null, 1), 1e-9);
        assertArrayEquals(new double[]{32, 47, 62}, rows("other", 34, 45, null, 3), 1e-9);
        assertArrayEquals(new double[]{102, 117}, rows("other", 100, 37, "center", 2), 1e-9);
    }
    private static double[] rows(String name, double y, double height, String verticalAlignment, int count) {
        var layout = new DecisionPanelView.Layout(25.0, y, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, verticalAlignment);
        var element = new DecisionPanelView.Element(name, "text", "korea/interface/test.gui", 1, layout, null, null, null, new DecisionPanelView.Text(name, true), null, true, null, List.of());
        var draw = new DecisionPanel.Draw(element, new DecisionPanel.Rect(25, y, 510, height), new DecisionPanel.Rect(0, 0, 560, 675), null, "", 14 / 9.0, 15, null);
        var tops = DecisionPanel.tops(draw, count, 2, 1, DecisionPanel.pitch(15, 2, 1));
        for (int row = 0; row < count; row++) tops[row] += y;
        return tops;
    }
    @Test
    void paragraphsWrapBeforeTheButtonBesideThem() {
        var close = new DecisionPanel.Rect(520, 12, 32, 33);
        assertEquals(480, DecisionPanel.beside("center", new DecisionPanel.Rect(25, 34, 510, 45), close));
        assertEquals(495, DecisionPanel.beside("left", new DecisionPanel.Rect(25, 34, 510, 45), close));
        assertEquals(460, DecisionPanel.beside("right", new DecisionPanel.Rect(25, 34, 510, 45), new DecisionPanel.Rect(43, 12, 32, 33)));
        assertEquals(100, DecisionPanel.beside("center", new DecisionPanel.Rect(0, 0, 100, 10), new DecisionPanel.Rect(45, 0, 10, 10)));
    }
    @Test
    void guiScaleStaysTheMinimumPixelSize() {
        assertEquals(2, DecisionPanel.physical(1.2, 2, "VCR02_20"));
        assertEquals(2, DecisionPanel.physical(0.95, 2, null));
        assertEquals(3, DecisionPanel.physical(2.23, 3, "VCR02_14"));
        assertEquals(2, DecisionPanel.physical(2.0, 2, "VCR02_18"));
    }
}
