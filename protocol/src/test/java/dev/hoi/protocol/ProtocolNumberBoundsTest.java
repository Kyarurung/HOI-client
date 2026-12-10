package dev.hoi.protocol;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import static org.junit.jupiter.api.Assertions.*;

class ProtocolNumberBoundsTest {
    @Test
    @ResourceLock("java.util.Locale.default")
    void displayUsesStableDecimalPointsAcrossLocales() {
        Locale original = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.GERMANY);
            assertEquals("1234.50", ProtocolNumberBounds.fixed(1234.5, 2));
            assertEquals("12.5%", ProtocolNumberBounds.percent(0.125, 1));
            assertEquals("+12.50%", ProtocolNumberBounds.signedPercent(0.125, 2));
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, original);
        }
    }
    @Test
    void preservesRoundingSignsAndLargeValuesWithoutClamping() {
        assertEquals("0", ProtocolNumberBounds.fixed(0, 0));
        assertEquals("-0.00", ProtocolNumberBounds.fixed(-0.0, 2));
        assertEquals("1.13", ProtocolNumberBounds.fixed(1.125, 2));
        assertEquals("-1.13", ProtocolNumberBounds.fixed(-1.125, 2));
        assertEquals("1000000000000.00", ProtocolNumberBounds.fixed(1e12, 2));
        assertEquals("125.0%", ProtocolNumberBounds.percent(1.25, 1));
        assertEquals("-12.50%", ProtocolNumberBounds.signedPercent(-0.125, 2));
        assertEquals("+0.00%", ProtocolNumberBounds.signedPercent(0, 2));
        assertEquals("-0.00%", ProtocolNumberBounds.signedPercent(-0.0, 2));
        assertEquals("NaN", ProtocolNumberBounds.fixed(Double.NaN, 1));
        assertEquals("Infinity", ProtocolNumberBounds.fixed(Double.POSITIVE_INFINITY, 1));
    }
    @Test
    void rejectsUnboundedPrecision() {
        assertThrows(IllegalArgumentException.class, () -> ProtocolNumberBounds.fixed(1, -1));
        assertThrows(IllegalArgumentException.class, () -> ProtocolNumberBounds.fixed(1, 10));
        assertThrows(IllegalArgumentException.class, () -> ProtocolNumberBounds.percent(1, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> ProtocolNumberBounds.truncated(1, 10));
        assertThrows(IllegalArgumentException.class, () -> ProtocolNumberBounds.truncatedPercent(1, -1));
    }
    @Test
    void engineDecimalPathCutsFiveDecimalValuesAndKeepsTheLeadingMinus() {
        assertEquals("-8", ProtocolNumberBounds.truncated(-8.7, 0));
        assertEquals("487", ProtocolNumberBounds.truncated(487.99, 0));
        assertEquals("-0", ProtocolNumberBounds.truncated(-0.5, 0));
        assertEquals("0", ProtocolNumberBounds.truncated(-0.0, 0));
        assertEquals("30", ProtocolNumberBounds.truncated(29.999999999999996, 0));
        assertEquals("0.01", ProtocolNumberBounds.truncated(0.015, 2));
        assertEquals("27.796", ProtocolNumberBounds.truncated(27796.6 / 1000, 3));
        assertEquals("10.000", ProtocolNumberBounds.truncated(10, 3));
        assertEquals("5.0", ProtocolNumberBounds.truncated(1825 / 365.0, 1));
        assertEquals("66%", ProtocolNumberBounds.truncatedPercent(.6699, 0));
        assertEquals("29%", ProtocolNumberBounds.truncatedPercent(.29, 0));
        assertEquals("-5.0%", ProtocolNumberBounds.truncatedPercent(-.0499999999, 1));
        assertEquals("-0%", ProtocolNumberBounds.truncatedPercent(-.001, 0));
        assertEquals("NaN", ProtocolNumberBounds.truncated(Double.NaN, 1));
    }
    @Test
    void engineIntegerAbbreviationCutsTheRemainderDigits() {
        assertEquals("778.91K", ProtocolNumberBounds.abbreviated(778_913, 2, "B"));
        assertEquals("2.86M", ProtocolNumberBounds.abbreviated(2_860_512, 2, "B"));
        assertEquals("528.27K", ProtocolNumberBounds.abbreviated(528_279, 2, "B"));
        assertEquals("1.00K", ProtocolNumberBounds.abbreviated(1000, 2, "B"));
        assertEquals("999", ProtocolNumberBounds.abbreviated(999, 2, "B"));
        assertEquals("-1.23K", ProtocolNumberBounds.abbreviated(-1239, 2, "B"));
        assertEquals("868", ProtocolNumberBounds.abbreviated(868, 0, "B"));
        assertEquals("10K", ProtocolNumberBounds.abbreviated(10_999, 0, "B"));
        assertEquals("1.0005M", ProtocolNumberBounds.abbreviated(1_000_500, 4, "B"));
        assertEquals("1.234K", ProtocolNumberBounds.abbreviated(1234, 9, "B"));
        assertEquals("2.14B", ProtocolNumberBounds.abbreviated(2_147_483_647, 2, "B"));
        assertEquals("2.14G", ProtocolNumberBounds.abbreviated(2_147_483_647, 2, "G"));
    }
}
