package dev.hoi.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioKoreanMusic;
import dev.hoi.client.audio.AudioPlaylistPlayback.AudioTrack;
import dev.hoi.client.audio.AudioStoryMusic;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.ui.*;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.*;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class ScreenKoreanMusic extends Screen implements HudVisibility.HudWindow {
    static final String STATION = "\"아, 대한민국\"";
    static final int WIDTH = 780, HEIGHT = 600, PLATE = 184, ROWS = 198, ROWS_TOP = 131, ROWS_END = 587, ROW = 30, ROW_WIDTH = 557, BAR = 757;
    private static final int VOLUME = PLATE + 306, VOLUME_TOP = 93, VOLUME_WIDTH = 75, HANDLE = 16;
    private static final double ROW_CENTER = 12.5, NAME_CENTER = 24, TIME_CENTER = 46;
    private static final String PAPER = "decision/ui/list_frame";
    private final Screen parent;
    private UiMenuStyle.Frame frame;
    private int scroll;
    private boolean dragging;
    private List<AudioTrack> source, tracks;
    private boolean stationShown;
    private AbstractWidget play;
    public ScreenKoreanMusic(Screen parent) {
        super(net.minecraft.client.Minecraft.getInstance(), dev.hoi.client.ui.UiNativeFont.VCR02_14.font(), Component.literal("TFR Korea Plus 음악"));
        this.parent = parent instanceof DialogStack stack ? stack.backdrop() : parent;
    }
    @Override public Screen backdrop() { return parent; }
    @Override public boolean covers(double mx, double my) { return mx >= frame.x(0) && mx < frame.x(WIDTH) && my >= frame.y(0) && my < frame.y(HEIGHT); }
    @Override protected void init() {
        if (parent != null && (parent.width != width || parent.height != height)) parent.resize(width, height);
        float scale = Math.min(.5f, Math.min((width - 12) / (float)WIDTH, (height - 12) / (float)HEIGHT));
        frame = new UiMenuStyle.Frame((width - WIDTH * scale) / 2, (height - HEIGHT * scale) / 2, scale);
        source = AudioKoreanMusic.PLAYBACK.tracks();
        stationShown = AudioKoreanMusic.stationEnabled();
        tracks = stationShown ? source : List.of();
        scroll = Math.clamp(scroll, 0, bar().maximum());
        addRenderableWidget(UiMenuStyle.close("raids/gfx_closebutton_small/frame_0", frame.x(740), frame.y(10), frame.size(26), frame.size(26), this::onClose));
        var station = art(STATION, 10, 126, 152, 120, () -> stationShown ? "music/station_on" : "music/station", AudioKoreanMusic::toggleStation);
        station.sound("ui.decision.track");
        station.active = !source.isEmpty();
        station.setTooltip(Tooltips.createOfficer((stationShown ? "방송국 선택 해제: " : "방송국 선택: ") + "§H" + STATION + "§!"));
        control("이전", 220, 58, 39, 39, () -> "music/previous", () -> playStep(-1)).setTooltip(Tooltips.create(Component.literal("이전")));
        play = control(playLabel(), 263, 56, 69, 40, () -> pausing() ? "music/pause" : "music/play", AudioKoreanMusic::togglePause);
        control("다음", 336, 56, 39, 39, () -> "music/next", () -> playStep(1)).setTooltip(Tooltips.create(Component.literal("다음")));
        addRenderableWidget(new AbstractSliderButton(frame.ix(VOLUME), frame.iy(VOLUME_TOP), frame.len(VOLUME_WIDTH), frame.len(18), Component.literal("음량 조절"), AudioKoreanMusic.volume()) {
            { setTooltip(Tooltips.create(getMessage())); }
            @Override protected void updateMessage() {}
            @Override protected void applyValue() { AudioKoreanMusic.volume(value); }
            @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {}
            @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
                double handle = VOLUME + (VOLUME_WIDTH - HANDLE) * value;
                frame.art(g, "music/volume_bg", VOLUME, VOLUME_TOP + 3);
                g.enableScissor(getX(), getY(), frame.ix(handle + HANDLE / 2), getBottom());
                frame.art(g, "music/volume", VOLUME, VOLUME_TOP + 3);
                g.disableScissor();
                frame.art(g, "music/volume_handle", handle, VOLUME_TOP + 1);
            }
        });
        for (int i = 0; i < tracks.size(); i++) {
            int index = i, top = frame.iy(row(i));
            if (top + entry() <= frame.iy(ROWS_TOP) || top >= frame.iy(ROWS_END)) continue;
            addRenderableWidget(UiImageButton.clip(new UiPanelButton(tracks.get(i).title(), frame.ix(ROWS), top, frame.len(33), entry(), () -> AudioKoreanMusic.play(index)) {
                @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {}
            }, frame.iy(ROWS_TOP), frame.iy(ROWS_END)));
        }
    }
    private UiPanelButton art(String label, double px, double py, int pw, int ph, Supplier<String> image, Runnable action) {
        return addRenderableWidget(new UiPanelButton(label, frame.ix(px), frame.iy(py), frame.len(pw), frame.len(ph), action) {
            @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) { frame.art(g, image.get(), px, py, active); }
        });
    }
    private UiPanelButton control(String label, double px, double py, int pw, int ph, Supplier<String> image, Runnable action) {
        var button = art(label, PLATE + px, py, pw, ph, image, action);
        button.sound("ui.close");
        button.active = !tracks.isEmpty();
        return button;
    }
    private static boolean pausing() { return !AudioStoryMusic.active() && AudioKoreanMusic.PLAYBACK.requested() && !AudioKoreanMusic.PLAYBACK.paused(); }
    private static String playLabel() { return pausing() ? "일시정지" : "재생"; }
    private void playStep(int direction) { AudioKoreanMusic.play(Math.floorMod(AudioKoreanMusic.PLAYBACK.selected() + direction, tracks.size())); }
    private int entry() { return frame.len(ROW); }
    private double row(int index) { return (frame.iy(ROWS_TOP) - scroll - frame.y() + index * entry()) / frame.scale(); }
    private int rowAt(double mx, double my) {
        if (mx < frame.ix(ROWS) || mx >= frame.ix(ROWS + ROW_WIDTH) || my < frame.iy(ROWS_TOP) || my >= frame.iy(ROWS_END)) return -1;
        int index = (int)((my - frame.iy(ROWS_TOP) + scroll) / entry());
        return index < tracks.size() ? index : -1;
    }
    private UiScrollBar bar() {
        int top = frame.iy(ROWS_TOP), bottom = frame.iy(ROWS_END);
        return new UiScrollBar(frame.ix(BAR), top, bottom, bottom - top, tracks.size() * entry());
    }
    private static String time(double seconds) { return String.format(Locale.ROOT, "%02d:%02d", (long)seconds / 60, (long)seconds % 60); }
    @Override public void tick() { if (source != AudioKoreanMusic.PLAYBACK.tracks() || stationShown != AudioKoreanMusic.stationEnabled()) rebuildWidgets(); }
    private void scrollTo(int value) {
        int next = Math.clamp(value, 0, bar().maximum());
        if (next != scroll) { scroll = next; rebuildWidgets(); }
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        var bar = bar();
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !bar.contains(event.x(), event.y())) return super.mouseClicked(event, twice);
        if (bar.arrow(event.y())) scrollTo(bar.step(event.y(), scroll, entry()));
        else { dragging = true; scrollTo(bar.offset(event.y())); }
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        scrollTo(bar().offset(event.y()));
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }
    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (mx < frame.x(180) || mx >= frame.x(WIDTH) || my < frame.y(116) || my >= frame.y(HEIGHT)) return super.mouseScrolled(mx, my, horizontal, vertical);
        scrollTo(scroll - (int)Math.signum(vertical) * 3 * entry());
        return true;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        HudVisibility.behind(g, this, mx, my, delta);
        frame.tile(g, "commander/commands/tiled_bg/frame_0", 0, 0, WIDTH, HEIGHT, 64, UiMenuStyle.TILE);
        frame.tile(g, PAPER, -1, 2, 190, 122, 64, UiMenuStyle.TILE);
        frame.art(g, "music/logo", 51, 2);
        UiMenuStyle.text(g, UiNativeFont.VCR02_16.font(), frame, Component.literal("기지"), 51, 94.5, 74, 0, UiMenuStyle.TEXT);
        frame.art(g, "music/header", PLATE, 0);
        frame.art(g, "music/head", PLATE + 180, 0);
        frame.tile(g, PAPER, 180, 116, 600, 484, 64, UiMenuStyle.TILE);
        frame.tile(g, PAPER, 0, 116, 190, 484, 64, UiMenuStyle.TILE);
        var playback = AudioKoreanMusic.PLAYBACK;
        int hovered = rowAt(mx, my);
        if (!tracks.isEmpty()) {
            var track = tracks.get(playback.selected());
            UiMenuStyle.text(g, font, frame, Component.literal(track.title()), PLATE + 72, NAME_CENTER, 450, 0, UiMenuStyle.TEXT);
            clock(g, Math.min(playback.elapsed(), track.seconds()), PLATE + 280);
            clock(g, track.seconds(), PLATE + 347);
        }
        g.enableScissor(frame.ix(193), frame.iy(ROWS_TOP), frame.ix(BAR), frame.iy(ROWS_END));
        for (int i = 0; i < tracks.size(); i++) {
            double py = row(i);
            if (frame.iy(py) + entry() <= frame.iy(ROWS_TOP) || frame.iy(py) >= frame.iy(ROWS_END)) continue;
            frame.art(g, "music/row", ROWS - 10, py);
            if (i == playback.selected() && playback.requested()) frame.art(g, "music/selected", ROWS + 519, py + ROW_CENTER - 9.5);
            if (i == hovered) frame.art(g, "music/track/frame_0", ROWS, py - 4);
            UiMenuStyle.text(g, font, frame, Component.literal(tracks.get(i).title()), ROWS + 60, py + ROW_CENTER, 396, -1, UiMenuStyle.TEXT);
            UiMenuStyle.text(g, UiNativeFont.VCR02_16.font(), frame, Component.literal(time(tracks.get(i).seconds())), ROWS + 457, py + ROW_CENTER, 60, 1, UiMenuStyle.TEXT);
        }
        g.disableScissor();
        bar().draw(g, scroll);
        String label = playLabel();
        if (!play.getMessage().getString().equals(label)) play.setMessage(Component.literal(label));
        super.extractRenderState(g, mx, my, delta);
        if (Tooltips.contains(play, mx, my)) {
            if (!tracks.isEmpty() && playback.requested() && TooltipDelay.ready("music/play")) trackTooltip(g, label + "\n\n현재 재생 중인 트랙: ", tracks.get(playback.selected()), mx, my);
            else Tooltips.drawExact(g, label, mx, my);
        } else if (hovered >= 0) {
            if (mx < frame.ix(ROWS) + frame.len(33)) Tooltips.drawExact(g, "트랙 재생", mx, my);
            else trackTooltip(g, "[" + STATION + "] ", tracks.get(hovered), mx, my);
        }
    }
    private void clock(GuiGraphicsExtractor g, double seconds, double center) {
        var text = Component.literal(time(seconds));
        UiMenuStyle.number(g, font, frame, text, center - UiMenuStyle.numberWidth(font, frame, text) / 2, TIME_CENTER, UiMenuStyle.TEXT);
    }
    private void trackTooltip(GuiGraphicsExtractor g, String head, AudioTrack track, int mx, int my) {
        String name = head + "§Y" + track.title() + "§!", length = "§Y" + time(track.seconds()) + "§!";
        int[] size = track.cover().isEmpty() ? new int[2] : UiAssets.imageSize(track.cover());
        if (size[0] <= 0) { Tooltips.drawExact(g, name + " " + length, mx, my); return; }
        if (TooltipLayer.defer(g, () -> trackTooltip(g, head, track, mx, my))) return;
        var font = UiNativeFont.TOOLTIP.font();
        var lines = Tooltips.sourceLines(font, name, Tooltips.width(width) + 24);
        float line = UiNativeFont.TOOLTIP.line(), cover = size[1] / 2f;
        int textWidth = Math.max(Math.round(size[0] / 2f), lines.stream().mapToInt(font::width).max().orElse(0));
        int textHeight = (int)Math.ceil((lines.size() + 3) * line + cover);
        var at = Tooltips.position(width, height, mx, my, textWidth, textHeight);
        float py = at.y();
        g.nextStratum();
        Tooltips.frame(g, at.x(), at.y(), textWidth, textHeight);
        for (var text : lines) { UiText.text(g, font, text, at.x(), UiNativeFont.TOOLTIP.cursor(py), 0xFFE0E0E0, false); py += line; }
        UiAssets.drawExact(g, track.cover(), at.x(), py + line, size[0] / 2f, size[1] / 2f);
        UiText.text(g, font, Tooltips.officerText(length).getVisualOrderText(), at.x(), UiNativeFont.TOOLTIP.cursor(py + 2 * line + cover), 0xFFE0E0E0, false);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
}
