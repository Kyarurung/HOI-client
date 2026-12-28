package dev.hoi.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioKoreanMusic;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class ScreenKoreanMusicTest {
    private ScreenKoreanMusicTest() {}
    public static void run(ClientGameTestContext context) {
        double volume = context.computeOnClient(client -> AudioKoreanMusic.volume());
        for (int width : List.of(2560, 1920, 1280)) {
            context.getInput().resizeWindow(width, width * 9 / 16);
            context.runOnClient(client -> { client.options.guiScale().set(2); AudioKoreanMusic.play(0); AudioKoreanMusic.toggleStation(); });
            context.setScreen(() -> new ScreenKoreanMusic(null));
            hover(context, 5, 5, 3);
            context.takeScreenshot("hoi-music-off-" + width + "-gui2");
            int left = width / 4 - ScreenKoreanMusic.WIDTH / 4, top = width * 9 / 64 - ScreenKoreanMusic.HEIGHT / 4;
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                var station = widget(screen, ScreenKoreanMusic.STATION);
                check(rows(screen).isEmpty(), "No track is listed while the station is off");
                for (String name : List.of("이전", "재생", "다음")) check(!widget(screen, name).active, "Without a station the player buttons must not take clicks: " + name);
                check(station.getX() == left + 5 && station.getY() == top + 63 && station.getWidth() == 76 && station.getHeight() == 60, "The station must keep its original 10,126 place: " + station.getX() + "," + station.getY());
                click(screen, station, InputConstants.MOUSE_BUTTON_RIGHT);
                check(!AudioKoreanMusic.stationEnabled(), "A right click must not switch the station on");
                click(screen, station, InputConstants.MOUSE_BUTTON_LEFT);
                check(AudioKoreanMusic.stationEnabled(), "A left click must switch the station on");
            });
            context.waitTicks(45);
            context.takeScreenshot("hoi-music-on-" + width + "-gui2");
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                double elapsed = AudioKoreanMusic.PLAYBACK.elapsed();
                check(elapsed > 0 && elapsed < 30, "The played time must follow the running stream: " + elapsed);
                check(widget(screen, "일시정지").active, "A running playlist offers the pause button");
                for (var row : rows(screen)) check(row.getY() >= top + 65 && row.getBottom() <= top + 294, "Tracks must stay inside the list: " + row.getMessage().getString());
                click(screen, left + 200, top + 65 + 15 * 2 + 7, InputConstants.MOUSE_BUTTON_LEFT);
                check(AudioKoreanMusic.PLAYBACK.selected() == 0, "Only the play button of a row starts its track");
            });
            hover(context, left + 200, top + 65 + 15 * 2 + 7, 3);
            context.takeScreenshot("hoi-music-track-tooltip-" + width + "-gui2");
            hover(context, left + 107, top + 65 + 15 * 2 + 7, 3);
            context.takeScreenshot("hoi-music-track-play-" + width + "-gui2");
            var play = context.computeOnClient(client -> { var button = widget(client.gui.screen(), "일시정지"); return new int[]{button.getX() + 17, button.getY() + 10}; });
            hover(context, play[0], play[1], 32);
            context.takeScreenshot("hoi-music-current-tooltip-" + width + "-gui2");
            hover(context, left + 40, top + 90, 3);
            context.takeScreenshot("hoi-music-station-tooltip-" + width + "-gui2");
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                var tracks = AudioKoreanMusic.PLAYBACK.tracks();
                click(screen, left + 107, top + 65 + 15 * 2 + 7, InputConstants.MOUSE_BUTTON_RIGHT);
                check(AudioKoreanMusic.PLAYBACK.selected() == 0, "A right click must not start a track");
                click(screen, left + 107, top + 65 + 15 * 2 + 7, InputConstants.MOUSE_BUTTON_LEFT);
                check(AudioKoreanMusic.PLAYBACK.selected() == 2, "The play button of the third row starts the third track");
                click(screen, widget(screen, "다음"), InputConstants.MOUSE_BUTTON_LEFT);
                check(AudioKoreanMusic.PLAYBACK.selected() == 3, "Next moves one track on");
                for (int i = 0; i < 4; i++) click(screen, widget(screen, "이전"), InputConstants.MOUSE_BUTTON_LEFT);
                check(AudioKoreanMusic.PLAYBACK.selected() == tracks.size() - 1, "Previous goes from the first track to the last");
                screen.mouseScrolled(left + 200, top + 200, 0, -1);
                check(rows(screen).getFirst().getMessage().getString().equals(tracks.get(3).title()), "One wheel step moves three tracks");
                for (int i = 0; i < tracks.size(); i++) screen.mouseScrolled(left + 200, top + 200, 0, -1);
                check(rows(screen).getLast().getMessage().getString().equals(tracks.getLast().title()) && rows(screen).getLast().getBottom() == top + 294, "The list must scroll to its last track");
            });
            hover(context, 5, 5, 3);
            context.takeScreenshot("hoi-music-end-" + width + "-gui2");
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                var tracks = AudioKoreanMusic.PLAYBACK.tracks();
                double bar = left + 382;
                screen.mouseClicked(event(bar, top + 150, InputConstants.MOUSE_BUTTON_LEFT), false);
                screen.mouseDragged(event(bar, top - 50, InputConstants.MOUSE_BUTTON_LEFT), 0, -200);
                screen.mouseReleased(event(bar, top - 50, InputConstants.MOUSE_BUTTON_LEFT));
                check(rows(screen).getFirst().getMessage().getString().equals(tracks.getFirst().title()), "Dragging the scroll bar up returns to the first track");
                click(screen, bar, top + 290, InputConstants.MOUSE_BUTTON_LEFT);
                check(rows(screen).getFirst().getMessage().getString().equals(tracks.get(1).title()), "The arrow of the scroll bar moves one track");
                var slider = widget(screen, "음량 조절");
                click(screen, slider.getX() + 4 + (slider.getWidth() - 8) / 4.0, slider.getY() + 5, InputConstants.MOUSE_BUTTON_LEFT);
                check(Math.abs(AudioKoreanMusic.volume() - .25) < .02, "The volume follows the pressed place: " + AudioKoreanMusic.volume());
                click(screen, widget(screen, "일시정지"), InputConstants.MOUSE_BUTTON_LEFT);
                check(AudioKoreanMusic.PLAYBACK.paused(), "The pause button pauses the playlist");
            });
            hover(context, 5, 5, 3);
            context.takeScreenshot("hoi-music-paused-" + width + "-gui2");
            context.runOnClient(client -> {
                var screen = client.gui.screen();
                click(screen, widget(screen, "재생"), InputConstants.MOUSE_BUTTON_LEFT);
                check(!AudioKoreanMusic.PLAYBACK.paused(), "The play button goes on with the paused track");
                click(screen, widget(screen, ScreenKoreanMusic.STATION), InputConstants.MOUSE_BUTTON_LEFT);
                check(!AudioKoreanMusic.stationEnabled() && !AudioKoreanMusic.PLAYBACK.requested(), "A second click on the station switches it and its music off");
                screen.tick();
                check(rows(screen).isEmpty(), "Switching the station off empties the list");
                AudioKoreanMusic.volume(volume);
                screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
                check(client.gui.screen() == null, "Escape closes the music window");
            });
        }
    }
    private static void hover(ClientGameTestContext context, int x, int y, int ticks) {
        context.getInput().setCursorPos(x * 2, y * 2);
        context.waitTicks(ticks);
    }
    private static List<Button> rows(Screen screen) {
        var titles = AudioKoreanMusic.PLAYBACK.tracks().stream().map(track -> track.title()).toList();
        return screen.children().stream().filter(child -> child instanceof Button button && titles.contains(button.getMessage().getString())).map(Button.class::cast).toList();
    }
    private static AbstractWidget widget(Screen screen, String name) {
        return screen.children().stream().filter(child -> child instanceof AbstractWidget widget && widget.getMessage().getString().equals(name)).map(AbstractWidget.class::cast).findFirst()
                .orElseThrow(() -> new AssertionError("Missing music control " + name));
    }
    private static MouseButtonEvent event(double x, double y, int button) { return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0)); }
    private static void click(Screen screen, AbstractWidget widget, int button) { click(screen, widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0, button); }
    private static void click(Screen screen, double x, double y, int button) {
        screen.mouseClicked(event(x, y, button), false);
        screen.mouseReleased(event(x, y, button));
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
