package dev.hoi.protocol.industry;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IndustryProductionRateTest {
    @Test void linesNameTheFirstPeriodThatProducesAWholeUnitAndCutTwoDecimals() {
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_DAILY", "20.14"), IndustryProductionRate.of(20.149, 0));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_DAILY", "1.00"), IndustryProductionRate.of(1, 0));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_WEEKLY", "4.75"), IndustryProductionRate.of(4.75 / 7, 0));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_MONTHLY", "3.04"), IndustryProductionRate.of(.1, 0));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_YEARLY", "3.65"), IndustryProductionRate.of(.01, 0));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_NONE", ""), IndustryProductionRate.of(0, .5));
    }
    @Test void slowerLinesCountTheDaysLeftForTheCurrentUnit() {
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_ETA_DAYS", "1.00"), IndustryProductionRate.of(.001, .999));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_ETA_WEEKS", "2.85"), IndustryProductionRate.of(.001, .98));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_ETA_MONTHS", "3.33"), IndustryProductionRate.of(.001, .9));
        assertEquals(new IndustryProductionRate("PRODUCTION_PRODUCING_ETA_YEARS", "2.73"), IndustryProductionRate.of(.001, 0));
        assertEquals(500, IndustryProductionRate.days(.001, .5));
        assertEquals(1, IndustryProductionRate.days(3, 0));
        assertEquals(0, IndustryProductionRate.days(3, 1));
        assertEquals(-1, IndustryProductionRate.days(0, 0));
    }
}
