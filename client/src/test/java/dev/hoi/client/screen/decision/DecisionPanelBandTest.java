package dev.hoi.client.screen.decision;

import java.util.List;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelBandTest {
    private static final double INK = 7;
    private static double[] rows(int... runs) {
        return IntStream.range(0, runs.length / 2).boxed().flatMapToDouble(run -> DoubleStream.generate(() -> runs[run * 2]).limit(runs[run * 2 + 1])).toArray();
    }
    @Test void plainStripFollowsThePaperInsideATransparentPicture() {
        var paper = rows(-100, 12, 75, 4, 96, 1, 170, 1, 211, 29, -100, 12);
        assertArrayEquals(new double[]{9, 23.5}, DecisionPanelBand.around(paper, null, 29.5, 15, INK), 1e-9);
        assertArrayEquals(new double[0], DecisionPanelBand.around(paper, null, 29.5, 2, INK));
    }
    @Test void titleBandOfAWindowEndsAtItsOwnFrameLines() {
        var window = rows(0, 4, 117, 2, 68, 6, 2, 3, 90, 2, 67, 43, 1, 3, 99, 2, 64, 9, 0, 1, 20, 280, 63, 2, 34, 25);
        assertArrayEquals(new double[]{17, 60}, DecisionPanelBand.around(window, DecisionPanel.spans(232, window.length, 100, true), 232, 34, 14), 1e-9);
    }
    @Test void lowerBorderOfAShortBarCoversTheUpperOne() {
        var bar = rows(120, 10, 20, 66, 120, 20);
        assertArrayEquals(new double[]{10, 42}, DecisionPanelBand.around(bar, DecisionPanel.spans(62, 96, 52, true), 62, 25, 14), 1e-9);
    }
    @Test void clearPictureWithRulesOnlyCentresBetweenTwoRules() {
        var inning = rows(-100, 4, 200, 1, -100, 34, 200, 3, -100, 89, 200, 3, -100, 89, 200, 1, -100, 4);
        assertArrayEquals(new double[]{5, 39}, DecisionPanelBand.around(inning, null, 228, 20, 14), 1e-9);
        assertArrayEquals(new double[]{42, 131}, DecisionPanelBand.around(inning, null, 228, 68, 56), 1e-9);
        assertArrayEquals(new double[0], DecisionPanelBand.around(inning, null, 228, 226, 14));
        assertArrayEquals(new double[0], DecisionPanelBand.around(inning, null, 228, 68, 14));
        assertArrayEquals(new double[0], DecisionPanelBand.around(inning, null, 228, 20, 40));
    }
    @Test void shadingIsNotAnEdge() {
        assertArrayEquals(new double[]{0, 20}, DecisionPanelBand.around(IntStream.range(0, 20).mapToDouble(row -> 20 + 3 * row).toArray(), null, 20, 10, INK), 1e-9);
    }
    @Test void openAreasAndBandsLowerThanTheTextHaveNoMiddle() {
        assertNull(DecisionPanelBand.around(rows(20, 24), null, 24, 12, INK));
        assertNull(DecisionPanelBand.around(rows(90, 8, 20, 6, 90, 8), null, 22, 11, INK));
        assertNull(DecisionPanelBand.around(rows(120, 52, 20, 128, 120, 183), DecisionPanel.spans(500, 363, 52, true), 500, 330, INK));
    }
    @Test void repeatedTileKeepsTheBandInsideOneTile() {
        var tile = rows(120, 10, 20, 20, 120, 10);
        assertArrayEquals(new double[]{30, 50}, DecisionPanelBand.around(tile, List.of(new int[]{0, 40, 0, 40}, new int[]{20, 60, 0, 40}), 60, 40, INK), 1e-9);
    }
}
