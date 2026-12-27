package dev.hoi.client.map.agency;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.raid.RaidScreen;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.protocol.raid.RaidPayloads;
import dev.hoi.protocol.raid.RaidView;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;

public final class AgencyRaidHud {
    private static final Set<String> HIDDEN = new HashSet<>();
    private static RaidScreen screen;
    private static String country = "", hiddenCountry = "";
    private static java.util.function.Consumer<RaidPayloads.Request> transport = request -> {
        if (ClientPlayNetworking.canSend(RaidPayloads.Request.TYPE)) ClientPlayNetworking.send(request);
    };
    private AgencyRaidHud() {}
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        HudVisibility.register("hoi:raid_map", false, (x, y) -> shown() && screen.coversMap(x, y), (g, mx, my) -> { if (shown()) { resize(); screen.extractMapState(g, mx, my); } });
    }
    public static void registerWindow() {
        HudVisibility.register("hoi:raid_window", false, (x, y) -> shown() && screen.covers(x, y), (g, mx, my) -> { if (shown()) screen.extractRenderState(g, mx, my, 0); });
    }
    public static boolean active() {
        var client = Minecraft.getInstance();
        return client.player != null && client.level != null && ClientCampaignHud.visible()
                && client.level.dimension().identifier().toString().startsWith("hoi:atlas_");
    }
    private static boolean current() {
        return screen != null && active() && country.equals(ClientCampaignHud.country());
    }
    private static boolean visible() { return current() && !Minecraft.getInstance().gui.hud.isHidden() && HudVisibility.world(); }
    private static boolean shown() { return visible() && !HudVisibility.loading(); }
    private static void tick() {
        if (!active()) { reset(); return; }
        if (screen != null && !current()) reset();
        if (screen == null) {
            country = ClientCampaignHud.country();
            if (!country.equals(hiddenCountry)) { HIDDEN.clear(); hiddenCountry = country; }
            screen = new RaidScreen(java.util.UUID.randomUUID().toString(), null, transport);
            screen.overlay(HIDDEN); resize(); screen.open();
        } else { resize(); screen.tick(); }
    }
    private static void resize() {
        var client = Minecraft.getInstance();
        int width = client.getWindow().getGuiScaledWidth(), height = client.getWindow().getGuiScaledHeight();
        if (screen.width != width || screen.height != height) screen.init(width, height);
    }
    public static void reset() {
        if (screen != null) screen.removed();
        screen = null; country = "";
    }
    public static void clear() { reset(); HIDDEN.clear(); }
    public static void accept(RaidView view) { if (current()) screen.update(view); }
    public static void accept(RaidPayloads.Highlight packet) { if (current()) screen.accept(packet); }
    public static List<RaidView.Category> categories() { return visible() && screen.snapshot() != null ? screen.snapshot().categories() : List.of(); }
    public static String filterTooltip() { return visible() && screen.snapshot() != null ? screen.snapshot().filterTooltip() : ""; }
    public static boolean hidden(String category) { return HIDDEN.contains(category); }
    public static void toggle(String category) { if (!HIDDEN.add(category)) HIDDEN.remove(category); }
    public static dev.hoi.client.screen.raid.RaidSources sources() { return visible() && screen.showingSources() ? screen.sources() : null; }
    public static boolean click(MouseButtonEvent event, boolean twice) {
        return visible() && screen.mouseClicked(event, twice);
    }
    public static boolean drag(MouseButtonEvent event, double dx, double dy) {
        return visible() && screen.mouseDragged(event, dx, dy);
    }
    public static boolean release(MouseButtonEvent event) { return visible() && screen.mouseReleased(event); }
    public static boolean scroll(double x, double y, double horizontal, double vertical) {
        return visible() && screen.mouseScrolled(x, y, horizontal, vertical);
    }
    public static boolean closePanel() {
        if (!visible() || screen.snapshot() == null || screen.snapshot().setup() == null && screen.snapshot().window() == null) return false;
        screen.onClose(); return true;
    }
    public static boolean allowsMovement() { return !visible() || screen.allowsMovement(); }
}
