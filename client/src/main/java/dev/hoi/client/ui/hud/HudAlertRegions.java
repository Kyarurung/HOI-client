package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudPayloads;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class HudAlertRegions {
    static final int LOW_SUPPLY = 3, VERY_LOW_SUPPLY = 4;
    private static final Set<String> hidden = new HashSet<>();
    private static final Map<String, String> visited = new HashMap<>();
    private HudAlertRegions() {}
    static void clear() { hidden.clear(); visited.clear(); }
    public static int frame(int index) {
        return switch (index) {
            case 1 -> 2;
            case 2 -> 13;
            case LOW_SUPPLY -> 3;
            case VERY_LOW_SUPPLY -> 4;
            case 7 -> 5;
            case HudAlertBar.NAVAL_COMBAT -> 8;
            case 45 -> 10;
            case 46 -> 14;
            case HudAlertBar.IS_SPOTTING -> 11;
            default -> 1;
        };
    }
    private static String key(int index, String place) { return index + "|" + place; }
    private static boolean regional(int index) { return index == HudAlertBar.NAVAL_COMBAT || index == HudAlertBar.IS_SPOTTING; }
    static void prune(CountryHud.Alerts alerts) {
        var present = new HashSet<String>();
        if (alerts != null) {
            for (var region : alerts.regions()) for (var alert : region.alerts()) present.add(key(alert.index(), region.id()));
            for (var alert : alerts.active()) if (alert.index() == LOW_SUPPLY || alert.index() == VERY_LOW_SUPPLY) for (String target : alert.targets()) present.add(key(alert.index(), target));
        }
        hidden.retainAll(present);
        visited.keySet().retainAll(present);
    }
    private static CountryHud.Alerts alerts() {
        var alerts = HudMenuBar.snapshot(null).alerts();
        prune(alerts);
        return alerts;
    }
    public static List<CountryHud.Alerts.Region> rows() {
        var alerts = alerts();
        if (alerts == null) return List.of();
        var rows = new ArrayList<CountryHud.Alerts.Region>();
        var others = new ArrayList<CountryHud.Alerts.Region>();
        for (var region : alerts.regions()) {
            var shown = region.alerts().stream().filter(alert -> regional(alert.index()) || !hidden.contains(key(alert.index(), region.id())))
                    .map(alert -> regional(alert.index()) ? HudAlertBar.remaining(alert) : alert).filter(alert -> !regional(alert.index()) || !alert.targets().isEmpty()).toList();
            if (shown.isEmpty() && !region.pinned()) continue;
            (region.pinned() ? rows : others).add(new CountryHud.Alerts.Region(region.id(), region.name(), region.deep(), region.access(), region.pinned(), shown));
        }
        others.sort(Comparator.comparingInt(row -> row.alerts().stream().mapToInt(CountryHud.Alerts.Alert::index).min().orElseThrow()));
        rows.addAll(others);
        return rows;
    }
    public static List<CountryHud.Alerts.Alert> theater(String reference) {
        var alerts = alerts();
        if (alerts == null) return List.of();
        return alerts.active().stream().filter(alert -> (alert.index() == LOW_SUPPLY || alert.index() == VERY_LOW_SUPPLY) && alert.targets().contains(reference)
                && !hidden.contains(key(alert.index(), reference))).sorted(Comparator.comparingInt(CountryHud.Alerts.Alert::index).reversed()).toList();
    }
    public static String tooltip(CountryHud.Alerts.Alert alert) { return ProtocolTooltip.delayed(alert.title(), "\n", alert.text()); }
    public static String text(String key) {
        var alerts = HudMenuBar.snapshot(null).alerts();
        return alerts == null ? "" : alerts.texts().getOrDefault(key, "");
    }
    public static void click(String place, CountryHud.Alerts.Alert alert, int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (regional(alert.index())) HudAlertBar.hide(alert);
            else hidden.add(key(alert.index(), place));
            return;
        }
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return;
        if (alert.index() == LOW_SUPPLY || alert.index() == VERY_LOW_SUPPLY) HudAlertBar.onMap("supply", alert.index(), false, place);
        else if (regional(alert.index()) && !alert.targets().isEmpty()) {
            String target = HudAlertBar.next(alert.targets(), visited.getOrDefault(key(alert.index(), place), ""));
            visited.put(key(alert.index(), place), target);
            if (alert.index() == HudAlertBar.NAVAL_COMBAT) HudAlertBar.ask(alert.index(), false, target);
            else HudAlertBar.onMap("navy", alert.index(), false, target);
        }
    }
    public static void background(CountryHud.Alerts.Region row, int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) send(row, HudPayloads.Region.FOCUS);
        else if (button == InputConstants.MOUSE_BUTTON_LEFT && !MapModeHud.request(row.deep() ? "navy" : "air", "", null) && !row.deep() && "air".equals(MapModeHud.mode())) send(row, HudPayloads.Region.SELECT);
    }
    public static void send(CountryHud.Alerts.Region row, int action) {
        if (ClientPlayNetworking.canSend(HudPayloads.Region.TYPE)) ClientPlayNetworking.send(new HudPayloads.Region(dev.hoi.client.ClientCampaignHud.country(), row.id(), action));
    }
}
