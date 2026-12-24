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
    @Test
    void alertRegionsAreValidatedAndShareTheAlertBudget() {
        var alert = new CountryHud.Alerts.Alert(7, "제목", "글", 2);
        var region = new CountryHud.Alerts.Region("region/75", "남중국해", true, 0, false, java.util.List.of(alert));
        assertEquals(java.util.List.of(region), new CountryHud.Alerts(null, null, 0, java.util.List.of(region)).regions());
        assertEquals(java.util.List.of(), new CountryHud.Alerts(null, null, 0).regions());
        assertThrows(IllegalArgumentException.class, () -> new CountryHud.Alerts(null, null, 0, java.util.List.of(region, region)));
        assertThrows(IllegalArgumentException.class, () -> new CountryHud.Alerts.Region("region/75", "남중국해", true, 3, false, null));
        assertThrows(IllegalArgumentException.class, () -> new CountryHud.Alerts.Region("region/75", "남중국해", true, -1, false, java.util.List.of(alert, alert)));
        var large = new CountryHud.Alerts.Alert(7, "가".repeat(4000), "", 2);
        var regions = new java.util.ArrayList<CountryHud.Alerts.Region>();
        for (int n = 0; n < 6; n++) regions.add(new CountryHud.Alerts.Region("region/" + n, "", false, -1, false, java.util.List.of(large)));
        assertEquals(6, new CountryHud.Alerts(null, null, 0, regions).regions().size());
        regions.add(new CountryHud.Alerts.Region("region/6", "", false, -1, false, java.util.List.of(large)));
        assertThrows(IllegalArgumentException.class, () -> new CountryHud.Alerts(null, null, 0, regions));
    }
}
