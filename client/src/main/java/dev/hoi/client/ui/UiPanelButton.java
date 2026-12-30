package dev.hoi.client.ui;

import dev.hoi.client.audio.AudioUiSounds;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public abstract class UiPanelButton extends Button {
    private String clickSound = "ui.click";
    public void sound(String value) { clickSound = value; }
    public UiPanelButton(String label, int x, int y, int width, int height, Runnable action) {
        super(x, y, width, height, Component.literal(label), b -> action.run(), DEFAULT_NARRATION);
        if (label.equals("×") || label.equals("x") || label.equals("X")) setTooltip(dev.hoi.client.ui.tooltip.Tooltips.create(Component.literal("닫기")));
    }
    @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage() { return wrapDefaultNarrationMessage(Component.literal(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.plain(getMessage().getString()))); }
    @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play(getMessage().getString().equals("×") ? "ui.close" : clickSound); }
}
