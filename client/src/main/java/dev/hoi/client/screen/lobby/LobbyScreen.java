package dev.hoi.client.screen.lobby;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.commander.CommanderPlanDraft;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle.Frame;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiUnits;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.lobby.LobbyPayloads.Order;
import dev.hoi.protocol.lobby.LobbyPayloads.Request;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class LobbyScreen extends Screen implements InputSidebarMovement.InputMovementScreen {
    static final int BAR = 128, TOP_SHOWN = -30, TOP_TRAVEL = 50, BOTTOM_SHOWN = 100, SLIDE = 1000, EDGE = 70, READY_WIDTH = 241, READY_HEIGHT = 60, READY_TEXT = 166;
    public static Consumer<DialogPayloads.MapClick> clickObserver;
    private final LobbyRoster roster = new LobbyRoster();
    private final LobbyCountry details = new LobbyCountry();
    private final long opened = Util.getMillis();
    private UiMenuButton ready, lobby, country;
    private float scale = .5f;
    private boolean listed = true;
    private String draft;
    private int read;
    public LobbyScreen() { super(Minecraft.getInstance(), UiNativeFont.VCR02_14.font(), Component.literal("멀티플레이어 대기실")); }
    static double remaining(long elapsed) {
        double left = 1 - Math.clamp(elapsed / (double)SLIDE, 0, 1);
        return left * left;
    }
    float chatLift() { return BOTTOM_SHOWN * scale - 38; }
    LobbyRoster roster() { return roster; }
    public boolean listed() { return listed; }
    private double span() { return width / scale * 1.02; }
    private Frame top() { return new Frame(0, TOP_SHOWN * scale, scale); }
    private Frame bottom() { return new Frame(0, height - BOTTOM_SHOWN * scale, scale); }
    private Frame stats() { return new Frame(20 * scale, height - 90 * scale, scale); }
    void refresh() {
        if (width <= 0) return;
        boolean typing = roster.chat.typing();
        rebuildWidgets();
        if (typing && listed) setFocused(roster.chat.box());
    }
    @Override protected void init() {
        scale = new UiUnits(width, height).scale() * .5f;
        details.update(LobbySession.country());
        roster.layout(width, height, scale, () -> list(false));
        if (listed) roster.widgets().forEach(this::addRenderableWidget);
        var self = LobbySession.self();
        boolean host = self != null && self.host(), prepared = self != null && self.ready() && !host, chosen = self != null && !self.country().isEmpty();
        var bottom = bottom();
        float x = bottom.x(span() - 300), y = bottom.y(BAR - 100), w = bottom.size(READY_WIDTH), h = bottom.size(READY_HEIGHT);
        ready = new UiMenuButton(host ? "시작" : prepared ? "준비 완료!" : "준비되셨습니까?", Math.round(x), Math.round(y), Math.round(w), Math.round(h), this::press)
                .background(prepared ? "none" : "raids/gfx_play_button/frame_0").art(x, y, w, h).face(UiNativeFont.VCR02_26).sound("");
        if (!host && !prepared) ready.captionedByScreen();
        ready.active = host ? LobbySession.state().startable() : chosen;
        addRenderableWidget(ready);
        var stats = stats();
        lobby = new UiMenuButton("대기실", stats.ix(0), stats.iy(0), stats.len(364), stats.len(74), () -> list(!listed)).caption("").background("none");
        addRenderableWidget(lobby);
        var top = top();
        country = new UiMenuButton("국가 상세 정보", top.ix(span() - 97), top.iy(45), top.len(41), top.len(57), details::toggle).caption("").background("none").sound("");
        country.visible = LobbySession.country() != null;
        addRenderableWidget(country);
    }
    private void press() {
        var self = LobbySession.self();
        if (self != null) LobbySession.send(new Request(self.host() ? Order.START : self.ready() ? Order.UNREADY : Order.READY));
    }
    private void list(boolean show) {
        listed = show;
        read = LobbySession.received();
        refresh();
    }
    private void write(String text) {
        if (!listed) list(true);
        draft = text;
    }
    @Override public void tick() {
        if (draft == null) return;
        if (!draft.isEmpty()) roster.chat.box().setValue(draft);
        setFocused(roster.chat.box());
        draft = null;
    }
    private boolean panel(double x, double y) {
        return listed && roster.covers(x, y) || y < (BAR + TOP_SHOWN) * scale || y >= height - BOTTOM_SHOWN * scale || details.covers(x, y, width, scale);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        boolean covered = listed && roster.covers(mouseX, mouseY);
        int mx = covered ? -1 : mouseX, my = covered ? -1 : mouseY;
        double rest = remaining(Util.getMillis() - opened);
        boolean beneath = my < (BAR + TOP_SHOWN) * scale;
        details.draw(g, width, scale, beneath ? -1 : mx, beneath ? -1 : my);
        shifted(g, -TOP_TRAVEL * rest * scale, () -> drawTop(g, mx, my, delta));
        shifted(g, BOTTOM_SHOWN * rest * scale, () -> drawBottom(g, mx, my, delta));
        drawStats(g);
        if (listed) {
            g.nextStratum();
            roster.draw(g, mouseX, mouseY, delta);
        }
        details.tooltip(g, mx, my, width, height);
    }
    private static void shifted(GuiGraphicsExtractor g, double offset, Runnable content) {
        g.pose().pushMatrix();
        g.pose().translate(0, (float)offset);
        content.run();
        g.pose().popMatrix();
    }
    private void drawTop(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var frame = top();
        double right = span();
        frame.tile(g, "lobby/upper_bar", -10, 0, (int)Math.ceil(right), BAR, EDGE, 0);
        String chosen = LobbySession.chosen();
        var view = LobbySession.country();
        if (!chosen.isEmpty()) CountryFlags.draw(g, "country/" + chosen.toLowerCase(java.util.Locale.ROOT) + "/flag", "medium", frame.x(right - 489), frame.y(42.5), frame.size(82), frame.size(52));
        frame.art(g, "lobby/nation_bg", right - 380, 46);
        String name = chosen.isEmpty() ? "선택된 국가 없음" : CountryDisplays.name(chosen, view == null ? chosen : view.countryName());
        UiNativeFont.VCR02_16.draw(g, Component.literal(name), frame.x(right - 365), frame.y(73.5), frame.size(240), UiMenuStyle.TEXT, 0);
        if (country.visible) frame.art(g, "lobby/details_button/frame_" + (details.open() ? 1 : 0), right - 97, 45);
        country.extractRenderState(g, mx, my, delta);
    }
    private void drawBottom(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var frame = bottom();
        double right = span();
        frame.tile(g, "lobby/lower_bar", -10, 0, (int)Math.ceil(right), BAR, EDGE, 0);
        var self = LobbySession.self();
        boolean host = self != null && self.host(), prepared = self != null && self.ready() && !host;
        if (prepared) LobbyReadyGlow.draw(g, Util.getMillis() - opened, frame.x(right - 300), frame.y(BAR - 100), frame.size(READY_WIDTH), frame.size(READY_HEIGHT));
        ready.extractRenderState(g, mx, my, delta);
        if (!host && !prepared) UiNativeFont.VCR02_26.draw(g, ready.getMessage(), frame.x(right - 281), frame.y(BAR - 100 + READY_HEIGHT / 2.0), frame.size(READY_TEXT), UiMenuStyle.BUTTON, 0);
        if (!host) frame.art(g, "lobby/checkbox/frame_" + (prepared ? 1 : 0), right - 112, BAR - 85);
    }
    private void drawStats(GuiGraphicsExtractor g) {
        var frame = stats();
        frame.art(g, "lobby/stats_window", 0, 0);
        UiMenuStyle.source(g, UiNativeFont.VCR02_24, frame, Component.literal("대기실"), 154, 12, 200, -1, UiMenuStyle.TEXT);
        frame.art(g, "lobby/players_bg", 82, 30);
        frame.art(g, "diplomacy/players_icon", 85, 32);
        UiMenuStyle.number(g, UiNativeFont.VCR02_10.font(), frame, Component.literal(Integer.toString(LobbySession.state().members().size())), 112, 42, UiMenuStyle.TEXT);
        frame.art(g, "lobby/messages_bg", 226, 30);
        frame.art(g, "lobby/messages_icon", 260, 33);
        if (listed) read = LobbySession.received();
        UiMenuStyle.number(g, UiNativeFont.VCR02_18.font(), frame, Component.literal(Integer.toString(Math.min(99, LobbySession.received() - read))), 242, 42, UiMenuStyle.TEXT);
    }
    @Override public Optional<GuiEventListener> getChildAt(double x, double y) {
        var child = super.getChildAt(x, y);
        return listed && roster.covers(x, y) ? child.filter(found -> roster.widgets().contains(found)) : child;
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        boolean left = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        if (super.mouseClicked(event, twice)) {
            if (getFocused() != roster.chat.box()) clearFocus();
            return true;
        }
        clearFocus();
        if (panel(event.x(), event.y())) {
            if (left && listed && roster.covers(event.x(), event.y()) && roster.press(event.x(), event.y())) refresh();
            return true;
        }
        if (!left) return false;
        var ray = CommanderPlanDraft.ray(event.x(), event.y(), width, height);
        if (ray == null) return false;
        var click = new DialogPayloads.MapClick(ray.x(), ray.y(), ray.z(), 0);
        if (clickObserver != null) clickObserver.accept(click);
        else if (ClientPlayNetworking.canSend(DialogPayloads.MapClick.TYPE)) ClientPlayNetworking.send(click);
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (listed && roster.drag(event.x(), event.y())) refresh();
        return super.mouseDragged(event, dx, dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        roster.release();
        return super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (listed && roster.covers(x, y)) { if (roster.scroll(x, vertical)) refresh(); }
        else if (!panel(x, y)) LobbyCamera.scroll(minecraft, LobbySession.state(), vertical);
        else details.scroll(vertical);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        boolean enter = event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER;
        if (roster.chat.typing()) {
            if (enter) roster.chat.send(minecraft);
            if (enter || event.key() == InputConstants.KEY_ESCAPE) { clearFocus(); return true; }
            return super.keyPressed(event);
        }
        if (enter) { if (ready.active) press(); return true; }
        if (event.key() == InputConstants.KEY_ESCAPE) { minecraft.gui.setScreen(new PauseScreen(true)); return true; }
        if (minecraft.options.keyChat.matches(event)) { write(""); return true; }
        if (minecraft.options.keyCommand.matches(event)) { write("/"); return true; }
        return InputSidebarMovement.consumes(minecraft, event) || super.keyPressed(event);
    }
    @Override public boolean keyReleased(KeyEvent event) { return !roster.chat.typing() && InputSidebarMovement.consumes(minecraft, event) || super.keyReleased(event); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean allowsMovement() { return !roster.chat.typing() && draft == null; }
    @Override public boolean covers(double x, double y) { return panel(x, y); }
    @Override public void removed() {
        roster.release();
        InputSidebarMovement.release(minecraft);
    }
}
