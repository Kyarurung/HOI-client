package dev.hoi.client.ui.hud;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudWarRibbonTest {
    private static final Style GLYPHS = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("hoi:tablist")));
    @Test void ribbonFollowsTheOriginalFrameRateAndLoopsWithoutASeam() {
        int[] frames = {0, 1, 2, 12, 27, 53, 54, 55};
        int[] shifts = {0, 6, 12, 71, 160, 314, 0, 6};
        for (int i = 0; i < frames.length; i++) {
            long start = Math.ceilDiv(frames[i] * 1000L, 12);
            assertEquals(shifts[i], HudWarRibbon.shift(start), "frame " + frames[i]);
            assertEquals(shifts[i], HudWarRibbon.shift(Math.ceilDiv((frames[i] + 1) * 1000L, 12) - 1), "end of frame " + frames[i]);
        }
        for (long base : new long[]{0, 4500, 4500L * 1_000_000, -4500}) {
            int travelled = 0;
            for (int frame = 0; frame < 54; frame++) {
                int now = HudWarRibbon.shift(base + Math.ceilDiv(frame * 1000L, 12));
                int next = HudWarRibbon.shift(base + Math.ceilDiv((frame + 1) * 1000L, 12));
                int step = Math.floorMod(next - now, 320);
                assertTrue(step == 5 || step == 6 || step == 7, "One frame moves ten original pixels: " + step);
                assertEquals(frame * 320 / 54.0, now, .5);
                travelled += step;
            }
            assertEquals(320, travelled);
        }
    }
    @Test void onlyTheServerRibbonLineMoves() {
        assertEquals(4, HudWarRibbon.slices(line("\uf460\uf510\uf461\uf510\uf462\uf510\uf463\uf510", GLYPHS)));
        assertEquals(4, HudWarRibbon.slices(line("\uf464\uf510\uf465\uf510\uf466\uf510\uf467\uf510", GLYPHS)));
        assertEquals(2, HudWarRibbon.slices(line("\uf468\uf510\uf469\uf510", GLYPHS)));
        assertEquals(2, HudWarRibbon.slices(line("\uf46a\uf510\uf46b\uf510", GLYPHS)));
        assertEquals(0, HudWarRibbon.slices(line("\uf468\uf510\uf469\uf510", Style.EMPTY)));
        assertEquals(0, HudWarRibbon.slices(line("\uf468\uf510\uf469\uf510", Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("other:tablist"))))));
        assertEquals(0, HudWarRibbon.slices(line("\uf430\uf510\uf431\uf510", GLYPHS)));
        assertEquals(0, HudWarRibbon.slices(line("\uf468\uf510\uf448\uf510", GLYPHS)));
        assertEquals(0, HudWarRibbon.slices(line("\uf510", GLYPHS)));
        assertEquals(0, HudWarRibbon.slices(line("The Fire Rises", Style.EMPTY)));
        assertEquals(0, HudWarRibbon.slices(FormattedCharSequence.EMPTY));
    }
    private static FormattedCharSequence line(String text, Style style) {
        return FormattedCharSequence.forward(text, style);
    }
}
