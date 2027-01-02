package dev.hoi.client.ui.hud;

import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiText;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

public final class HudTabText {
    private static final UiNativeFont FACE = UiNativeFont.VCR02_18;
    private static final float DIGITS = 3.5f;
    record Run(boolean words, FormattedCharSequence text) {}
    private HudTabText() {}
    public static boolean campaign(Component header) {
        return header != null && header.visit((style, text) -> HudWarRibbon.FONT.equals(style.getFont()) ? Optional.of(text) : Optional.empty(), Style.EMPTY).isPresent();
    }
    static List<Run> runs(FormattedCharSequence line) {
        var result = new ArrayList<Run>();
        line.accept((index, style, code) -> {
            boolean words = FontDescription.DEFAULT.equals(style.getFont());
            var letter = FormattedCharSequence.codepoint(code, style);
            if (result.isEmpty() || result.getLast().words() != words) result.add(new Run(words, letter));
            else result.set(result.size() - 1, new Run(words, FormattedCharSequence.composite(result.getLast().text(), letter)));
            return true;
        });
        return result;
    }
    public static void draw(GuiGraphicsExtractor g, Font font, FormattedCharSequence line, int x, int y, int color) {
        float left = x;
        for (var run : runs(line)) {
            float width = UiText.width(font, run.text());
            if (run.words()) UiText.marquee(g, FACE.font(), run.text(), left, y + DIGITS - FACE.digits(), width, 1, color, false, 0);
            else g.text(font, run.text(), Math.round(left), y, color);
            left += width;
        }
    }
}
