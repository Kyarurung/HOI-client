package dev.hoi.client.ui.hud;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapOccupationHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.network.NetworkScreens;
import dev.hoi.client.screen.decision.DecisionPreferences;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.diplomacy.DiplomacyCountryScreen;
import dev.hoi.client.screen.doctrine.DoctrineScreen;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.diplomacy.DiplomacyWorldTensionView;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuTab;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class HudAlertBar {
    static final int NO_RESEARCH = 8, DEPLOYMENT_READY = 9, PRODUCTION_WITHOUT_TEMPLATE = 10, FREE_CIVILIAN_FACTORIES = 11, FREE_MILITARY_FACTORIES = 12, FREE_NAVAL_DOCKYARDS = 13,
            NO_EQUIPMENT_PRODUCTION = 14, PICK_NEW_IDEA = 15, SELECT_FOCUS = 16, VOLUNTEER_TRANSFER = 17, UNFULFILLED_IMPORTS = 18, AVAILABLE_WARGOAL = 20, ENEMY_GENERATE_WARGOAL = 21, NAVAL_COMBAT = 22,
            EXPENSIVE_SHIPS_LOW_STR = 28, AIR_RESERVES_UNUSED = 30, AIR_WINGS_UNASSIGNED = 31, BLOCKED_FOCUS = 32, NAVAL_BATTLE_RESULTS = 33, NOT_TRAINING = 36, LACK_OF_RESOURCES = 39, RESISTANCE = 40,
            NAVAL_CONVOY_RAIDING_RESULTS = 41, PAUSED_ACTIONS = 42, PORT_STRIKE_RESULTS = 44, OUTDATED_EQUIPMENT = 47, UNASSIGNED_DIVISIONS = 52,
            DECISION_NEW = 55, DECISION_TIMEOUT = 56, IS_AT_WAR = 58, IS_SPOTTING = 60, ENEMY_CRYPTO_IS_BROKEN = 61, NO_CRYPTO_IS_BEING_DECRYPTED = 62, NOT_ENOUGH_GARRISON = 63,
            OPERATIVE_READY_TO_RECRUIT = 64, DOCTRINE_UNLOCK = 65, OFFICER_CORPS = 66, LOSING_TRAINS = 67, ORGANIZATION_TRAITS = 69,
            RAID_AVAILABLE = 73, RAID_LAUNCHABLE = 74, RAID_COMPLETED = 76, GOT_RAIDED = 77, OUT_OF_FUEL = 78;
    static final int TOPBAR_LEFT = -4, TOPBAR_TOP = -1, START_X = 718, START_Y = 38, STEP_X = 48, STEP_Y = 44, END_X = 315, ICON_WIDTH = 47, ICON_HEIGHT = 43, SHEET_WIDTH = 3290;
    static final int[] FRAMES = {1, 1, 1, 1, 1, 1, 1, 1, 1, 4, 5, 6, 7, 8, 9, 10, 2, 14, 11, 1, 12, 13, 15, 16, 17, 18, 46, 47, 19, 20,
            21, 22, 23, 26, 24, 25, 27, 28, 29, 30, 31, 32, 33, 1, 34, 1, 1, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 3, 48,
            49, 51, 50, 52, 53, 54, 55, 56, 57, 58, 59, 60, 64, 61, 62, 63, 65, 66, 67, 68, 69, 70};
    static final Set<Integer> LOCATED = Set.of(0, 1, 2, 3, 4, 5, 6, 7, 19, 43, 45, 46);
    private static final Set<Integer> RESULTS = Set.of(NAVAL_BATTLE_RESULTS, NAVAL_CONVOY_RAIDING_RESULTS, PORT_STRIKE_RESULTS);
    private static final Set<Integer> RENEWED = Set.of(AIR_RESERVES_UNUSED, ENEMY_CRYPTO_IS_BROKEN, NAVAL_BATTLE_RESULTS, NAVAL_CONVOY_RAIDING_RESULTS, PORT_STRIKE_RESULTS);
    private static final int LISTED_RESULTS = 10;
    private static final Map<String, Identifier> SHEETS = Map.of("", sheet(""), "_over", sheet("_over"), "_down", sheet("_down"));
    private static final List<Integer> shown = new ArrayList<>();
    private static final Map<Integer, List<String>> hidden = new HashMap<>();
    private static final Map<Integer, String> visited = new HashMap<>();
    private static final Map<Integer, Integer> results = new HashMap<>();
    private static final Set<String> dismissedCombats = new HashSet<>(), dismissedSpotters = new HashSet<>();
    private static String owner = "";
    private static int doctrine;
    private HudAlertBar() {}
    private static Identifier sheet(String suffix) { return Identifier.fromNamespaceAndPath("hoi", "textures/gui/alerts/global_alert_icons" + suffix + ".png"); }
    public static void clear() {
        shown.forEach(index -> HudMenuBar.showGlow(control(index), false));
        shown.clear(); hidden.clear(); visited.clear(); results.clear(); dismissedCombats.clear(); dismissedSpotters.clear(); owner = ""; doctrine = 0;
        HudAlertRegions.clear();
    }
    static String control(int index) { return "alert/" + index; }
    static List<CountryHud.Alerts.Alert> update(CountryHud hud, String country) {
        if (!owner.equals(dev.hoi.client.ClientCampaignHud.country())) { clear(); owner = dev.hoi.client.ClientCampaignHud.country(); }
        var active = new TreeMap<Integer, CountryHud.Alerts.Alert>();
        if (hud.alerts() != null) dismissedSpotters.retainAll(java.util.stream.Stream.concat(hud.alerts().active().stream(), hud.alerts().regions().stream().flatMap(region -> region.alerts().stream()))
                .filter(alert -> alert.index() == IS_SPOTTING).flatMap(alert -> alert.targets().stream()).collect(java.util.stream.Collectors.toSet()));
        HudAlertRegions.prune(hud.alerts());
        if (hud.alerts() != null)
            for (var received : hud.alerts().active()) {
                var alert = remaining(received);
                if (listed(alert, hud, country)) active.put(alert.index(), alert);
            }
        for (int index : RESULTS) {
            int count = active.containsKey(index) ? active.get(index).targets().size() : 0;
            if (results.getOrDefault(index, 0) != count) { results.put(index, count); visited.remove(index); }
        }
        for (var iterator = shown.iterator(); iterator.hasNext();) {
            int index = iterator.next();
            if (active.containsKey(index)) continue;
            iterator.remove();
            HudMenuBar.showGlow(control(index), false);
        }
        hidden.entrySet().removeIf(entry -> !active.containsKey(entry.getKey()) || renewed(active.get(entry.getKey()), entry.getValue()));
        for (var alert : active.values()) {
            if (shown.contains(alert.index()) || hidden.containsKey(alert.index())) continue;
            int slot = 0;
            for (int i = 0; i < shown.size(); i++) if (active.get(shown.get(i)).category() <= alert.category()) slot = i + 1;
            shown.add(slot, alert.index());
            HudMenuBar.showGlow(control(alert.index()), true);
        }
        return shown.stream().map(active::get).toList();
    }
    static CountryHud.Alerts.Alert remaining(CountryHud.Alerts.Alert alert) {
        if (alert.index() != NAVAL_COMBAT && alert.index() != IS_SPOTTING) return alert;
        var targets = alert.targets().stream().filter(target -> alert.index() == NAVAL_COMBAT ? !dismissedCombats.contains(combat(target)) : !dismissedSpotters.contains(target)).toList();
        return new CountryHud.Alerts.Alert(alert.index(), HudMenuBar.fill(alert.title(), Map.of("NUM", Integer.toString(targets.size()))), alert.text(), alert.category(), targets);
    }
    private static String combat(String target) { return target.substring(0, target.indexOf('|')); }
    private static boolean listed(CountryHud.Alerts.Alert alert, CountryHud hud, String country) {
        return switch (alert.index()) {
            case NAVAL_COMBAT, IS_SPOTTING -> !alert.targets().isEmpty();
            case DECISION_NEW, DECISION_TIMEOUT -> !decisions(alert, hud, country).isEmpty();
            case PICK_NEW_IDEA -> alert.targets().contains("ideas") || !decisions(alert, hud, country).isEmpty();
            case OUT_OF_FUEL -> alert.targets().contains("low") || shown.contains(OUT_OF_FUEL) || hidden.containsKey(OUT_OF_FUEL);
            default -> !LOCATED.contains(alert.index());
        };
    }
    static void hide(CountryHud.Alerts.Alert alert) {
        if (alert.index() == NAVAL_COMBAT) { alert.targets().forEach(target -> dismissedCombats.add(combat(target))); return; }
        if (alert.index() == IS_SPOTTING) { dismissedSpotters.addAll(alert.targets()); return; }
        if (!shown.remove((Integer)alert.index())) return;
        if (RESULTS.contains(alert.index())) ask(alert.index(), false);
        hidden.put(alert.index(), alert.targets());
        HudMenuBar.showGlow(control(alert.index()), false);
    }
    private static boolean renewed(CountryHud.Alerts.Alert alert, List<String> dismissed) {
        if (alert.index() == UNASSIGNED_DIVISIONS) return Integer.parseInt(alert.targets().getFirst()) > Integer.parseInt(dismissed.getFirst());
        return RENEWED.contains(alert.index()) && !dismissed.containsAll(alert.targets());
    }
    static List<CountryHud.DecisionAlerts.Item> decisions(CountryHud.Alerts.Alert alert, CountryHud hud, String country) {
        var alerts = hud.decisionAlerts();
        if (alerts == null) return List.of();
        if (alert.index() != DECISION_TIMEOUT)
            return HudMenuBar.trackedDecisions(alerts, country).stream().filter(item -> alert.targets().contains(item.id()) == (alert.index() == PICK_NEW_IDEA)).toList();
        var preferences = DecisionPreferences.current();
        String owner = HudMenuBar.decisionCountry(country);
        return alerts.timeouts().stream().filter(item -> item.id().startsWith("event/") || !item.glow() || preferences.tracked(owner, item.id())).toList();
    }
    static String tooltip(CountryHud.Alerts.Alert alert, CountryHud hud, String country) {
        String text = alert.text();
        var texts = hud.alerts().texts();
        if (alert.index() == DECISION_NEW || alert.index() == DECISION_TIMEOUT || alert.index() == PICK_NEW_IDEA) {
            var items = decisions(alert, hud, country);
            var list = new StringBuilder();
            if (items.isEmpty()) text = text.replaceFirst("[^\n]*\n\\$LIST\\$\n", "");
            if (alert.index() != DECISION_TIMEOUT) {
                int limit = hud.alerts().decisionLimit();
                for (int i = 0; i < items.size() && i < limit; i++) list.append(" - ").append(items.get(i).name()).append('\n');
                if (items.size() > limit) list.append(HudMenuBar.fill(texts.getOrDefault("alert_decision_new_delayed_more", ""), Map.of("COUNT", Integer.toString(items.size())))).append('\n');
            } else for (var item : items)
                list.append(HudMenuBar.fill(texts.getOrDefault("TIMEOUT_ITEM_LOC", "$NAME$"), Map.of("NAME", item.name(), "DAYS", Integer.toString(item.days())))).append('\n');
            text = HudMenuBar.fill(text, Map.of("LIST", list.toString()));
        }
        if (RESULTS.contains(alert.index())) text = visitedResults(alert);
        return ProtocolTooltip.delayed(alert.title(), "\n", text);
    }
    private static String visitedResults(CountryHud.Alerts.Alert alert) {
        int last = alert.targets().indexOf(visited.getOrDefault(alert.index(), ""));
        if (last < 0 || last >= LISTED_RESULTS) return alert.text();
        var lines = alert.text().split("\n", -1);
        lines[1] = "§H" + lines[1];
        lines[last + 1] += "§!";
        return String.join("\n", lines);
    }
    static int perRow(int width) { return Math.max(1, ((int)(width * 2 / HudMenuBar.scale(width)) - END_X - START_X) / STEP_X); }
    static int x(int slot, int perRow) { return TOPBAR_LEFT + START_X + slot % perRow * STEP_X; }
    static int y(int slot, int perRow) { return TOPBAR_TOP + START_Y + slot / perRow * STEP_Y; }
    static int slotAt(int width, int count, double mx, double my) {
        float k = HudMenuBar.scale(width) / 2;
        int perRow = perRow(width);
        for (int slot = 0; slot < count; slot++) {
            int x = x(slot, perRow), y = y(slot, perRow);
            if (mx >= x * k && mx < (x + ICON_WIDTH) * k && my >= y * k && my < (y + ICON_HEIGHT) * k) return slot;
        }
        return -1;
    }
    public static boolean covers(double mx, double my) {
        if (!dev.hoi.client.ClientCampaignHud.visible()) return false;
        int width = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        return slotAt(width, shown.size(), mx, my) >= 0;
    }
    static void draw(GuiGraphicsExtractor g, int width, List<CountryHud.Alerts.Alert> alerts) {
        if (DialogCoordinator.renderingContent() || alerts.isEmpty()) return;
        float k = HudMenuBar.scale(width) / 2;
        int perRow = perRow(width);
        g.pose().pushMatrix();
        g.pose().scale(k, k);
        for (int slot = 0; slot < alerts.size(); slot++) {
            var alert = alerts.get(slot);
            int x = x(slot, perRow), y = y(slot, perRow), frame = FRAMES[alert.index()];
            String control = control(alert.index());
            g.blit(SHEETS.get(HudMenuBar.suffix(control)), x, y, x + ICON_WIDTH, y + ICON_HEIGHT, (frame - 1) * ICON_WIDTH / (float)SHEET_WIDTH, frame * ICON_WIDTH / (float)SHEET_WIDTH, 0, 1);
            HudMenuBar.glow(g, control, "alerts/glow/" + (alert.category() == CountryHud.Alerts.Alert.HIGH ? "red" : "yellow"), x, y);
        }
        g.pose().popMatrix();
    }
    static void open(CountryHud.Alerts.Alert alert, boolean shift) {
        switch (alert.index()) {
            case NO_RESEARCH -> { if (shift) NetworkScreens.openFreeResearchSlot(); else NetworkScreens.openMenu(MenuTab.RESEARCH); }
            case FREE_CIVILIAN_FACTORIES -> NetworkScreens.openMenu(MenuTab.CONSTRUCTION);
            case PRODUCTION_WITHOUT_TEMPLATE, FREE_MILITARY_FACTORIES, FREE_NAVAL_DOCKYARDS, NO_EQUIPMENT_PRODUCTION, OUTDATED_EQUIPMENT -> NetworkScreens.openMenu(MenuTab.PRODUCTION);
            case DEPLOYMENT_READY, NOT_TRAINING -> NetworkScreens.openMenu(MenuTab.RECRUITMENT);
            case AIR_WINGS_UNASSIGNED -> MapModeHud.request("air", "", null);
            case AIR_RESERVES_UNUSED -> onMap("air", alert.index(), shift, "");
            case LOSING_TRAINS -> onMap("air", alert.index(), shift, alert.targets().getFirst());
            case UNASSIGNED_DIVISIONS -> onMap("army", alert.index(), shift, "");
            case EXPENSIVE_SHIPS_LOW_STR -> onMap("navy", alert.index(), shift, "");
            case IS_SPOTTING -> onMap("navy", alert.index(), shift, next(alert));
            case PICK_NEW_IDEA -> NetworkScreens.openMenu(MenuTab.POLITICS);
            case SELECT_FOCUS, BLOCKED_FOCUS -> NetworkScreens.openFocus();
            case UNFULFILLED_IMPORTS, OUT_OF_FUEL -> NetworkScreens.openMenu(MenuTab.TRADE);
            case OFFICER_CORPS -> NetworkScreens.openMenu(MenuTab.OFFICER_CORPS);
            case DOCTRINE_UNLOCK -> {
                if (doctrine >= alert.targets().size()) doctrine = 0;
                DoctrineScreen.open(null, alert.targets().get(doctrine++));
            }
            case ORGANIZATION_TRAITS -> CommanderHud.open(new CommanderHudPayloads.Open(CommanderHudPayloads.Mode.ORGANIZATION, next(alert)));
            case AVAILABLE_WARGOAL, PAUSED_ACTIONS -> {
                String target = next(alert.targets(), DialogCoordinator.contentScreen() instanceof DiplomacyCountryScreen screen ? screen.target() : "");
                NetworkScreens.openCountry(target);
                if (alert.index() == AVAILABLE_WARGOAL) ask(alert.index(), shift, target);
            }
            case ENEMY_GENERATE_WARGOAL -> NetworkScreens.openCountry(dev.hoi.client.ClientCampaignHud.country());
            case NAVAL_COMBAT, NAVAL_BATTLE_RESULTS, NAVAL_CONVOY_RAIDING_RESULTS, PORT_STRIKE_RESULTS, RESISTANCE, RAID_AVAILABLE, RAID_LAUNCHABLE, RAID_COMPLETED, GOT_RAIDED -> { if (!alert.targets().isEmpty()) ask(alert.index(), shift, next(alert)); }
            case IS_AT_WAR -> NetworkScreens.openWorldTension(DiplomacyWorldTensionView.Sort.WARS);
            case NOT_ENOUGH_GARRISON -> MapOccupationHud.open();
            case ENEMY_CRYPTO_IS_BROKEN, NO_CRYPTO_IS_BEING_DECRYPTED -> NetworkScreens.openAgency("cryptology", "");
            case OPERATIVE_READY_TO_RECRUIT -> {
                if (!MapModeHud.request("operatives", "", () -> { NetworkScreens.openAgency("operations", "recruit"); return true; })) NetworkScreens.openAgency("operations", "recruit");
            }
            case LACK_OF_RESOURCES -> {
                if (!shift) NetworkScreens.openShortage(alert.targets());
                else if (ask(alert.index(), true)) AudioUiSounds.play("ui.click");
            }
            case DECISION_NEW, DECISION_TIMEOUT -> NetworkScreens.openMenu(MenuTab.DECISIONS);
            default -> {}
        }
    }
    private static String next(CountryHud.Alerts.Alert alert) {
        String target = next(alert.targets(), visited.getOrDefault(alert.index(), ""));
        visited.put(alert.index(), target);
        return target;
    }
    static String next(List<String> targets, String current) { return targets.get((targets.indexOf(current) + 1) % targets.size()); }
    private static boolean ask(int index, boolean shift) { return ask(index, shift, ""); }
    static boolean ask(int index, boolean shift, String target) {
        if (!ClientPlayNetworking.canSend(HudPayloads.Alert.TYPE)) return false;
        ClientPlayNetworking.send(new HudPayloads.Alert(dev.hoi.client.ClientCampaignHud.country(), index, shift, target));
        return true;
    }
    static void onMap(String mode, int index, boolean shift, String target) {
        if (!MapModeHud.request(mode, "", () -> CommanderHud.arrived() && ask(index, shift, target))) ask(index, shift, target);
    }
    static Button button(int screenWidth, String country) {
        float k = HudMenuBar.scale(screenWidth) / 2;
        int left = (int)Math.floor((TOPBAR_LEFT + START_X) * k), top = (int)Math.floor((TOPBAR_TOP + START_Y) * k);
        return new Button(left, top, Math.min((int)Math.ceil(perRow(screenWidth) * STEP_X * k), HudMusicButton.x(screenWidth) - left), Math.max(1, (int)Math.ceil(ICON_HEIGHT * k)), Component.literal("알림"), button -> {}, message -> message.get()) {
            @Override public boolean isMouseOver(double mx, double my) { return active && visible && slotAt(screenWidth, shown.size(), mx, my) >= 0; }
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {}
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
                var hud = HudMenuBar.snapshot(null);
                var alerts = update(hud, country);
                int hovered = active ? slotAt(screenWidth, alerts.size(), mx, my) : -1;
                for (int slot = 0; slot < alerts.size(); slot++) HudMenuBar.hover(control(alerts.get(slot).index()), slot == hovered, "ui.menu_over");
                draw(g, screenWidth, alerts);
                if (hovered >= 0) Tooltips.drawExact(g, Minecraft.getInstance().font, tooltip(alerts.get(hovered), hud, country), mx, my);
            }
            @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                if (!active || !visible) return false;
                var alerts = update(HudMenuBar.snapshot(null), country);
                int slot = slotAt(screenWidth, alerts.size(), event.x(), event.y());
                if (slot < 0) return false;
                var alert = alerts.get(slot);
                if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) { if (alert.index() != IS_AT_WAR && alert.index() != VOLUNTEER_TRANSFER) hide(alert); return true; }
                if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
                HudMenuBar.press(control(alert.index()));
                open(alert, event.hasShiftDown());
                return true;
            }
        };
    }
}
