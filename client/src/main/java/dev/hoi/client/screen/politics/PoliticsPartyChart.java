package dev.hoi.client.screen.politics;

import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.util.ArrayList;
import java.util.List;

public final class PoliticsPartyChart {
    public record Span(int left, int row, int right, int color) {}
    private PoliticsPartyChart() {}
    public static double centerX(int size) { return size * 45 / 90.0; }
    public static double centerY(int size) { return (size - size * 87 / 90.0) / 2 + size * 44 / 90.0; }
    public static double radius(int size) { return size * 39 / 90.0; }
    public static double angle(double dx, double dy) { return (Math.atan2(-dy, dx) + Math.PI * 2) % (Math.PI * 2) / (Math.PI * 2); }
    public static MenuView.Entry at(List<MenuView.Entry> parties,double dx,double dy,double radius) {
        if(radius<=0||dx*dx+dy*dy>=radius*radius)return null;
        double angle=angle(dx,dy),sum=0;
        for(var party:parties)if(party.progress()>0) {
            sum+=party.progress();
            if(angle<sum)return party;
        }
        return null;
    }
    public static List<MenuView.Entry> parties(MenuView view) {
        return view.page(MenuTab.POLITICS).sections().stream().flatMap(s -> s.entries().stream())
                .filter(e -> (e.icon().startsWith("politics/ideology/") || e.icon().startsWith("politics/party/")) && e.progress() >= 0).toList();
    }
    public static int color(String icon) {
        if (icon.matches("politics/party/[0-9a-fA-F]{6}")) return 0xFF000000 | Integer.parseInt(icon.substring(icon.lastIndexOf('/') + 1), 16);
        return switch (icon) {
            case "politics/ideology/democratic" -> 0xFF4267CE;
            case "politics/ideology/communist" -> 0xFFB52C39;
            case "politics/ideology/fascist" -> 0xFF97652F;
            default -> 0xFF939393;
        };
    }
    public static List<Span> spans(List<MenuView.Entry> parties, int size, double centerX, double centerY, double radius) {
        var spans = new ArrayList<Span>();
        for (int y = 0; y < size; y++) {
            int start = 0, previous = 0;
            for (int x = 0; x <= size; x++) {
                int color = x == size ? 0 : pixel(parties, x - centerX, y - centerY, radius);
                if (color != previous) {
                    if (previous != 0) spans.add(new Span(start, y, x, previous));
                    start = x; previous = color;
                }
            }
        }
        return spans;
    }
    private static int pixel(List<MenuView.Entry> parties, double left, double top, double radius) {
        int samples = 0, red = 0, green = 0, blue = 0;
        for (int sy = 0; sy < 4; sy++) for (int sx = 0; sx < 4; sx++) {
            double dx = left + (sx + .5) / 4, dy = top + (sy + .5) / 4;
            if (Math.hypot(dx, dy) > radius) continue;
            int color = 0xFF34363A;
            double angle = angle(dx, dy), sum = 0;
            for (var party : parties) {
                sum += party.progress();
                if (angle < sum) { color = color(party.icon()); break; }
            }
            samples++; red += (color >> 16) & 255; green += (color >> 8) & 255; blue += color & 255;
        }
        return samples == 0 ? 0 : (samples * 255 / 16 << 24) | (red / samples << 16) | (green / samples << 8) | blue / samples;
    }
}
