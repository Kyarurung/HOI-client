package dev.hoi.client;

import dev.hoi.client.network.NetworkScreens;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.lobby.LobbyReadyGlow;
import dev.hoi.client.screen.lobby.LobbySession;
import dev.hoi.client.screen.raid.RaidScreen;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiText;
import dev.hoi.protocol.research.ResearchPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.resources.Identifier;

public final class HoiClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        dev.hoi.client.audio.AudioKoreanMusic.loadSettings();
        ResearchPayloads.registerPayloadTypes();
        dev.hoi.client.input.InputMapInfo.register();
        dev.hoi.client.loading.LoadingScreen.register();
        dev.hoi.client.ui.hud.HudVisibility.register();
        dev.hoi.client.map.supply.SupplyHubHover.register();
        dev.hoi.client.map.air.AirRadarHover.register();
        dev.hoi.client.map.commander.CommanderUnitHud.register();
        dev.hoi.client.map.MapOccupationHud.register();
        dev.hoi.client.map.agency.AgencyRaidHud.register();
        dev.hoi.client.map.agency.AgencyHud.register();
        dev.hoi.client.map.commander.CommanderHud.register();
        dev.hoi.client.map.MapModeHud.register();
        dev.hoi.client.map.agency.AgencyRaidHud.registerWindow();
        dev.hoi.client.map.MapWindowInput.register();
        ClientCampaignHud.register();
        dev.hoi.client.screen.peace.PeaceScreen.register();
        dev.hoi.client.map.MapCountryNameRender.register();
        dev.hoi.client.ui.UiSpriteMotion.register();
        dev.hoi.client.map.MapSkyRender.register(); dev.hoi.client.map.MapEdgeRender.register();
        dev.hoi.client.map.MapNightLight.register();
        dev.hoi.client.map.MapFogRender.register();
        dev.hoi.client.map.MapSunRender.register(); dev.hoi.client.map.MapWaterRender.register(); dev.hoi.client.map.MapBlastRender.register();
        DialogCoordinator.register();
        dev.hoi.protocol.audio.AudioPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.audio.AudioPayloads.Signal.TYPE, (packet, context) -> AudioUiSounds.receive(packet.cue()));
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.audio.AudioPayloads.Music.TYPE, (packet, context) -> dev.hoi.client.audio.AudioStoryMusic.play(packet.event()));
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.audio.AudioPayloads.Sound.TYPE, (packet, context) -> dev.hoi.client.audio.AudioStorySounds.play(packet.event()));
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.unit.UnitAudio.Snapshot.TYPE, (packet, context) -> dev.hoi.client.audio.AudioUnitVoices.receive(packet));
        SceneRenderer.register();
        dev.hoi.protocol.industry.IndustryConstructionPayloads.registerPayloadTypes();
        dev.hoi.protocol.country.CountryPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.country.CountryDisplay.Table.TYPE, (packet, context) -> dev.hoi.client.ui.country.CountryDisplays.accept(packet));
        dev.hoi.protocol.diplomacy.DiplomacyWorldTensionPayloads.registerPayloadTypes();
        net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
                .registerReloadListener(Identifier.fromNamespaceAndPath("hoi", "ui_image_dimensions"),
                        (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> { UiAssets.clear(); LobbyReadyGlow.clear(); RaidScreen.resourcesReloaded(); dev.hoi.client.audio.AudioStorySounds.clear(); net.minecraft.client.Minecraft.getInstance().execute(dev.hoi.client.audio.AudioUnitVoices::reset); SceneRenderer.resourcesReloaded(); dev.hoi.client.audio.AudioKoreanMusic.reload(manager); });
        ClientTickEvents.START_CLIENT_TICK.register(InputSidebarMovement::tick);
        NetworkScreens.register();
        LobbySession.register();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> registerCommands(dispatcher));
        ClientTickEvents.END_CLIENT_TICK.register(client -> { UiText.tick(client); dev.hoi.client.audio.AudioUnitVoices.tick(); dev.hoi.client.audio.AudioStoryMusic.tick(); dev.hoi.client.audio.AudioKoreanMusic.tick(); });
        ClientSessionReset.register();
    }
    static void registerCommands(com.mojang.brigadier.CommandDispatcher<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("hoi-music").executes(context -> { var client = net.minecraft.client.Minecraft.getInstance(); client.gui.setScreen(new dev.hoi.client.screen.ScreenKoreanMusic(client.gui.screen())); return 1; }));
    }
    public static void open() { NetworkScreens.open(); }
    public static void openResearchDetail(String id) { NetworkScreens.openResearchDetail(id); }
    public static void cancelOpen() { NetworkScreens.cancelOpen(); }
    public static void openCountry(String target) { NetworkScreens.openCountry(target); }
    public static void openWorldTension() { NetworkScreens.openWorldTension(); }
    public static void openConstruction() { NetworkScreens.openConstruction(); }
    public static void openIndustry(dev.hoi.protocol.menu.MenuTab tab) { NetworkScreens.openIndustry(tab); }
    public static void openAgency() { NetworkScreens.openAgency(); }
    public static void openMenu(dev.hoi.protocol.menu.MenuTab tab) { NetworkScreens.openMenu(tab); }
    public static void send(ResearchPayloads.Request request) { NetworkScreens.send(request); }
}
