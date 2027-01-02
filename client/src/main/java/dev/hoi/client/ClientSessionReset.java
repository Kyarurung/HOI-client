package dev.hoi.client;

import dev.hoi.client.audio.AudioStorySounds;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.audio.AudioUnitVoices;
import dev.hoi.client.input.InputMenuShortcut;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.MapBlastRender;
import dev.hoi.client.map.MapEffectRender;
import dev.hoi.client.map.MapFogRender;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapOccupationHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.agency.AgencyNetworks;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.map.air.AirRadarHover;
import dev.hoi.client.map.air.AirRangeOverlay;
import dev.hoi.client.map.commander.CommanderBattleMarkers;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderUnitHover;
import dev.hoi.client.map.commander.CommanderUnitHud;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.client.map.supply.SupplyHubHover;
import dev.hoi.client.network.NetworkScreens;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.lobby.LobbySession;
import dev.hoi.client.screen.peace.PeaceScreen;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudTimeControls;
import dev.hoi.protocol.hud.HudPayloads;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

public final class ClientSessionReset {
    private static boolean connected;
    private ClientSessionReset() {}
    static void register() {
        ClientPlayConnectionEvents.INIT.register((handler, client) -> clear(client));
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            boolean now = client.getConnection() != null;
            if (connected && !now) clear(client);
            connected = now;
        });
    }
    public static void clear(Minecraft client) {
        LoadingScreen.reset();
        ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
        HudMenuBar.clear();
        HudTimeControls.reset();
        CountryDisplays.clear();
        IndustryScreen.clearPreferences();
        DialogCoordinator.reset();
        PeaceScreen.reset();
        LobbySession.reset();
        NetworkScreens.reset(client);
        MapModeHud.reset();
        MapOccupationHud.reset();
        SupplyHubHover.reset();
        SceneRenderer.clear();
        MapFogRender.clear();
        MapEffectRender.clear();
        MapBlastRender.clear();
        AirRadarHover.reset();
        AirRangeOverlay.clear();
        CommanderHud.reset();
        CommanderOrders.clear();
        CommanderUnitHud.reset();
        CommanderUnitHover.reset();
        CommanderBattleMarkers.accept(null);
        AgencyHud.reset();
        AgencyNetworks.invalidate();
        AgencyRaidHud.clear();
        InputMenuShortcut.reset();
        InputSidebarMovement.release(client);
        AudioUiSounds.reset();
        AudioUnitVoices.reset();
        AudioStorySounds.clear();
    }
}
