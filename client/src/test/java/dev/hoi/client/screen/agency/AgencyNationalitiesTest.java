package dev.hoi.client.screen.agency;

import dev.hoi.protocol.agency.AgencyView;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AgencyNationalitiesTest {
    private static final int CELL_LEFT = 434, CELL_RIGHT = 504;
    private static List<AgencyView.Nationality> many(int count) {
        return IntStream.range(0, count).mapToObj(index -> new AgencyView.Nationality("C" + index, "국적 " + index)).toList();
    }
    @Test void flagsStayInTheMiddleOfTheCellAndOverlapFromTwoOn() {
        assertEquals(457, AgencyNationalities.left(0, 1));
        for (int count = 1; count <= AgencyView.Nationality.MAX; count++) {
            int left = AgencyNationalities.left(0, count), right = AgencyNationalities.right(count - 1, count);
            assertEquals(AgencyNationalities.CENTER, (left + right) / 2.0, .5, count + " flags");
            assertTrue(left >= CELL_LEFT + 4 && right <= CELL_RIGHT - 4, count + " flags reach " + left + " to " + right);
            for (int i = 1; i < count; i++) {
                int step = AgencyNationalities.left(i, count) - AgencyNationalities.left(i - 1, count);
                assertTrue(step > 0 && step < AgencyNationalities.WIDTH, count + " flags, step " + step);
            }
        }
    }
    @Test void everyVisibleFlagPartShowsItsOwnTooltip() {
        for (int count : new int[]{1, 2, 3, 6}) {
            var flags = many(count);
            for (int pixel = CELL_LEFT; pixel < CELL_RIGHT; pixel++) {
                int at = pixel, last = IntStream.range(0, count).filter(i -> at >= AgencyNationalities.left(i, count) && at < AgencyNationalities.left(i, count) + AgencyNationalities.WIDTH).max().orElse(-1);
                assertEquals(last < 0 ? "" : "국적 " + last, AgencyNationalities.tooltip(flags, pixel / 2.0, 13), count + " flags at " + pixel);
            }
            assertEquals("", AgencyNationalities.tooltip(flags, 234, 9));
            assertEquals("국적 " + (count - 1) / 2, AgencyNationalities.tooltip(flags, (AgencyNationalities.left((count - 1) / 2, count) + 1) / 2.0, 9.5));
            assertEquals("", AgencyNationalities.tooltip(flags, 234, 18));
        }
        assertEquals("", AgencyNationalities.tooltip(List.of(), 234, 13));
    }
    @Test void badgeKeepsTheFirstFlagAndStacksTheOthersToItsLeft() {
        assertEquals(201, AgencyNationalities.badgeLeft(-1, 0, 201, 13));
        for (int count = 1; count <= AgencyView.Nationality.MAX; count++) {
            assertEquals(201, AgencyNationalities.badgeLeft(0, count, 201, 13));
            for (int i = 1; i < count; i++) {
                int step = AgencyNationalities.badgeLeft(i - 1, count, 201, 13) - AgencyNationalities.badgeLeft(i, count, 201, 13);
                assertTrue(step > 0 && step < 13, count + " flags, step " + step);
            }
            assertTrue(AgencyNationalities.badgeLeft(count - 1, count, 201, 13) >= 178);
        }
    }
}
