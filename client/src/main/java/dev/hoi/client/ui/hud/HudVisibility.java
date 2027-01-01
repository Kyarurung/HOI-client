package dev.hoi.client.ui.hud;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.ui.UiPanelSlide;
import dev.hoi.client.ui.UiWindowFade;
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
    public interface HudArea { boolean covers(double x, double y); }
    public interface HudWindow {
        Screen backdrop();
        boolean covers(double x, double y);
    }
    private record Layer(String id, boolean loading, HudArea area, HudLayer content) {}
    private static final List<Layer> LAYERS = new ArrayList<>();
    private static Identifier last = VanillaHudElements.BOSS_BAR;
    private static boolean drawing;
    private HudVisibility() {}
    public static boolean connected() {
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.getSendable().stream().anyMatch(id -> id.getNamespace().equals("hoi"));
    }
    public static boolean loading() { return Minecraft.getInstance().gui.screen() instanceof LevelLoadingScreen; }
    public static boolean own(Screen screen) { return screen != null && screen.getClass().getPackageName().startsWith("dev.hoi.client."); }
    public static Screen base() {
        var screen = loading() ? MapModeHud.returning() : Minecraft.getInstance().gui.screen();
        while (screen instanceof HudWindow window) screen = window.backdrop();
        return own(screen) ? screen : null;
    }
    public static int left() {
        var base = base();
        return base == null ? 0 : base instanceof InputSidebarMovement.InputMovementScreen sidebar ? sidebar.unitHudLeft() : Integer.MAX_VALUE;
    }
    public static boolean world() { return left() < Minecraft.getInstance().getWindow().getGuiScaledWidth(); }
    public static boolean ownsBar() {
        var screen = loading() ? MapModeHud.returning() : Minecraft.getInstance().gui.screen();
        while (screen != null) {
            if (!(screen instanceof DialogStack) && screen.children().stream().anyMatch(HudMenuBar.HudTabButton.class::isInstance)) return true;
            screen = screen instanceof HudWindow window ? window.backdrop() : null;
        }
        return false;
    }
    public static boolean windowed(double x, double y) {
        for (var screen = Minecraft.getInstance().gui.screen(); screen instanceof HudWindow window; screen = window.backdrop()) if (window.covers(x, y)) return true;
        return false;
    }
    public static boolean open(double x, double y) {
        var client = Minecraft.getInstance();
        var screen = client.gui.screen();
        if (screen == null) return true;
        if (!own(screen) || y < HudMenuBar.height(client.getWindow().getGuiScaledWidth()) || HudAlertBar.covers(x, y)) return false;
        if (windowed(x, y)) return false;
        while (screen instanceof HudWindow window) screen = window.backdrop();
        return screen == null || screen instanceof InputSidebarMovement.InputMovementScreen sidebar && x >= sidebar.unitHudLeft() && !sidebar.covers(x, y);
    }
    public static boolean reaches(String id, double x, double y) {
        if (!open(x, y)) return false;
        boolean above = false;
        for (var layer : LAYERS) {
            if (above && layer.area().covers(x, y)) return false;
            above |= layer.id().equals(id);
        }
        return above;
    }
    public static boolean uncovered(double x, double y) { return open(x, y) && LAYERS.stream().noneMatch(layer -> layer.area().covers(x, y)); }
    public static void behind(GuiGraphicsExtractor g, HudWindow window, int mx, int my, float delta) {
        var screen = window.backdrop();
        if (screen == null) return;
        if (screen.width != g.guiWidth() || screen.height != g.guiHeight()) screen.resize(g.guiWidth(), g.guiHeight());
        boolean covered = window.covers(mx, my);
        UiPanelSlide.render(screen, g, () -> screen.extractRenderState(g, covered ? -1 : mx, covered ? -1 : my, delta));
        g.nextStratum();
    }
    public static boolean text() {
        var screen = Minecraft.getInstance().gui.screen();
        return drawing || (screen == null ? ClientCampaignHud.visible() : own(screen));
    }
    public static boolean outlined() { return drawing; }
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
    public static void register(String id, boolean loading, HudArea area, HudLayer content) {
        LAYERS.add(new Layer(id, loading, area, content));
        var key = Identifier.parse(id);
        HudElementRegistry.attachElementAfter(last, key, (g, delta) -> {
            if (!world()) return;
            var client = Minecraft.getInstance();
            boolean free = client.gui.screen() == null;
            int mx = free ? g.guiWidth() / 2 : (int)client.mouseHandler.getScaledXPos(client.getWindow());
            int my = free ? g.guiHeight() / 2 : (int)client.mouseHandler.getScaledYPos(client.getWindow());
            boolean reached = reaches(id, mx, my);
            int fade = UiWindowFade.millis(id);
            draw(() -> {
                Runnable window = () -> content.draw(g, reached ? mx : -1, reached ? my : -1);
                if (fade > 0) UiWindowFade.draw(id, fade, g, window); else window.run();
            });
        });
        last = key;
    }
    private static void loading(GuiGraphicsExtractor g, float delta) {
        var client = Minecraft.getInstance();
        if (!ClientCampaignHud.visible() || client.level == null) return;
        var screen = DialogCoordinator.over(MapModeHud.returning());
        g.nextStratum();
        draw(() -> {
            if (world() && !client.gui.hud.isHidden()) for (var layer : LAYERS) if (layer.loading()) layer.content().draw(g, -1, -1);
            if (screen != null) UiPanelSlide.render(screen, g, () -> screen.extractRenderState(g, -1, -1, delta));
        });
    }
}
