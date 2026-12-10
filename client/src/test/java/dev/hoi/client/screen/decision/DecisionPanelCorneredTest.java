package dev.hoi.client.screen.decision;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelCorneredTest {
    private static void spans(List<int[]> actual, int[]... expected) {
        assertEquals(expected.length, actual.size());
        for (int index = 0; index < expected.length; index++) assertArrayEquals(expected[index], actual.get(index), "span " + index);
    }
    @Test void shortBarKeepsBothSourceBordersAtTheirOwnSizeAndTheLowerBorderCoversTheOverlap() {
        spans(DecisionPanel.spans(62, 96, 52, true), new int[]{0, 52, 0, 52}, new int[]{10, 62, 44, 96});
    }
    @Test void tilingCenterRepeatsTheSourceCenterAtItsOwnSize() {
        spans(DecisionPanel.spans(500, 363, 52, true), new int[]{0, 52, 0, 52}, new int[]{52, 311, 52, 311}, new int[]{311, 448, 52, 189}, new int[]{448, 500, 311, 363});
        spans(DecisionPanel.spans(500, 363, 52, false), new int[]{0, 52, 0, 52}, new int[]{52, 448, 52, 311}, new int[]{448, 500, 311, 363});
    }
    @Test void areaSmallerThanOneBorderShowsTheCroppedSourceEdges() {
        spans(DecisionPanel.spans(40, 96, 52, true), new int[]{0, 40, 0, 40}, new int[]{0, 40, 56, 96});
    }
}
