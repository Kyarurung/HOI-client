package dev.hoi.client.ui.hud;

import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.protocol.map.MapModePayloads;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

public final class HudFrameChecks {
    public record Frame(long time, String screen, String dimension, boolean loading, boolean arrived, boolean button, Set<String> art, String panels) {
        public boolean vanilla() { return !loading && screen.equals("LevelLoadingScreen"); }
        public boolean has(List<String> prefixes) { return art.stream().anyMatch(name -> prefixes.stream().anyMatch(name::startsWith)); }
    }
    public static final String HOTBAR = "vanilla:hud/hotbar", ITEM = "vanilla:item";
    private static final String GUI = "hoi:textures/gui/";
    private static final List<String> SPRITES = List.of("hud/hotbar", "hud/hotbar_selection", "hud/heart/container", "hud/food_empty", "hud/armor_empty", "hud/air", "hud/experience_bar_background", "hud/locator_bar_background");
    private static final List<String> BUTTONS = List.of("widget/button", "widget/button_disabled", "widget/button_highlighted");
    private static final Map<Object, String> names = new IdentityHashMap<>();
    private static List<Frame> frames;
    static java.util.function.Consumer<GuiRenderState> observer;
    private HudFrameChecks() {}
    public static void server(boolean hoi) {
        ServerPlayNetworking.unregisterGlobalReceiver(MapModePayloads.Select.TYPE.id());
        if (hoi) ServerPlayNetworking.registerGlobalReceiver(MapModePayloads.Select.TYPE, (packet, context) -> {});
    }
    public static boolean loading(Minecraft client) { return LoadingScreen.shown() || client.gui.screen() instanceof LevelLoadingScreen; }
    public static Set<String> art(ClientGameTestContext game) {
        game.runOnClient(c -> start());
        game.waitTicks(2);
        return game.computeOnClient(c -> stop()).getLast().art();
    }
    public static List<String> vanilla(ClientGameTestContext game) { return art(game).stream().filter(name -> name.startsWith("vanilla:")).sorted().toList(); }
    public static void start() { frames = new ArrayList<>(); }
    public static List<Frame> stop() { var result = frames; frames = null; return result; }
    public static void frame(GuiRenderState state) {
        if (observer != null) observer.accept(state);
        if (frames == null) return;
        var client = Minecraft.getInstance();
        var atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.GUI);
        var art = new HashSet<String>();
        var button = new boolean[1];
        state.forEachElement(element -> {
            var view = element.textureSetup().texure0();
            if (view == null) return;
            String name = name(view);
            if (name.startsWith(GUI)) art.add(name.substring(GUI.length(), name.length() - 4));
            else if (name.equals(atlas.location().toString()) && element instanceof BlitRenderState blit)
                for (String path : SPRITES) {
                    var sprite = atlas.getSprite(Identifier.withDefaultNamespace(path));
                    if (blit.u0() == sprite.getU0() && blit.v0() == sprite.getV0()) art.add("vanilla:" + path);
                }
            if (name.equals(atlas.location().toString()) && element instanceof BlitRenderState blit)
                for (String path : BUTTONS) {
                    var sprite = atlas.getSprite(Identifier.withDefaultNamespace(path));
                    if (blit.u0() == sprite.getU0() && blit.v0() == sprite.getV0()) button[0] = true;
                }
        }, GuiRenderState.TraverseRange.ALL);
        int middle = client.getWindow().getGuiScaledWidth() / 2, bottom = client.getWindow().getGuiScaledHeight();
        state.forEachItem(item -> { var bounds = item.bounds(); if (bounds != null && bounds.top() >= bottom - 22 && bounds.left() >= middle - 91 && bounds.right() <= middle + 91) art.add(ITEM); });
        frames.add(new Frame(System.nanoTime(), client.gui.screen() == null ? "" : client.gui.screen().getClass().getSimpleName(),
                client.level == null ? "" : client.level.dimension().identifier().toString(), LoadingScreen.covers(), CommanderHud.arrived(), button[0], Set.copyOf(art), dev.hoi.client.ui.UiPanelSlideTest.places()));
    }
    static String name(Object view) {
        String name = names.get(view);
        if (name == null) { index(Minecraft.getInstance().getTextureManager()); name = names.computeIfAbsent(view, unknown -> ""); }
        return name;
    }
    @SuppressWarnings("unchecked")
    private static void index(TextureManager textures) {
        try {
            var field = TextureManager.class.getDeclaredField("byPath");
            field.setAccessible(true);
            ((Map<Identifier, AbstractTexture>) field.get(textures)).forEach((id, texture) -> {
                try { names.put(texture.getTextureView(), id.toString()); }
                catch (IllegalStateException unloaded) {}
            });
        } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
}
