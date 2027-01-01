package dev.hoi.client.ui.hud;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.screen.ScreenKoreanMusic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class HudMusicButton extends Button {
    static final String TOGGLE = "music/toggle";
    private String song;
    public static int x(int width) { return Math.round(HudTimeControls.x(width, 88)); }
    static int y(int width) { return Math.round(HudTimeControls.y(width, 48)); }
    static int size(int width) { return Math.round(33 * HudTimeControls.unit(width)); }
    public HudMusicButton(int width) {
        super(x(width), y(width), size(width), size(width), Component.literal("플레이리스트 목록"), button -> {
            var client = Minecraft.getInstance();
            client.gui.setScreen(new ScreenKoreanMusic(client.gui.screen()));
        }, DEFAULT_NARRATION);
        refresh();
    }
    private void refresh() {
        var playback = dev.hoi.client.audio.AudioKoreanMusic.PLAYBACK;
        String next = playback.requested() && !playback.paused() ? dev.hoi.client.ui.UiCommandLabels.text("MUSIC_CUR_PLAYING", "").replace("$MUSIC|Y$", "§Y" + playback.tracks().get(playback.selected()).title() + "§!") : dev.hoi.client.ui.UiCommandLabels.text("MUSIC_NO_CUR_PLAYING", "");
        if (next.equals(song)) return;
        song = next;
        setTooltip(dev.hoi.client.ui.tooltip.Tooltips.create(Component.literal(next)));
    }
    @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play("ui.confirm"); }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (active && visible && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && isMouseOver(event.x(), event.y())) HudMenuBar.press(TOGGLE);
        return super.mouseClicked(event, doubleClick);
    }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        refresh();
        HudMenuBar.hover(TOGGLE, isHovered() && active, "ui.menu_over");
    }
}
