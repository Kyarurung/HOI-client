package dev.hoi.client.screen.lobby;

import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.scene.SceneAssembler;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.protocol.lobby.LobbyPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.menu.MenuPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class LobbySession {
    static final int MESSAGES = 200;
    public static Consumer<LobbyPayloads.Request> requestObserver;
    private static final SceneAssembler PAGES = new SceneAssembler();
    private static final List<Component> LOG = new ArrayList<>();
    private static LobbyPayloads.State state = LobbyPayloads.State.INACTIVE;
    private static MenuView country;
    private static LobbyScreen screen;
    private static int received;
    private LobbySession() {}
    public static void register() {
        LobbyPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(LobbyPayloads.State.TYPE, (packet, context) -> accept(packet));
        ClientPlayNetworking.registerGlobalReceiver(MenuPayloads.SelectionPreview.TYPE, (packet, context) -> { if (!packet.json().isEmpty()) country(packet.view()); });
        ClientPlayNetworking.registerGlobalReceiver(LobbyPayloads.Selection.TYPE, (packet, context) -> selection(packet.page()));
        ClientPlayNetworking.registerGlobalReceiver(LobbyPayloads.Refusal.TYPE, (packet, context) -> refuse(packet.reason()));
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> log(message));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> { if (!overlay) log(message); });
        ClientTickEvents.END_CLIENT_TICK.register(LobbySession::tick);
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> { if (!state.active()) original.extractRenderState(g, delta); });
        HudElementRegistry.replaceElement(VanillaHudElements.CHAT, original -> (g, delta) -> {
            var lobby = HudVisibility.base() instanceof LobbyScreen shown ? shown : null;
            if (lobby != null && lobby.listed()) return;
            g.pose().pushMatrix();
            if (lobby != null) g.pose().translate(0, -lobby.chatLift());
            original.extractRenderState(g, delta);
            g.pose().popMatrix();
        });
    }
    public static LobbyPayloads.State state() { return state; }
    public static LobbyPayloads.Member self() {
        var player = Minecraft.getInstance().player;
        return player == null ? null : state.member(player.getUUID());
    }
    static String chosen() { var self = self(); return self == null ? "" : self.country(); }
    static MenuView country() { return country != null && country.country().equals(chosen()) ? country : null; }
    static List<Component> messages() { return LOG; }
    static int received() { return received; }
    public static void accept(LobbyPayloads.State next) {
        String before = chosen();
        state = next;
        if (!next.active()) { clear(); return; }
        if (!before.equals(chosen())) release();
        if (screen != null) screen.refresh();
    }
    public static void country(MenuView view) {
        country = view;
        if (screen != null) screen.refresh();
    }
    public static void selection(MapAtlasScene.Page page) {
        if (!state.active()) return;
        var boxes = PAGES.accept(page);
        if (boxes != null) SceneRenderer.selection(boxes);
    }
    static void refuse(String reason) {
        var text = Component.literal(reason);
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(text);
        log(text);
    }
    private static void log(Component message) {
        if (!state.active()) return;
        LOG.add(message);
        if (LOG.size() > MESSAGES) LOG.removeFirst();
        received++;
    }
    static void send(LobbyPayloads.Request request) {
        if (requestObserver != null) requestObserver.accept(request);
        else if (ClientPlayNetworking.canSend(LobbyPayloads.Request.TYPE)) ClientPlayNetworking.send(request);
    }
    static void send(LobbyPayloads.Order order, UUID target) { send(new LobbyPayloads.Request(order, target)); }
    private static void release() {
        PAGES.clear();
        SceneRenderer.selection(List.of());
    }
    private static void tick(Minecraft client) {
        if (!state.active() || client.player == null || LoadingScreen.shown()) return;
        LobbyCamera.tick(client, state);
        if (client.gui.screen() != null || client.gui.overlay() != null) return;
        if (screen == null) screen = new LobbyScreen();
        client.gui.setScreen(screen);
    }
    private static void clear() {
        release();
        LobbyCamera.reset();
        LOG.clear();
        country = null;
        received = 0;
        screen = null;
        if (HudVisibility.base() instanceof LobbyScreen) Minecraft.getInstance().gui.setScreen(null);
    }
    public static void reset() { accept(LobbyPayloads.State.INACTIVE); }
}
