package dev.hoi.client.screen.agency;

import dev.hoi.client.ui.country.CountryFlagStack;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.protocol.agency.AgencyView;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class AgencyNationalities {
    static final int TOP = 19, WIDTH = 22, HEIGHT = 17, ROOM = 61;
    static final double CENTER = 468.5;
    private AgencyNationalities() {}
    static int strip(int count, int flag, int room) {
        return Math.min(room, flag + Math.max(0, count - 1) * flag * 2 / 3);
    }
    static int left(int index, int count) {
        int strip = strip(count, WIDTH, ROOM);
        return CountryFlagStack.left(index, count, (int)Math.floor(CENTER - strip / 2.0), strip, WIDTH);
    }
    static int right(int index, int count) {
        return index + 1 < count ? left(index + 1, count) : left(index, count) + WIDTH;
    }
    static void draw(GuiGraphicsExtractor g, List<AgencyView.Nationality> nationalities, int x, int y) {
        for (int i = 0; i < nationalities.size(); i++)
            CountryFlags.draw(g, path(nationalities.get(i)), "small", x + (left(i, nationalities.size()) + 1) / 2f, y + TOP / 2f, 10, 8.5f);
    }
    static String tooltip(List<AgencyView.Nationality> nationalities, double x, double y) {
        if (y * 2 < TOP || y * 2 >= TOP + HEIGHT) return "";
        for (int i = 0; i < nationalities.size(); i++)
            if (x * 2 >= left(i, nationalities.size()) && x * 2 < right(i, nationalities.size())) return nationalities.get(i).tooltip();
        return "";
    }
    public static String path(AgencyView.Nationality nationality) {
        return "country/" + nationality.country().toLowerCase(Locale.ROOT) + "/flag";
    }
    public static int badgeLeft(int index, int count, int first, int flag) {
        return first - CountryFlagStack.left(index, count, 0, strip(count, flag, flag * ROOM / WIDTH), flag);
    }
}
