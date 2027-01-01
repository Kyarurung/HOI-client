package dev.hoi.client.ui;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fc;

public final class UiTextOutline {
    public interface Watch { void text(Font font, FormattedCharSequence text, float x, float y, int color, Matrix3x2fc pose); }
    public static Watch watch;
    private UiTextOutline() {}
    static boolean original(Font font, FormattedCharSequence text) {
        var face = UiNativeFont.of(font);
        return face != null && text.accept((index, style, code) -> !FontDescription.DEFAULT.equals(style.getFont()) || face.covers(code));
    }
    public static Font.PreparedText prepare(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background, float pixel) {
        var face = UiNativeFont.of(font);
        var body = font.prepareText(text, x, y, color, shadow && face == null, empty, background);
        if (face == null || !face.bordered() || original(font, text)) return body;
        FormattedCharSequence black = sink -> text.accept((index, style, code) -> sink.accept(index, style.withColor(0), code));
        var edge = new ArrayList<Font.PreparedText>();
        for (int down = -1; down <= 1; down++) for (int across = -1; across <= 1; across++)
            if (down != 0 || across != 0) edge.add(font.prepareText(black, x + across * pixel, y + down * pixel, color & 0xFF000000, false, false, 0));
        return new Bordered(edge, body);
    }
    private record Bordered(List<Font.PreparedText> edge, Font.PreparedText text) implements Font.PreparedText {
        @Override public void visit(Font.GlyphVisitor visitor) {
            for (var part : edge) part.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) { if (FontDescription.DEFAULT.equals(glyph.style().getFont())) visitor.acceptRenderable(glyph); }
            });
            text.visit(visitor);
        }
        @Override public ScreenRectangle bounds() { return text.bounds(); }
    }
}
