package dev.hoi.protocol.country;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CountryHudTest {
    private static CountryHud.NationalIndicators fuel(Double change, Double days) {
        return new CountryHud.NationalIndicators(null, null, null, null, null, 500.0, null, null, null, null, null, null, null, .25, change, days);
    }
    @Test
    void fuelDurationFloorsFillingDaysAndRoundsEmptyingDaysHalfDown() {
        assertEquals(15L, fuel(100.0, 15.99).fuelDuration());
        assertEquals(0L, fuel(100.0, .99).fuelDuration());
        assertEquals(-54L, fuel(-10.0, 54.3).fuelDuration());
        assertEquals(-54L, fuel(-10.0, 54.5).fuelDuration());
        assertEquals(-55L, fuel(-10.0, 54.6).fuelDuration());
        assertEquals(0L, fuel(-10.0, .3).fuelDuration());
        assertEquals((long) Integer.MAX_VALUE, fuel(0.0, null).fuelDuration());
        assertNull(fuel(null, null).fuelDuration());
        assertNull(CountryHud.NationalIndicators.UNKNOWN.fuelDuration());
        assertEquals(1825, CountryHud.NationalIndicators.FUEL_STOCKPILE_DURATION_MAX);
    }
}
