package dev.hoi.client.screen.decision;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelEffectTest {
    private static int[] counts(float state) {
        int[] runs = DecisionPanel.gapRuns(132, 131, state), counts = new int[3];
        for (int index = 0; index < runs.length; index += 4) counts[runs[index + 3]] += runs[index + 2] - runs[index + 1];
        return counts;
    }
    @Test
    void radialGapFillsClockwiseFromTwelveAndOutlinesTheEdge() {
        assertEquals(0, DecisionPanel.gap(.6f, .9f, .25f));
        assertEquals(1, DecisionPanel.gap(.9f, .4f, .25f));
        assertEquals(1, DecisionPanel.gap(.4f, .9f, .25f));
        assertEquals(2, DecisionPanel.gap(.4985f, .9f, .25f));
        assertEquals(0, DecisionPanel.gap(.5015f, .9f, .25f));
        assertArrayEquals(new int[]{0, 17292, 0}, counts(.1f));
        assertArrayEquals(new int[]{4290, 12936, 66}, counts(.35f));
        assertArrayEquals(new int[]{8646, 8646, 0}, counts(.6f));
    }
    @Test
    void animatedSpritesStepAtTheirSourceRate() {
        assertEquals(0, DecisionPanel.frame(10, 10, true, 0));
        assertEquals(0, DecisionPanel.frame(10, 10, true, 99));
        assertEquals(1, DecisionPanel.frame(10, 10, true, 100));
        assertEquals(0, DecisionPanel.frame(10, 10, true, 1000));
        assertEquals(1, DecisionPanel.frame(10, 10, true, 1150));
        assertEquals(9, DecisionPanel.frame(10, 10, false, 5000));
    }
    @Test
    void sliderThumbsStartAtThePreviousIndexAndSettleOnTheNext() {
        assertEquals(-20, DecisionPanel.slide(3006, 10, .5, 0), 1e-9);
        assertEquals(-10, DecisionPanel.slide(3006, 10, .5, .25), 1e-9);
        assertEquals(0, DecisionPanel.slide(3006, 10, .5, .5), 1e-9);
        assertEquals(30, DecisionPanel.slide(5003, 10, .5, 0), 1e-9);
        assertEquals(0, DecisionPanel.slide(1, 10, .5, 0), 1e-9);
        assertEquals(0, DecisionPanel.slide(3006, 10, .5, Double.POSITIVE_INFINITY), 1e-9);
    }
}
