package dev.hoi.client.ui;

import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

public final class UiImageButton extends UiPanelButton {
    private final String image, caption;
    private final float artX, artY;
    private final int[] size;
    private boolean offered = true;
    public UiImageButton(String label, String caption, String image, float x, float y, Runnable action) {
        int[] size = UiAssets.imageSize(image);
        int boxX = (int)Math.floor(x + 1), boxY = (int)Math.floor(y + 1);
        super(label, boxX, boxY, (int)Math.ceil(x + size[0] / 2f - 1) - boxX, (int)Math.ceil(y + size[1] / 2f - 1) - boxY, action);
        this.image = image; this.caption = caption; this.size = size; artX = x; artY = y;
    }
    public static UiImageButton sort(String label, String caption, String image, float x, float y, boolean sorted, boolean descending, Runnable action) {
        var button = new UiImageButton(label, caption, image + "/frame_" + (sorted ? descending ? 1 : 2 : 0), x, y, action);
        button.sound("ui.scroll");
        return button;
    }
    public static <T extends AbstractWidget> T clip(T widget, int from, int to) {
        int start = Math.clamp(widget.getY(), from, to), end = Math.clamp(widget.getY() + widget.getHeight(), from, to);
        widget.setY(start); widget.setHeight(end - start);
        return widget;
    }
    public UiImageButton offered(boolean value) { offered = value; return this; }
    public String image() { return image; }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.pose().pushMatrix();
        g.pose().translate(artX, artY);
        g.pose().scale(.5f);
        if (offered) UiAssets.draw(g, image, 0, 0, size[0], size[1]); else UiAssets.drawGrayscale(g, image, 0, 0, size[0], size[1]);
        g.pose().popMatrix();
        if (caption.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        float scale = UiText.scale(font);
        UiText.marquee(g, font, Tooltips.officerText(caption), artX + 2, UiText.middleY(UiAssets.visibleCenter(image, artY, size[1] / 2f), scale), size[0] / 2f - 4, scale, offered ? 0xFFFFFFFF : UiMenuStyle.MUTED, false, 0);
    }
}
