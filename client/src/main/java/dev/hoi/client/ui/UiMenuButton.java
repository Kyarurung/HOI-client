package dev.hoi.client.ui;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.screen.decision.DecisionText;
import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class UiMenuButton extends Button {
    private final String icon;
    private final boolean selected;
    private float textScale = 1;
    private String caption;
    private String background;
    private String sound = "ui.click";
    private boolean textShadow = true;
    private boolean wrapLabel;
    private boolean bold;
    private boolean sourceColors;
    private boolean captionedByScreen;
    private boolean centeredOnArt;
    private UiNativeFont nativeFont;
    private float nativeMiddle;
    public UiMenuButton nativeFont(UiNativeFont value) { return nativeFont(value, .5f); }
    public UiMenuButton nativeFont(UiNativeFont value, float middle) { nativeFont = value; nativeMiddle = middle; return this; }
    public UiMenuButton bold() { bold = true; return this; }
    public UiMenuButton captionedByScreen() { captionedByScreen = true; return caption(""); }
    public UiMenuButton centeredOnArt() { centeredOnArt = true; return this; }
    public UiMenuButton sourceColors() { sourceColors = true; return this; }
    public UiMenuButton wrapLabel() { wrapLabel = true; return this; }
    public static int labelHeight(Font font, String label, int width, float scale) { return labelHeight(font, label, width, scale, false); }
    public static int labelHeight(Font font, String label, int width, float scale, boolean bold) {
        float renderedScale = Math.max(UiText.scale(font), scale + 1f / font.lineHeight);
        int lines = Tooltips.split(font, bold ? Tooltips.officerText(label, true) : Component.literal(label), Math.max(1, (int)((width - 6) / renderedScale))).size();
        return (int)Math.ceil((lines * (font.lineHeight + 1) - 1) * renderedScale) + (lines > 1 ? 6 : 2);
    }
    public UiMenuButton textShadow(boolean value) { textShadow = value; return this; }
    public UiMenuButton sound(String value) { sound = value; return this; }
    public void textScale(float scale) { textScale = scale; }
    public UiMenuButton caption(String value) { caption = value; if (isClose(value)) setTooltip(dev.hoi.client.ui.tooltip.Tooltips.create(Component.literal("닫기"))); return this; }
    private static boolean isClose(String value) { return value.equals("×") || value.equals("x") || value.equals("X"); }
    public UiMenuButton background(String value) { background = value; return this; }
    private float[] art;
    public UiMenuButton art(float x, float y, float w, float h) { art = new float[]{x, y, w, h}; return this; }
    public UiMenuButton(String label, int x, int y, int w, int h, Runnable action) {
        this(label, null, false, x, y, w, h, action);
    }
    public UiMenuButton(String label, String icon, boolean selected, int x, int y, int w, int h, Runnable action) {
        super(x, y, w, h, Component.literal(label), b -> action.run(), DEFAULT_NARRATION);
        this.icon = icon; this.selected = selected;
        setTooltip(dev.hoi.client.ui.tooltip.Tooltips.create(Component.literal(isClose(label) ? "닫기" : label)));
    }
    @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage() { return wrapDefaultNarrationMessage(Component.literal(dev.hoi.client.ui.tooltip.TooltipKeywordIcons.plain(dev.hoi.client.ui.tooltip.TooltipText.uncolored(getMessage().getString())))); }
    @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play(isClose(caption == null ? getMessage().getString() : caption) ? "ui.close" : sound); }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        if (background == null && icon == null && isClose(caption == null ? getMessage().getString() : caption)) { UiAssets.draw(g, "menu/close", x, y, w, h); return; }
        String displayed = caption == null ? getMessage().getString() : caption;
        boolean gray = !active && icon == null && (captionedByScreen || !displayed.isEmpty()) && background != null && !background.equals("none") && !background.equals("agency/ui/category");
        if (art != null && background != null) UiAssets.drawExact(g, background, art[0], art[1], art[2], art[3], !gray);
        else if (wrapLabel && ("events/leader/choice".equals(background) || "events/frame/spacebar".equals(background)) && h > UiAssets.imageHeight(background, w)) UiAssets.nineSlice(g, background, x, y, w, h, 4, w / ("events/frame/spacebar".equals(background) ? 300.0 : 352.0), !gray);
        else if (background != null && background.startsWith("agency/ui/tab")) UiAssets.nineSlice(g, background, x, y, w, h, 20, .5, !gray);
        else if (!"none".equals(background) && (background == null || !UiAssets.button(g, background, x, y, w, h, !gray))) UiMenuStyle.control(g, x, y, w, h, selected, false);
        int color = UiMenuStyle.BUTTON;
        if (icon == null && UiMenuStyle.symbol(g, displayed, x, y, w, h, color)) return;
        var font = Minecraft.getInstance().font;
        if (icon != null) {
            if (icon.equals("events/leader/minimize")) { UiAssets.draw(g, icon, x, y, w, h); return; }
            if (!UiAssets.draw(g, icon, x + 5, y + 3, w - 10, h - 7))
                g.centeredText(font, "◇", x + w / 2, y + (h - 8) / 2, UiMenuStyle.ACCENT);
        } else {
            var captionText = Tooltips.officerText(sourceColors ? DecisionText.exactColors(displayed) : displayed,bold);
            if (nativeFont != null) {
                UiText.marquee(g, font, nativeFont.text(captionText).getVisualOrderText(), x + 3, UiText.middleY(y + h * nativeMiddle, 1), w - 6, 1, color, false, 0);
                return;
            }
            if (centeredOnArt) {
                var lines = Tooltips.split(font, captionText, Math.max(1, w - 6));
                int pitch = UiText.MIN_HEIGHT + 1;
                if (lines.size() * pitch <= h && lines.stream().allMatch(line -> font.width(line) <= w - 6)) {
                    double middle = UiAssets.visibleCenter(background, art[1], art[3]) - (lines.size() - 1) * pitch / 2.0;
                    for (int i = 0; i < lines.size(); i++) UiText.centeredInk(g, font, lines.get(i), art[0] + art[2] / 2, UiText.middleY(middle + i * pitch, 1), color, textShadow);
                    return;
                }
            }
            float scale = Math.max(UiText.scale(font), textScale + 1f / font.lineHeight);
            if (wrapLabel && font.width(captionText) * scale > w - 6) {
                var lines = Tooltips.split(font,captionText, Math.max(1, (int)((w - 6) / scale)));
                float height = (lines.size() * (font.lineHeight + 1) - 1) * scale;
                g.pose().pushMatrix(); g.pose().translate(x + w / 2f, y + (h - height) / 2); g.pose().scale(scale);
                for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), -font.width(lines.get(i)) / 2, i * (font.lineHeight + 1), color, textShadow);
                g.pose().popMatrix(); return;
            }
            if (font.width(captionText) * scale > w - 6 && h >= 24) {
                UiText.centered(g, font, captionText, x + 3, y + 1, w - 6, h - 2, color, textShadow); return;
            }
            UiText.marquee(g, font, net.minecraft.locale.Language.getInstance().getVisualOrder(captionText), x + 3, y + (h - font.lineHeight * scale) / 2f, w - 6, scale, color, textShadow, 0);
        }
    }
}
