package dev.hoi.client.ui;

import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

public final class UiNativeFontTest {
    private record Sample(String text, double pixels) {}
    private static final Map<UiNativeFont, List<Sample>> ADVANCES = Map.of(
            UiNativeFont.VCR_14, List.of(new Sample("국가 목록 열기", 98), new Sample("Heo-1", 35)),
            UiNativeFont.VCR_18, List.of(new Sample("닫기", 36), new Sample("OK1", 27)),
            UiNativeFont.VCR_20, List.of(new Sample("외교 알림", 90), new Sample("A.1", 30)),
            UiNativeFont.HOI_20B, List.of(new Sample("직업장교", 56), new Sample("뒷배경", 42)),
            UiNativeFont.TYPEWRITER_16, List.of(new Sample("진급비용", 52), new Sample("공격", 26)));
    private static final String LATIN = "ÁÅÇÉÓÕÖÚÜßàáâãäæçèéêëíîïñóôõöøúûüýÿąčěŁłńňřśŞşšũżžəә’–";
    private UiNativeFontTest() {}
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static double width(Font font, Component text) { return font.getSplitter().stringWidth(text); }
    public static void run(ClientGameTestContext context) {
        context.runOnClient(client -> ADVANCES.forEach((face, samples) -> {
            for (var sample : samples) {
                double width = width(client.font, face.text(sample.text()));
                require(Math.abs(width - sample.pixels() / 2) < .01, face + " must keep the original advance of " + sample + ": " + width);
            }
            for (int code = 0xAC00; code <= 0xD7A3; code++) if (face.covers(code)) {
                var one = face.text(Character.toString(code));
                require(Math.abs(width(client.font, one) - width(client.font, face.text("가"))) < .01, face + " draws every syllable as wide as the first: " + Character.toString(code));
            }
            if (face == UiNativeFont.VCR_14 || face == UiNativeFont.VCR_20)
                LATIN.codePoints().forEach(code -> require(face.covers(code), face + " takes a letter the Korean font lacks from the Latin one: " + Character.toString(code)));
            String missing = "♥";
            require(!face.covers(missing.codePointAt(0)), face + " has no original glyph for " + missing);
            var runs = new ArrayList<String>();
            var mixed = face.text("가" + missing + "나");
            mixed.visit((style, part) -> {
                if (FontDescription.DEFAULT.equals(style.getFont())) runs.add(part); else require(face.description.equals(style.getFont()), "Unexpected font: " + style.getFont());
                return Optional.empty();
            }, Style.EMPTY);
            require(runs.equals(List.of(missing)), "A letter the original font lacks must use our font: " + runs);
            require(Math.abs(width(client.font, mixed) - width(client.font, face.text("가나")) - width(client.font, Component.literal(missing))) < .01, "Our letter must keep its own width inside the original text");
        }));
        context.runOnClient(client -> {
            var flags = TooltipKeywordIcons.smallFlags(TooltipKeywordIcons.decorateLines(Component.literal("@KOR@PRK"), false));
            require(Math.abs(width(client.font, flags) - 12) < .01, "Two small flags must keep the original advance of 24 pixels: " + width(client.font, flags));
        });
    }
}
