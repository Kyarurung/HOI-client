package dev.hoi.protocol;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class ProtocolNumberBounds {
    private ProtocolNumberBounds() {}
    public static String fixed(double value, int decimals) {
        return String.format(Locale.ROOT, pattern(decimals, false), value);
    }
    public static String percent(double ratio, int decimals) {
        return fixed(ratio * 100, decimals) + "%";
    }
    public static String signedPercent(double ratio, int decimals) {
        return String.format(Locale.ROOT, pattern(decimals, true), ratio * 100) + "%";
    }
    public static String truncated(double value, int decimals) {
        pattern(decimals, false);
        if (!Double.isFinite(value)) return fixed(value, decimals);
        return truncated(BigDecimal.valueOf(value).setScale(5, RoundingMode.HALF_EVEN), decimals);
    }
    public static String truncatedPercent(double ratio, int decimals) {
        pattern(decimals, false);
        if (!Double.isFinite(ratio)) return percent(ratio, decimals);
        return truncated(BigDecimal.valueOf(ratio).setScale(5, RoundingMode.HALF_EVEN).movePointRight(2), decimals) + "%";
    }
    public static String abbreviated(long value, int decimals, String billions) {
        long magnitude = Math.abs(value), divisor = 1;
        int tier = 0;
        while (magnitude / divisor >= 1000 && tier < 3) { divisor *= 1000; tier++; }
        String sign = value < 0 ? "-" : "";
        if (divisor == 1) return sign + magnitude;
        String digits = String.format(Locale.ROOT, "%0" + 3 * tier + "d", magnitude % divisor)
                .substring(0, Math.min(Math.clamp(decimals, 0, 4), 3 * tier));
        return sign + magnitude / divisor + (digits.isEmpty() ? "" : "." + digits) + (tier == 1 ? "K" : tier == 2 ? "M" : billions);
    }
    private static String truncated(BigDecimal exact, int decimals) {
        var shown = exact.setScale(decimals, RoundingMode.DOWN);
        return (exact.signum() < 0 && shown.signum() == 0 ? "-" : "") + shown.toPlainString();
    }
    private static String pattern(int decimals, boolean signed) {
        if (decimals < 0 || decimals > 9) throw new IllegalArgumentException("Invalid display precision");
        return (signed ? "%+." : "%.") + decimals + "f";
    }
}
