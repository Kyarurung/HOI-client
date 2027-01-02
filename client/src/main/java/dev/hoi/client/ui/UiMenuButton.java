package dev.hoi.client.ui;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.screen.decision.DecisionText;
import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class UiMenuButton extends Button {
    private String caption;
    private String background;
    private String sound = "ui.click";
    private boolean wrapLabel;
    private boolean sourceColors;
    private boolean captionedByScreen;
    private boolean centeredOnArt;
    private UiNativeFont face = UiNativeFont.VCR02_14;
    private float middle = .5f;
    public UiMenuButton face(UiNativeFont value) { face = value; return this; }
    public UiMenuButton middle(float value) { middle = value; return this; }
    public UiMenuButton captionedByScreen() { captionedByScreen = true; return caption(""); }
    public UiMenuButton centeredOnArt() { centeredOnArt = true; return this; }
    public UiMenuButton sourceColors() { sourceColors = true; return this; }
    public UiMenuButton wrapLabel() { wrapLabel = true; return this; }
    public static int labelHeight(Font font, String label, int width) {
        int lines = Tooltips.split(font, Component.literal(label), Math.max(1, width - 6)).size();
        return (int)Math.ceil(lines * UiNativeFont.line(font)) + (lines > 1 ? 6 : 2);
    }
    public static int labelWidth(Font font, String label) { return (int)Math.ceil(UiText.width(font, Component.literal(label))); }
    public UiMenuButton sound(String value) { sound = value; return this; }
    public UiMenuButton caption(String value) { caption = value; if (isClose(value)) closes(); return this; }
    public UiMenuButton closes() { setTooltip(Tooltips.create(Component.literal(UiCommandLabels.text("CLOSE", "닫기")))); return this; }
    private static boolean isClose(String value) { return value.equals("×") || value.equals("x") || value.equals("X"); }
    public UiMenuButton background(String value) { background = value; return this; }
    private String glow;
    public UiMenuButton glow(String path) { glow = path; return this; }
    private float[] art;
    public UiMenuButton art(float x, float y, float w, float h) { art = new float[]{x, y, w, h}; return this; }
    public UiMenuButton(String label, int x, int y, int w, int h, Runnable action) {
        super(x, y, w, h, Component.literal(label), b -> action.run(), DEFAULT_NARRATION);
        if (isClose(label)) closes();
    }
    @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage() { return wrapDefaultNarrationMessage(Component.literal(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.plain(dev.hoi.client.ui.tooltip.TooltipText.uncolored(getMessage().getString())))); }
    @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play(isClose(caption == null ? getMessage().getString() : caption) ? "ui.close" : sound); }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        String displayed = caption == null ? getMessage().getString() : caption;
        boolean gray = !active && (captionedByScreen || !displayed.isEmpty()) && background != null && !background.equals("none") && !background.equals("agency/ui/category");
        if (!"none".equals(background) && !paint(g, x, y, w, h, !gray)) UiAssets.missingButton(g, getMessage().getString(), background, x, y, w, h);
        int color = UiMenuStyle.BUTTON;
        var font = face.font();
        var captionText = Tooltips.officerText(sourceColors ? DecisionText.exactColors(displayed) : displayed);
        float pitch = face.line(), width = UiText.width(font, captionText);
        var lines = width > w - 6 && (wrapLabel || h >= 24) || centeredOnArt ? Tooltips.split(font, captionText, Math.max(1, w - 6)) : java.util.List.of(captionText.getVisualOrderText());
        if (lines.size() * pitch > h) lines = java.util.List.of(captionText.getVisualOrderText());
        float top = UiText.middleY((centeredOnArt ? UiAssets.visibleCenter(background, art[1], art[3]) : y + h * middle) - (lines.size() - 1) * pitch / 2, 1);
        for (int i = 0; i < lines.size(); i++) UiText.marquee(g, font, lines.get(i), centeredOnArt ? art[0] + 3 : x + 3, top + i * pitch, centeredOnArt ? art[2] - 6 : w - 6, 1, color, false, 0);
        if (glow != null) UiGlow.draw(g, glow, glow, x, y, w, h);
    }
    private boolean paint(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean colored) {
        if (background == null || UiAssets.imageSize(background)[0] <= 0) return false;
        if (art != null) return UiAssets.drawExact(g, background, art[0], art[1], art[2], art[3], colored);
        if ("events/frame/spacebar".equals(background)) UiAssets.nineSlice(g, background, x, y, w, h, 16, h / 35.0, colored);
        else if (wrapLabel && "events/leader/choice".equals(background) && h > UiAssets.imageHeight(background, w)) UiAssets.nineSlice(g, background, x, y, w, h, 4, w / 352.0, colored);
        else if (background.startsWith("agency/ui/tab")) UiAssets.nineSlice(g, background, x, y, w, h, 20, .5, colored);
        else return UiAssets.button(g, background, x, y, w, h, colored);
        return true;
    }
}
