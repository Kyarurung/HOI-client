package dev.hoi.client.screen.decision;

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
    void guiScaleStaysTheMinimumPixelSize() {
        assertEquals(2, DecisionPanel.physical(1.2, 2, "VCR02_20"));
        assertEquals(2, DecisionPanel.physical(0.95, 2, null));
        assertEquals(3, DecisionPanel.physical(2.23, 3, "VCR02_14"));
        assertEquals(2, DecisionPanel.physical(2.0, 2, "VCR02_18"));
    }
}
