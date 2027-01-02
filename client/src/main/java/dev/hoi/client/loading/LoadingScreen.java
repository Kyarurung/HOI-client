package dev.hoi.client.loading;

import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.mixin.loading.LoadingConnection;
import dev.hoi.client.mixin.loading.LoadingReload;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiPanelSlide;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.impl.networking.ChannelInfoHolder;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerReconfigScreen;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

public final class LoadingScreen {
    private enum Stage { LOADING_DATABASES, LOADING_GUI, LOADING_HISTORY, LOADING_MAP_SPRITES }
    private static final long TURN = 15_000_000_000L;
    private static final int STALL = 200, WAIT = 1200;
    private static boolean shown, joining;
    private static Connection connection;
    private static String tip = "";
    private static long changed;
    private static Stage stage = Stage.LOADING_DATABASES;
    private static float progress;
    private static int stalled, waited, loaded;
    private LoadingScreen() {}
    public static void register() {
        ClientConfigurationConnectionEvents.INIT.register((handler, client) -> client.execute(() -> connection = ((LoadingConnection)handler).hoiConnection()));
        ClientConfigurationConnectionEvents.COMPLETE.register((handler, client) -> {
            if (shown || connection == null) return;
            if (hoi()) join(); else connection = null;
        });
        ClientTickEvents.END_CLIENT_TICK.register(LoadingScreen::tick);
    }
    private static void tick(Minecraft client) {
        if (!shown) return;
        boolean working = client.gui.overlay() != null;
        if (client.level != null && !working) stalled++;
        if (client.level != null || working || !covers() || LoadingDownload.active()) waited = 0;
        else if (++waited >= WAIT) connection.disconnect(Component.translatable("disconnect.timeout"));
    }
    public static boolean shown() { return shown; }
    public static boolean covers() {
        if (!shown) return false;
        var client = Minecraft.getInstance();
        var screen = client.gui.screen();
        return client.level == null ? screen == null || connecting(screen) || screen instanceof LevelLoadingScreen
                : !(screen instanceof ConfirmScreen) && !(screen instanceof DisconnectedScreen);
    }
    public static boolean keeps(Screen screen) { return shown && !joining && !(screen instanceof LevelLoadingScreen); }
    private static boolean connecting(Screen screen) { return screen instanceof ConnectScreen || screen instanceof ServerReconfigScreen; }
    public static void travel() {
        var client = Minecraft.getInstance();
        if (!HudVisibility.connected()) return;
        LoadingMap.reset();
        stalled = loaded = 0;
        if (shown) return;
        connection = client.getConnection().getConnection();
        if (client.gui.screen() == null) KeyMapping.releaseAll();
        show(Stage.LOADING_MAP_SPRITES);
    }
    public static boolean update() {
        var client = Minecraft.getInstance();
        if (connection != null && !connection.isConnected() && !(shown && client.gui.screen() instanceof LoadingConnection waiting && waiting.hoiConnection() == connection)) reset();
        if (!shown && client.level == null && hoi()) {
            LoadingPicture.prepare();
            if (LoadingPicture.prepared()) join();
        }
        if (!shown) return false;
        advance(client);
        if (joining) {
            LoadingPicture.prepare();
            if (System.nanoTime() - changed >= TURN && LoadingPicture.prepared()) turn();
        }
        return covers();
    }
    public static boolean hoi() {
        return connection != null && ((ChannelInfoHolder)connection).fabric_getPendingChannelsNames(ConnectionProtocol.PLAY).stream().anyMatch(id -> id.getNamespace().equals("hoi"));
    }
    private static void join() {
        joining = true;
        LoadingMap.reset();
        stalled = loaded = 0;
        show(Stage.LOADING_DATABASES);
    }
    private static void show(Stage first) {
        shown = true;
        stage = first;
        progress = 0;
        turn();
    }
    private static void turn() {
        LoadingPicture.turn();
        tip = LoadingTexts.any(LoadingTexts.ALL.tips());
        changed = System.nanoTime();
    }
    private static void advance(Minecraft client) {
        if (client.gui.overlay() instanceof LoadingOverlay overlay) {
            stage = Stage.LOADING_GUI;
            progress = ((LoadingReload)overlay).hoiReload().getActualProgress();
            return;
        }
        if (client.level == null || client.player == null) {
            stage = LoadingDownload.active() ? Stage.LOADING_GUI : Stage.LOADING_DATABASES;
            progress = LoadingDownload.progress();
            return;
        }
        if (MapModeHud.travelling()) {
            stage = Stage.LOADING_MAP_SPRITES;
            progress = 0;
            stalled = 0;
            return;
        }
        var chunks = LoadingMap.chunks(client);
        stage = joining && chunks.loaded() == 0 ? Stage.LOADING_HISTORY : Stage.LOADING_MAP_SPRITES;
        progress = chunks.progress();
        if (chunks.loaded() > loaded) stalled = 0;
        loaded = chunks.loaded();
        if (!(client.gui.screen() instanceof LevelLoadingScreen) && LoadingMap.ready(client, chunks, System.nanoTime()) || stalled >= STALL) finish(client);
    }
    private static void finish(Minecraft client) {
        hide();
        connection = null;
        LoadingPicture.prepare();
        UiPanelSlide.rest();
        if (client.gui.screen() != null) return;
        KeyMapping.setAll();
        KeyMapping.restoreToggleStatesOnScreenClosed();
    }
    private static void hide() {
        shown = joining = false;
        tip = "";
        changed = 0;
        stage = Stage.LOADING_DATABASES;
        progress = 0;
        stalled = waited = loaded = 0;
        LoadingMap.reset();
        LoadingDownload.reset();
        LoadingPicture.release();
    }
    public static void reset() {
        if (connection != null && connection.isConnected()) return;
        hide();
        connection = null;
        LoadingInput.reset();
        LoadingPicture.discard();
    }
    public static void draw(GuiGraphicsExtractor g) { HudVisibility.draw(() -> paint(g)); }
    private static void paint(GuiGraphicsExtractor g) {
        int width = g.guiWidth(), height = g.guiHeight();
        float scale = HudMenuBar.scale(width);
        g.fill(0, 0, width, height, 0xFF000000);
        LoadingPicture.draw(g);
        place(g, width / 2f, 0, scale / 2);
        UiAssets.draw(g, "loading/status", -700, 0, 1400, 92);
        UiAssets.drawExact(g, "loading/progress_empty", -468, 62, 934, 35);
        int filled = Math.round(934 * Math.clamp(progress, 0, 1));
        g.pose().translate(-468, 62);
        g.pose().scale(1, 35 / 40f);
        if (filled > 0) g.blit(Identifier.parse("hoi:textures/gui/loading/progress_full.png"), 0, 0, filled, 40, 0, filled / 934f, 0, 1);
        g.pose().popMatrix();
        place(g, width / 2f, 0, scale);
        var header = UiNativeFont.VCR02_24.font();
        UiText.rows(g, header, List.of(line(LoadingTexts.ALL.status().get(stage.name()))), -200, 6.5f, 400, UiNativeFont.WHITE, 0);
        g.pose().popMatrix();
        place(g, width / 2f, height, scale / 2);
        UiAssets.draw(g, "loading/tip", -700, -147, 1400, 148);
        g.pose().popMatrix();
        place(g, width / 2f, height, scale);
        var small = UiNativeFont.VCR02_16.font();
        UiText.middleRows(g, small, small.split(Component.literal(tip), 450), -225, -28.5, 450, UiNativeFont.WHITE, 0);
        g.pose().popMatrix();
        place(g, width, height, scale / 2);
        UiAssets.draw(g, "loading/developer", -130, -175, 128, 192);
        g.pose().popMatrix();
    }
    private static void place(GuiGraphicsExtractor g, float x, float y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
    }
    private static FormattedCharSequence line(String text) { return Component.literal(text).getVisualOrderText(); }
}
