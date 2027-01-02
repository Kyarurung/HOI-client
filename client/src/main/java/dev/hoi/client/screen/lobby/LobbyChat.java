package dev.hoi.client.screen.lobby;

import dev.hoi.client.ui.UiMenuStyle.Frame;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringUtil;
import org.apache.commons.lang3.StringUtils;

final class LobbyChat {
    private static final int LENGTH = 256, LINE = 18, LOG_X = 20, LOG_Y = 12, LOG_WIDTH = 408, BAR_X = 430, EDIT = 43;
    private static final UiNativeFont FACE = UiNativeFont.VCR02_16;
    private final List<FormattedCharSequence> lines = new ArrayList<>();
    private EditBox box;
    private int wrapped, behind;
    private float wrap;
    private boolean dragging;
    EditBox box() { return box; }
    boolean typing() { return box != null && box.isFocused(); }
    EditBox place(Frame frame, double height) {
        if (box == null) {
            box = new EditBox(FACE.font(), 0, 0, 1, 10, Component.literal("대화"));
            box.setBordered(false);
            box.setMaxLength(LENGTH);
        }
        box.setPosition(frame.ix(19), Math.round(UiText.middleY(frame.y(height - EDIT + 16), 1)));
        box.setWidth(frame.len(400));
        return box;
    }
    private int rows(double height) { return Math.max(1, (int)((height - LOG_Y - EDIT) / LINE)); }
    private void arrange(Frame frame) {
        int total = LobbySession.received(), fresh = total - wrapped;
        float width = frame.size(LOG_WIDTH);
        if (wrap != width || fresh < 0) { lines.clear(); wrap = width; fresh = LobbySession.MESSAGES; }
        var messages = LobbySession.messages();
        for (var message : messages.subList(Math.max(0, messages.size() - fresh), messages.size())) {
            var split = FACE.font().split(message, (int)width);
            lines.addAll(split);
            if (behind > 0) behind += split.size();
        }
        int limit = LobbySession.MESSAGES * 4;
        if (lines.size() > limit) lines.subList(0, lines.size() - limit).clear();
        wrapped = total;
    }
    void draw(GuiGraphicsExtractor g, Frame frame, double height, int mx, int my, float delta) {
        frame.tile(g, "commander/commands/tiled_window_1b_border/frame_0", 0, 0, LobbyRoster.CHAT_WIDTH, (int)Math.ceil(height), 64, UiMenuStyle.TILE);
        arrange(frame);
        int rows = rows(height);
        behind = Math.clamp(behind, 0, Math.max(0, lines.size() - rows));
        int first = Math.max(0, lines.size() - rows - behind), last = Math.min(lines.size(), first + rows);
        g.enableScissor(frame.ix(LOG_X) - 1, frame.iy(LOG_Y), frame.ix(LOG_X + LOG_WIDTH), frame.iy(height - EDIT));
        for (int i = first; i < last; i++) UiText.text(g, FACE.font(), lines.get(i), frame.x(LOG_X), FACE.cursor(frame.y(LOG_Y + (i - first) * LINE)), UiMenuStyle.TEXT, false);
        g.disableScissor();
        bar(frame, height).draw(g, first);
        frame.tile(g, "lobby/chat_edit", 13, height - EDIT, 414, 32, 8, 26);
        box.extractRenderState(g, mx, my, delta);
    }
    private UiScrollBar bar(Frame frame, double height) { return new UiScrollBar(frame.ix(BAR_X), frame.iy(LOG_Y), frame.iy(height - EDIT), rows(height), lines.size()); }
    void scroll(double notches) { behind = Math.max(0, behind + (int)Math.round(notches * 2)); }
    boolean press(Frame frame, double height, double x, double y) {
        var bar = bar(frame, height);
        if (!bar.contains(x, y)) return false;
        if (bar.arrow(y)) behind = bar.maximum() - bar.step(y, bar.maximum() - behind, 2);
        else { dragging = true; drag(frame, height, y); }
        return true;
    }
    boolean drag(Frame frame, double height, double y) {
        if (!dragging) return false;
        var bar = bar(frame, height);
        behind = bar.maximum() - bar.offset(y);
        return true;
    }
    void release() { dragging = false; }
    void send(Minecraft client) {
        String text = StringUtil.trimChatMessage(StringUtils.normalizeSpace(box.getValue().trim()));
        box.setValue("");
        behind = 0;
        if (text.isEmpty() || client.player == null) return;
        client.gui.hud.getChat().addRecentChat(text);
        if (text.startsWith("/")) client.player.connection.sendCommand(text.substring(1));
        else client.player.connection.sendChat(text);
    }
}
