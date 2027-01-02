package dev.hoi.client.screen.lobby;

import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiImageButton;
import dev.hoi.client.ui.UiMenuButton;
import dev.hoi.client.ui.UiMenuStyle.Frame;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.country.CountryFlags;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.lobby.LobbyPayloads.Member;
import dev.hoi.protocol.lobby.LobbyPayloads.Order;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;

final class LobbyRoster {
    static final int WIDTH = 902, HEADER = 65, LIST_WIDTH = 450, CHAT_WIDTH = 451, ROW = 80;
    private static final int ROW_WIDTH = 410, ROW_HEIGHT = 76, ROW_X = 18, LIST_X = 15, LIST_Y = 78, LIST_BOTTOM = 52, NOTCH = 40;
    final LobbyChat chat = new LobbyChat();
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private Frame frame = UiMenuStyle.SCREEN;
    private double tall, shiftX, shiftY, grabX, grabY;
    private int scroll;
    private boolean moving, dragging;
    private static List<Member> members() { return LobbySession.state().members(); }
    List<AbstractWidget> widgets() { return widgets; }
    int scrolled() { return scroll; }
    boolean covers(double x, double y) { return x >= frame.x(0) && x < frame.x(WIDTH) && y >= frame.y(0) && y < frame.y(tall); }
    void layout(float width, float height, float scale, Runnable close) {
        double screenWidth = width / scale, screenHeight = height / scale;
        tall = screenHeight / 2;
        shiftX = Math.clamp(shiftX, -99, screenWidth - WIDTH - 99);
        shiftY = Math.clamp(shiftY, -screenHeight / 4, screenHeight / 4);
        frame = new Frame((float)(99 + shiftX) * scale, (float)(screenHeight / 4 + shiftY) * scale, scale);
        scroll = Math.clamp(scroll, 0, bar().maximum());
        widgets.clear();
        widgets.add(UiMenuStyle.close("menu/close", frame.x(WIDTH - 50), frame.y(25), frame.size(32), frame.size(33), close));
        var members = members();
        for (int i = 0; i < members.size(); i++) if (members.get(i).removable()) {
            button(members.get(i), i, Order.KICK, 300, "추방", "플레이어 추방하기", " 님을 추방하시겠습니까?");
            button(members.get(i), i, Order.BAN, 330, "차단", "플레이어 차단하기", " 님을 차단하시겠습니까?");
        }
        widgets.add(chat.place(chat(), tall - HEADER - 40));
    }
    private void button(Member member, int index, Order order, int centre, String label, String title, String question) {
        String art = "lobby/" + order.name().toLowerCase(java.util.Locale.ROOT);
        int[] size = UiAssets.imageSize(art);
        float x = frame.x(ROW_X + centre - size[0] / 2.0), y = frame.y(row(index) + 34 - size[1] / 2.0);
        var button = new UiMenuButton(label, Math.round(x), Math.round(y), frame.len(size[0]), frame.len(size[1]),
                () -> CommanderConfirmation.ask(title, "§Y" + member.name() + "§!" + question, () -> LobbySession.send(order, member.id())));
        button.caption("").background(art).art(x, y, frame.size(size[0]), frame.size(size[1])).setTooltip(Tooltips.create(Component.literal(label)));
        UiImageButton.clip(button, frame.iy(LIST_Y), frame.iy(tall - LIST_BOTTOM));
        button.visible = button.getHeight() > 0;
        widgets.add(button);
    }
    private Frame chat() { return new Frame(frame.x(LIST_WIDTH), frame.y(HEADER), frame.scale()); }
    private double row(int index) { return LIST_Y + 4 + index * ROW - scroll; }
    private UiScrollBar bar() { return new UiScrollBar(frame.ix(430), frame.iy(LIST_Y), frame.iy(tall - LIST_BOTTOM), (int)(tall - LIST_Y - LIST_BOTTOM), members().size() * ROW + 4); }
    boolean scroll(double x, double notches) {
        if (x >= frame.x(LIST_WIDTH)) { chat.scroll(notches); return false; }
        return scrollTo(scroll - (int)Math.round(notches * NOTCH));
    }
    private boolean scrollTo(int value) {
        int next = Math.clamp(value, 0, bar().maximum());
        if (next == scroll) return false;
        scroll = next;
        return true;
    }
    boolean press(double x, double y) {
        var bar = bar();
        if (bar.contains(x, y)) {
            if (bar.arrow(y)) return scrollTo(bar.step(y, scroll, NOTCH));
            dragging = true;
            return scrollTo(bar.offset(y));
        }
        if (!chat.press(chat(), tall - HEADER - 40, x, y)) moving = y < frame.y(HEADER);
        grabX = x / frame.scale() - shiftX;
        grabY = y / frame.scale() - shiftY;
        return false;
    }
    boolean drag(double x, double y) {
        if (dragging) return scrollTo(bar().offset(y));
        if (chat.drag(chat(), tall - HEADER - 40, y) || !moving) return false;
        shiftX = x / frame.scale() - grabX;
        shiftY = y / frame.scale() - grabY;
        return true;
    }
    void release() {
        moving = dragging = false;
        chat.release();
    }
    void draw(GuiGraphicsExtractor g, int mx, int my, float delta) {
        frame.tile(g, "commander/commands/tiled_plain_bg/frame_0", 0, 0, WIDTH, (int)Math.ceil(tall), 64, UiMenuStyle.TILE);
        frame.art(g, "lobby/header", -2, 1);
        UiMenuStyle.source(g, UiNativeFont.HOI_36HEADER, frame, Component.literal("멀티플레이어 대기실"), 10, 14, 900, 0, UiMenuStyle.TEXT);
        frame.tile(g, "commander/commands/tiled_window_1b_border/frame_0", 0, HEADER, LIST_WIDTH, (int)Math.ceil(tall - HEADER - 40), 64, UiMenuStyle.TILE);
        g.enableScissor(frame.ix(LIST_X), frame.iy(LIST_Y), frame.ix(LIST_WIDTH - 2), frame.iy(tall - LIST_BOTTOM));
        var members = members();
        for (int i = Math.max(0, (scroll - 4) / ROW); i < members.size() && row(i) < tall - LIST_BOTTOM; i++) row(g, members.get(i), row(i), mx, my);
        for (var widget : widgets) if (widget != widgets.getFirst() && widget != chat.box()) widget.extractRenderState(g, mx, my, delta);
        g.disableScissor();
        bar().draw(g, scroll);
        chat.draw(g, chat(), tall - HEADER - 40, mx, my, delta);
        frame.art(g, "diplomacy/peace/text_bg", 14, tall - 37);
        UiMenuStyle.source(g, UiNativeFont.VCR02_10, frame, Component.literal("플레이어의 수: " + members.size()), 20, tall - 31, 180, -1, UiMenuStyle.TEXT);
        widgets.getFirst().extractRenderState(g, mx, my, delta);
    }
    private void row(GuiGraphicsExtractor g, Member member, double top, int mx, int my) {
        UiAssets.drawExact(g, "lobby/row", frame.x(ROW_X), frame.y(top), frame.size(ROW_WIDTH), frame.size(ROW_HEIGHT));
        g.enableScissor(frame.ix(ROW_X), frame.iy(top), frame.ix(ROW_X + 404), frame.iy(top + ROW_HEIGHT));
        scaled(g, "lobby/name_bg", ROW_X, top - 12, .71);
        g.disableScissor();
        scaled(g, "lobby/picture_bg", ROW_X + 37 - 63 * .57, top + 38 - 63 * .57, .57);
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(member.id());
        PlayerFaceExtractor.extractRenderState(g, info == null ? DefaultPlayerSkin.get(member.id()) : info.getSkin(), frame.ix(ROW_X + 9), frame.iy(top + 10), frame.len(56));
        UiMenuStyle.source(g, UiNativeFont.HOI_30HEADER, frame, Component.literal(member.name()), ROW_X + 87, top + 17, member.removable() ? 193 : 250, -1, UiMenuStyle.TEXT);
        double x = ROW_X + 370, y = top + 36;
        if (member.observer()) { scaled(g, "lobby/observer", x - 32 * .8, y - 32 * .8, .8); return; }
        if (!member.country().isEmpty()) CountryFlags.draw(g, "country/" + member.country().toLowerCase(java.util.Locale.ROOT) + "/flag", "small2", frame.x(x - 20.5), frame.y(y - 13), frame.size(41), frame.size(26));
        if (member.ready() || member.host()) frame.art(g, member.ready() ? "lobby/flag_ready" : "lobby/flag_host", x - 25.5, y - 18);
        if (mx >= frame.x(x - 26) && mx < frame.x(x + 26) && my >= frame.y(y - 18) && my < frame.y(y + 18) && my >= frame.iy(LIST_Y) && my < frame.iy(tall - LIST_BOTTOM))
            Tooltips.drawExact(g, "§H" + member.name() + (member.ready() ? "§! 님이 준비되었습니다" : "§! 님이 준비되지 않았습니다"), mx, my);
    }
    private void scaled(GuiGraphicsExtractor g, String path, double x, double y, double ratio) {
        int[] size = UiAssets.imageSize(path);
        UiAssets.drawExact(g, path, frame.x(x), frame.y(y), frame.size(size[0] * ratio), frame.size(size[1] * ratio));
    }
}
