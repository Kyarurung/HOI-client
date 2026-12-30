package dev.hoi.client.screen.research;

import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResearchDetailCellsTest {
    @Test void cellsTakeTheHeightOfTheOriginalWindow() {
        assertEquals(96, ResearchDetailCells.upgradeHeight(1, 1, 0));
        assertEquals(92, ResearchDetailCells.upgradeHeight(0, 1, 0));
        assertEquals(116, ResearchDetailCells.upgradeHeight(0, 3, 0));
        assertEquals(126, ResearchDetailCells.upgradeHeight(8, 1, 0));
        assertEquals(158, ResearchDetailCells.upgradeHeight(1, 1, 5));
        assertEquals(228, ResearchDetailCells.upgradeHeight(1, 1, 6));
        assertEquals(331, ResearchDetailCells.unlockHeight(7, 0, 5));
        assertEquals(346, ResearchDetailCells.unlockHeight(8, 3, 0));
    }
    @Test void cardsFollowEachOtherLikeInTheOriginalWindow() {
        assertEquals(0, ResearchDetailCells.cardsHeight(List.of()));
        assertEquals(330 + 330 + 50, ResearchDetailCells.cardsHeight(List.of(card("장비", 13, "iron"), card("장비", 13, "iron"))));
        assertEquals(300 + 50 + 225 + 50, ResearchDetailCells.cardsHeight(List.of(card("장비", 11, "iron"), card("부품", 6, "iron"))));
    }
    @Test void cardsRejectPicturesOutsideThePack() {
        assertThrows(IllegalArgumentException.class, () -> card("장비", 1, "../iron"));
        assertThrows(IllegalArgumentException.class, () -> new ResearchDetails.ResearchCard("a", "a", "a", "장비", "../a", false, false, null, null, List.of(), List.of(), List.of()));
    }
    private static ResearchDetails.ResearchCard card(String kind, int rows, String resource) {
        return new ResearchDetails.ResearchCard("a", "a", "a", kind, "research_detail/a", false, false, null, null, List.of(List.of(resource, "1")), List.of(), Collections.nCopies(rows, List.of("a", "1")));
    }
}
