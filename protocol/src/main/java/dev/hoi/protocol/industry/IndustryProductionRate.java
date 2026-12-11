package dev.hoi.protocol.industry;

import dev.hoi.protocol.ProtocolNumberBounds;

public record IndustryProductionRate(String key, String amount) {
    public static IndustryProductionRate of(double daily, double progress) {
        if (!(daily > 0)) return new IndustryProductionRate("PRODUCTION_PRODUCING_NONE", "");
        if (daily >= 1) return amount("DAILY", daily);
        if (daily * 7 >= 1) return amount("WEEKLY", daily * 7);
        if (daily * 365 / 12 >= 1) return amount("MONTHLY", daily * 365 / 12);
        if (daily * 365 >= 1) return amount("YEARLY", daily * 365);
        long days = days(daily, progress);
        return days < 7 ? amount("ETA_DAYS", days) : days < 30 ? amount("ETA_WEEKS", days / 7.0)
                : days < 365 ? amount("ETA_MONTHS", days / 30.0) : amount("ETA_YEARS", days / 365.0);
    }
    public static long days(double daily, double progress) {
        if (!(daily > 0)) return -1;
        long remaining = (long) Math.rint(Math.max(0, 1 - progress) / daily * 100_000);
        return remaining / 100_000 + (remaining % 100_000 > 0 ? 1 : 0);
    }
    private static IndustryProductionRate amount(String period, double value) {
        return new IndustryProductionRate("PRODUCTION_PRODUCING_" + period, ProtocolNumberBounds.truncated(value, 2));
    }
}
