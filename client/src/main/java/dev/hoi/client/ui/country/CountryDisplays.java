package dev.hoi.client.ui.country;

import dev.hoi.protocol.country.CountryDisplay;
import dev.hoi.client.ui.UiStoryAssets;
import java.util.List;

public final class CountryDisplays {
    private static CountryDisplay.Table table = new CountryDisplay.Table(List.of());
    private CountryDisplays() {}
    public static void accept(CountryDisplay.Table next) { table = next; }
    public static void clear() { table = new CountryDisplay.Table(List.of()); }
    public static String name(String country, String fallback) {
        return table.country(country).map(CountryDisplay.Entry::name).orElse(fallback);
    }
    public static int color(String country) {
        return table.country(country).map(CountryDisplay.Entry::color).orElse(0xaaaaaa);
    }
    public static String flag(String country) {
        if (country == null || country.isBlank()) return "";
        var display = table.country(country);
        return display.isPresent() ? UiStoryAssets.flag(country, display.get().flag())
                : "country/" + country.toLowerCase(java.util.Locale.ROOT) + "/flag";
    }
    public static String texture(String path) {
        if (path.matches("country/[a-z0-9]{3}/flag")) return flag(path.substring(8, 11).toUpperCase(java.util.Locale.ROOT));
        return UiStoryAssets.asset(path);
    }
}
