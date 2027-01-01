package dev.hoi.client.ui;

import dev.hoi.client.ui.tooltip.TooltipKeywordIcons;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class UiNativeFontTest {
    private record Sample(String text, double pixels) {}
    private static final Map<UiNativeFont, List<Sample>> ADVANCES = Map.of(
            UiNativeFont.VCR02_14, List.of(new Sample("국가 목록 열기", 98), new Sample("Heo-1", 35)),
            UiNativeFont.VCR02_18, List.of(new Sample("닫기", 36), new Sample("OK1", 27)),
            UiNativeFont.VCR02_20, List.of(new Sample("외교 알림", 90), new Sample("A.1", 30)),
            UiNativeFont.HOI_20B, List.of(new Sample("직업장교", 56), new Sample("뒷배경", 42)),
            UiNativeFont.TYPEWRITER16_INVERTED, List.of(new Sample("진급비용", 52), new Sample("공격", 26)));
    private static final String LATIN = "ÁÅÇÉÓÕÖÚÜßàáâãäæçèéêëíîïñóôõöøúûüýÿąčěŁłńňřśŞşšũżžəә’–";
    private static final int ROWS = 18;
    private UiNativeFontTest() {}
    private static int left(UiNativeFont face) { return face.ordinal() / ROWS * 640; }
    private static int top(UiNativeFont face) { return face.ordinal() % ROWS * 40; }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static String sample(UiNativeFont face) { return face.covers('진') ? "진급 비용: -25.0%" : "25"; }
    private static double width(Font font, Component text) { return font.getSplitter().stringWidth(text); }
    private static void edges(ClientGameTestContext context) {
        context.setScreen(() -> new Screen(Component.literal("원본 글꼴 외곽선 검사")) {
            @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
                g.fill(0, 0, width, height, 0xFF808080);
                for (var face : UiNativeFont.values()) {
                    face.draw(g, Component.literal(sample(face)), left(face) + 20, top(face) + 20, 200, 0xFFFFFFFF, -1);
                    face.draw(g, Component.literal("♥"), left(face) + 240, top(face) + 20, 40, 0xFFFFFFFF, -1);
                }
            }
        });
        context.waitTicks(3);
        BufferedImage image;
        try { image = ImageIO.read(context.takeScreenshot("hoi-native-font-edges-gui2").toFile()); } catch (IOException error) { throw new AssertionError(error); }
        var wrong = new ArrayList<String>();
        for (var face : UiNativeFont.values()) {
            int changed = changed(image, UiNativeFontChecks.image(context, face, context.computeOnClient(client -> sample(face)), 0xFFFFFFFF), face), missing = black(image, face);
            if (changed > 0) wrong.add(face + " original letters: " + changed + " pixels differ from the font image");
            if (context.computeOnClient(client -> face.covers('♥')) || missing > 20 != face.bordered()) wrong.add(face + " letter missing from the original font: " + missing + " black pixels");
        }
        require(wrong.isEmpty(), "Letters must look like the original font image, and only missing letters of a font with an edge get one: " + wrong);
        context.runOnClient(client -> client.gui.setScreen(null));
    }
    private static int changed(BufferedImage image, BufferedImage text, UiNativeFont face) {
        int best = Integer.MAX_VALUE, top = top(face) * 2, side = left(face) * 2;
        for (int down = top; down <= top + 80 - text.getHeight(); down++) for (int left = side + 30; left < side + 52; left++) {
            int wrong = 0;
            for (int y = -1; y <= text.getHeight() && wrong < best; y++) for (int x = -1; x <= text.getWidth(); x++) {
                int ink = x < 0 || y < 0 || x == text.getWidth() || y == text.getHeight() ? 0 : text.getRGB(x, y), shown = image.getRGB(left + x, Math.max(0, down + y)), alpha = ink >>> 24;
                for (int shift = 0; shift < 24; shift += 8) if (Math.abs(((ink >> shift & 255) * alpha + 0x80 * (255 - alpha)) / 255 - (shown >> shift & 255)) > 4) { wrong++; break; }
            }
            best = Math.min(best, wrong);
        }
        return best;
    }
    private static int black(BufferedImage image, UiNativeFont face) {
        int count = 0;
        for (int y = top(face) * 2; y < top(face) * 2 + 80; y++) for (int x = left(face) * 2 + 470; x < left(face) * 2 + 540; x++) if ((image.getRGB(x, y) & 255) < 0x20) count++;
        return count;
    }
    private static void centres(ClientGameTestContext context) {
        var samples = List.of("병력 배치", "17", "1");
        context.setScreen(() -> new Screen(Component.literal("원본 글꼴 중앙 검사")) {
            @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
                g.fill(0, 0, width, height, 0xFF0000FF);
                for (var face : UiNativeFont.values()) {
                    for (int i = 0; i < samples.size(); i++) UiText.centeredSingleLine(g, face.font(), Component.literal(samples.get(i)), left(face) + i * 120, top(face), 100, 40, 0xFFFFFFFF);
                    UiText.level(g, face, 7, left(face) + 360, top(face), 100, 0xFFFFFFFF);
                }
            }
        });
        context.waitTicks(3);
        BufferedImage image;
        try { image = ImageIO.read(context.takeScreenshot("hoi-native-font-centres-gui2").toFile()); } catch (IOException error) { throw new AssertionError(error); }
        var wrong = new ArrayList<String>();
        for (var face : UiNativeFont.values()) for (int i = 0; i <= samples.size(); i++) {
            int left = left(face) * 2 + i * 240, top = top(face) * 2, firstX = 999, lastX = -1, firstY = 99, lastY = -1;
            for (boolean dark = false; lastX < 0; dark = true) {
                for (int y = 0; y < 80; y++) for (int x = 0; x < 200; x++) if (dark ? (image.getRGB(left + x, top + y) & 255) < 128 : (image.getRGB(left + x, top + y) >> 8 & 255) >= 128) { firstX = Math.min(firstX, x); lastX = Math.max(lastX, x); firstY = Math.min(firstY, y); lastY = Math.max(lastY, y); }
                if (dark) break;
            }
            int across = firstX - (199 - lastX), down = firstY - (79 - lastY);
            if (lastX < 0 || Math.abs(across) > 2 || i < samples.size() && Math.abs(down) > 3) wrong.add(face + " " + (i < samples.size() ? samples.get(i) : "level") + " " + across + "/" + down);
        }
        require(wrong.isEmpty(), "Centred text leaves the same room on both sides: " + wrong);
        context.runOnClient(client -> client.gui.setScreen(null));
    }
    public static void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(2560, 1440);
        context.runOnClient(client -> client.options.guiScale().set(2));
        edges(context);
        centres(context);
        context.runOnClient(client -> ADVANCES.forEach((face, samples) -> {
            for (var sample : samples) {
                double width = width(face.font(), Component.literal(sample.text()));
                require(Math.abs(width - sample.pixels() / 2) < .01, face + " must keep the original advance of " + sample + ": " + width);
            }
            for (int code = 0xAC00; code <= 0xD7A3; code++) if (face.covers(code)) {
                var one = Component.literal(Character.toString(code));
                require(Math.abs(width(face.font(), one) - width(face.font(), Component.literal("가"))) < .01, face + " draws every syllable as wide as the first: " + Character.toString(code));
            }
            if (face == UiNativeFont.VCR02_14 || face == UiNativeFont.VCR02_20)
                LATIN.codePoints().forEach(code -> require(face.covers(code), face + " takes a letter the Korean font lacks from the Latin one: " + Character.toString(code)));
            String missing = "♥";
            require(!face.covers(missing.codePointAt(0)), face + " has no original glyph for " + missing);
            var mixed = Component.literal("가" + missing + "나");
            require(UiTextOutline.original(face.font(), Component.literal("가나").getVisualOrderText()) && !UiTextOutline.original(face.font(), mixed.getVisualOrderText()), "Only a letter the original font lacks uses our font");
            require(Math.abs(width(face.font(), mixed) - width(face.font(), Component.literal("가나")) - width(client.font, Component.literal(missing))) < .01, "Our letter must keep its own width inside the original text");
            require(width(face.font(), Component.literal("가").withStyle(style -> style.withBold(true))) == width(face.font(), Component.literal("가")), "A bold style never widens an original glyph");
        }));
        context.runOnClient(client -> {
            var flags = TooltipKeywordIcons.smallFlags(TooltipKeywordIcons.decorateLines(Component.literal("@KOR@PRK"), false));
            require(Math.abs(width(client.font, flags) - 12) < .01, "Two small flags must keep the original advance of 24 pixels: " + width(client.font, flags));
        });
    }
}
