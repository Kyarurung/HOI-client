package dev.hoi.client.screen.decision;

import dev.hoi.protocol.decision.DecisionPanelView;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelPixelTest {
    @Test
    void firstLineKeepsTheMiddleOfItsSourceLine() {
        assertEquals(-2, DecisionPanel.first(15, 15, 2), 1e-9);
        assertEquals(-.5, DecisionPanel.first(18, 15, 2), 1e-9);
        assertEquals(5, DecisionPanel.first(25, 19, -2), 1e-9);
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
    void windowRowsKeepTheSourceLineHeightUnlessTheLettersNeedMore() {
        assertEquals(15, DecisionPanel.pitch(15, 14, 1));
        assertEquals(15, DecisionPanel.pitch(15, 14, 2));
        assertEquals(19, DecisionPanel.pitch(18, 18, 1));
        assertEquals(24, DecisionPanel.pitch(24, 18, 1));
        assertEquals(22 / 1.5, DecisionPanel.pitch(11, 14, 1.5), 1e-9);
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
        var draw = new DecisionPanel.Draw(element, new DecisionPanel.Rect(25, y, 510, height), new DecisionPanel.Rect(0, 0, 560, 675), null, "", 15, null);
        var tops = DecisionPanel.tops(draw, count, DecisionPanel.first(15, 15, 2), 2, 1, DecisionPanel.pitch(15, 14, 1));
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
}
