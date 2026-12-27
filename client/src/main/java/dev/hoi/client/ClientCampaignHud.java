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
        if (visible()) HudMenuBar.drawPassive(g, g.guiWidth(), hud, country);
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
        HudVisibility.register("hoi:country_hud", true, (x, y) -> false, (g, mx, my) -> {
            var client = Minecraft.getInstance();
            if (client.level == null || HudVisibility.ownsBar()) return;
            draw(g);
            int x = (int)client.mouseHandler.getScaledXPos(client.getWindow()), y = (int)client.mouseHandler.getScaledYPos(client.getWindow());
            if (visible() && client.gui.screen() instanceof HudVisibility.HudWindow && !HudVisibility.windowed(x, y)) dev.hoi.client.ui.hud.HudMenuBar.drawTooltip(g, g.guiWidth(), hud, x, y, 0);
        });
    }
}
