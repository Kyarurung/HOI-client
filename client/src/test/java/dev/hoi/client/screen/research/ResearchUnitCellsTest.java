package dev.hoi.client.screen.research;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ResearchUnitCellsTest {
    @Test void cellsTakeTheHeightOfTheOriginalWindow() {
        assertEquals(96, ResearchUnitCells.upgradeHeight(1, 1, 0));
        assertEquals(92, ResearchUnitCells.upgradeHeight(0, 1, 0));
        assertEquals(116, ResearchUnitCells.upgradeHeight(0, 3, 0));
        assertEquals(126, ResearchUnitCells.upgradeHeight(8, 1, 0));
        assertEquals(158, ResearchUnitCells.upgradeHeight(1, 1, 5));
        assertEquals(228, ResearchUnitCells.upgradeHeight(1, 1, 6));
        assertEquals(331, ResearchUnitCells.unlockHeight(7, 0, 5));
        assertEquals(346, ResearchUnitCells.unlockHeight(8, 3, 0));
    }
}
