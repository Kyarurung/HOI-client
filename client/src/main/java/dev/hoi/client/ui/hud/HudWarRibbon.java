package dev.hoi.client.ui.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

public final class HudWarRibbon {
    private static final FontDescription FONT = new FontDescription.Resource(Identifier.parse("hoi:tablist"));
    private static final Identifier IMAGE = Identifier.parse("hoi:textures/gui/tablist/war/top_2.png");
    private static final int FRAMES = 54, FPS = 12, PERIOD = 320, SLICE = 80, HEIGHT = 9, ASCENT = 8, BASELINE = 7;
    private static final int LEFTWARD = 1;
    private HudWarRibbon() {}
    static int slices(FormattedCharSequence line) {
        int[] count = {0};
        boolean ribbon = line.accept((index, style, code) -> {
            if (!FONT.equals(style.getFont())) return false;
            if (code >= 0xF460 && code <= 0xF46B) count[0]++;
            return code >= 0xF460 && code <= 0xF46B || code == 0xF510;
        });
        return ribbon ? count[0] : 0;
    }
    static int shift(long millis) {
        long frame = Math.floorMod(Math.floorDiv(millis * FPS, 1000L) * LEFTWARD, (long)FRAMES);
        return Math.round(frame * (float)PERIOD / FRAMES);
    }
    public static boolean draw(GuiGraphicsExtractor graphics, FormattedCharSequence line, int x, int y) {
        int slices = slices(line);
        if (slices == 0) return false;
        int shift = shift(Util.getMillis());
        for (int slice = 0; slice < slices; slice++)
            graphics.blit(RenderPipelines.GUI_TEXTURED, IMAGE, x + slice * SLICE, y + BASELINE - ASCENT, shift + slice % 2 * PERIOD / 2f, 0,
                    SLICE, HEIGHT, PERIOD / 2, HEIGHT * 2, PERIOD * 2, HEIGHT * 2);
        return true;
    }
}
