package dev.hoi.client.ui.hud;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.screen.ScreenKoreanMusic;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

public final class HudVisibility {
    public interface HudLayer { void draw(GuiGraphicsExtractor g, int mouseX, int mouseY); }
    private static final List<HudLayer> LOADING = new ArrayList<>();
    private static boolean drawing;
    private HudVisibility() {}
    public static boolean connected() {
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.getSendable().stream().anyMatch(id -> id.getNamespace().equals("hoi"));
    }
    public static boolean loading() { return Minecraft.getInstance().gui.screen() instanceof LevelLoadingScreen; }
    public static boolean own(Screen screen) { return screen != null && screen.getClass().getPackageName().startsWith("dev.hoi.client."); }
    public static Screen content() {
        var screen = loading() ? MapModeHud.returning() : DialogCoordinator.contentScreen();
        return own(screen) && !(screen instanceof ScreenKoreanMusic) ? screen : null;
    }
    public static boolean text() {
        var screen = Minecraft.getInstance().gui.screen();
        return drawing || (screen == null ? ClientCampaignHud.visible() : own(screen));
    }
    public static void draw(Runnable content) {
        boolean outer = drawing;
        drawing = true;
        try { content.run(); } finally { drawing = outer; }
    }
    public static void register() {
        for (var id : List.of(VanillaHudElements.HOTBAR, VanillaHudElements.SPECTATOR_MENU, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR,
                VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
                VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.SPECTATOR_TOOLTIP, VanillaHudElements.OVERLAY_MESSAGE))
            HudElementRegistry.replaceElement(id, original -> (g, delta) -> { if (!connected()) original.extractRenderState(g, delta); });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof LevelLoadingScreen) ScreenEvents.afterExtract(screen).register((current, g, mx, my, delta) -> loading(g, delta));
        });
    }
    public static void register(Identifier after, String id, boolean loading, HudLayer layer) {
        if (loading) LOADING.addFirst(layer);
        HudElementRegistry.attachElementAfter(after, Identifier.parse(id), (g, delta) -> {
            if (content() != null) return;
            boolean free = Minecraft.getInstance().gui.screen() == null;
            draw(() -> layer.draw(g, free ? g.guiWidth() / 2 : -1, free ? g.guiHeight() / 2 : -1));
        });
    }
    private static void loading(GuiGraphicsExtractor g, float delta) {
        var client = Minecraft.getInstance();
        if (!ClientCampaignHud.visible() || client.level == null) return;
        var screen = DialogCoordinator.over(MapModeHud.returning());
        g.nextStratum();
        draw(() -> {
            if (content() == null && !client.gui.hud.isHidden()) for (var layer : LOADING) layer.draw(g, -1, -1);
            if (screen == null) return;
            ScreenEvents.beforeExtract(screen).invoker().beforeExtract(screen, g, -1, -1, delta);
            screen.extractRenderState(g, -1, -1, delta);
            ScreenEvents.afterExtract(screen).invoker().afterExtract(screen, g, -1, -1, delta);
        });
    }
}
