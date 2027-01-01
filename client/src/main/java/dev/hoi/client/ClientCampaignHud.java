package dev.hoi.client;

import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

public final class ClientCampaignHud {
    private static String country = "";
    private static CountryHud hud = CountryHud.UNKNOWN;
    private static HudPayloads.Clock clock = new HudPayloads.Clock("", "", false);
    private ClientCampaignHud() {}
    public static void accept(HudPayloads.State state) {
        var next = state.hud();
        if(!state.country().isEmpty()&&!state.country().equals(country))dev.hoi.client.audio.AudioKoreanMusic.enable();
        country = state.country(); hud = next;
        if (country.isEmpty()) clock = new HudPayloads.Clock("", "", false);
    }
    public static void accept(HudPayloads.Clock next) { clock = next; }
    public static HudPayloads.Clock clock() { return clock; }
    public static void draw(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        if (!visible()) return;
        var client = Minecraft.getInstance();
        int x = (int)client.mouseHandler.getScaledXPos(client.getWindow()), y = (int)client.mouseHandler.getScaledYPos(client.getWindow());
        boolean window = client.gui.screen() instanceof HudVisibility.HudWindow, reached = window && !HudVisibility.windowed(x, y);
        if (window && !HudVisibility.ownsBar()) {
            HudMenuBar.drawBehind(g, g.guiWidth(), hud, country, reached ? x : -1, reached ? y : -1);
            return;
        }
        HudMenuBar.drawPassive(g, g.guiWidth(), hud, country);
        if (reached) HudMenuBar.drawTooltip(g, g.guiWidth(), hud, x, y, 0);
    }
    public static String country() { return country; }
    public static CountryHud hud() { return hud; }
    public static boolean visible() { return !country.isEmpty(); }
    public static void register() {
        HudPayloads.registerPayloadTypes();
        dev.hoi.client.ui.hud.HudMenuBar.register();
        ClientPlayNetworking.registerGlobalReceiver(HudPayloads.State.TYPE, (packet, context) -> {
            try { accept(packet); }
            catch (IllegalArgumentException error) {
                org.slf4j.LoggerFactory.getLogger(ClientCampaignHud.class).warn("국가 상태를 읽지 못했습니다", error);
                if (!packet.country().equals(country)) accept(HudPayloads.State.HIDDEN);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(HudPayloads.Clock.TYPE, (packet, context) -> accept(packet));
        ClientPlayNetworking.registerGlobalReceiver(HudPayloads.Selection.TYPE, (packet, context) -> dev.hoi.client.map.commander.CommanderHud.select(packet));
        HudVisibility.register("hoi:panel_slide", true, (x, y) -> false, (g, mx, my) -> {
            if (Minecraft.getInstance().level != null && !HudVisibility.ownsBar()) dev.hoi.client.ui.UiPanelSlide.departing(g);
        });
        HudVisibility.register("hoi:country_hud", true, (x, y) -> false, (g, mx, my) -> {
            if (Minecraft.getInstance().level != null && !HudVisibility.ownsBar()) draw(g);
        });
    }
}
