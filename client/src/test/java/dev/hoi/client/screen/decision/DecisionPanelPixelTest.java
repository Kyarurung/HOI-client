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
    void guiScaleStaysTheMinimumPixelSize() {
        assertEquals(2, DecisionPanel.physical(1.2, 2, "VCR02_20"));
        assertEquals(2, DecisionPanel.physical(0.95, 2, null));
        assertEquals(3, DecisionPanel.physical(2.23, 3, "VCR02_14"));
        assertEquals(2, DecisionPanel.physical(2.0, 2, "VCR02_18"));
    }
}
