package dev.hoi.client.ui;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class UiTextOutlineDigitsTest {
    private static final int PAPER = 0xFFDECA9C, GOLD = 0xFFFFBD00, LINE = 24, BLACK_ROW = 212, HALF_ROW = 226, WHITE = 0xFFE3E1D8;
    private static final List<Float> SCALES = List.of(1f, .75f, .5f, 1.5f);
    private static final String DIGITS = "0123456789", BLACK_TEXT = "제1차 국가개발 5개년 계획 0123456789", DENSE_TEXT = "할당되지 률들룹";
    private static final float[][] HALVES = {{0, 0}, {.25f, 0}, {0, .25f}, {.25f, .25f}};
    private UiTextOutlineDigitsTest() {}
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static int row(int scale, boolean bold) { return 10 + (scale * 2 + (bold ? 1 : 0)) * LINE; }
    private static int reach(BiPredicate<Integer, Integer> ink, int x, int y, int dx, int dy) {
        for (int step = 1; step <= 4; step++) if (ink.test(x + dx * step, y + dy * step)) return step;
        return 9;
    }
    public static double edge(BiPredicate<Integer, Integer> ink, int x, int y) {
        if (ink.test(x, y)) return 0;
        boolean straight = false, diagonal = false, narrow = false, wide = false;
        for (int[] axis : new int[][]{{1, 0}, {0, 1}, {1, 1}, {1, -1}}) {
            int front = reach(ink, x, y, axis[0], axis[1]), back = reach(ink, x, y, -axis[0], -axis[1]);
            boolean square = axis[0] * axis[1] == 0;
            if (Math.min(front, back) == 1) { if (square) straight = true; else diagonal = true; }
            narrow |= square && front + back <= 3;
            wide |= front + back <= 5;
        }
        return straight && !narrow || diagonal && !wide ? 1 : straight ? .35 : 0;
    }
    private static boolean[][] pixels(BufferedImage image, int scale, boolean bold, int digit, int color) {
        int size = Math.round(12 * SCALES.get(scale)) * 2, left = 40 + digit * 44 - 4, top = row(scale, bold) * 2 - 4;
        var result = new boolean[size + 8][size + 8];
        for (int y = 0; y < result.length; y++) for (int x = 0; x < result.length; x++) result[y][x] = (image.getRGB(left + x, top + y) & 0xFFFFFF) == (color & 0xFFFFFF);
        return result;
    }
    private static Set<List<Integer>> shape(BufferedImage image, int place) {
        var points = new ArrayList<int[]>();
        for (int y = HALF_ROW * 2 - 4; y < HALF_ROW * 2 + 24; y++) for (int x = 36 + place * 200; x < 230 + place * 200; x++) if ((image.getRGB(x, y) & 0xFFFFFF) == (WHITE & 0xFFFFFF)) points.add(new int[]{x, y});
        int left = points.stream().mapToInt(point -> point[0]).min().orElse(0), top = points.stream().mapToInt(point -> point[1]).min().orElse(0);
        return points.stream().map(point -> List.of(point[0] - left, point[1] - top)).collect(Collectors.toSet());
    }
    private static int left(boolean[] row) { for (int x = 0; x < row.length; x++) if (row[x]) return x; return row.length; }
    private static double open(boolean[][] ink, boolean[][] edge) {
        int first = ink.length, last = 0, from = ink.length, to = 0, free = 0, all = 0;
        for (int y = 0; y < ink.length; y++) for (int x = 0; x < ink.length; x++) if (ink[y][x]) { first = Math.min(first, y); last = y; from = Math.min(from, x); to = Math.max(to, x); }
        for (int y = first; y <= last; y++) for (int x = from; x <= to; x++) if (!ink[y][x]) { all++; if (!edge[y][x]) free++; }
        return free / (double) all;
    }
    public static void run(ClientGameTestContext context) {
        context.setScreen(() -> new Screen(Component.literal("숫자 외곽선 검사")) {
            @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float tick) {
                g.fill(0, 0, width, height, PAPER);
                for (int i = 0; i < SCALES.size(); i++) for (int bold = 0; bold < 2; bold++) {
                    boolean thick = bold == 1;
                    for (int digit = 0; digit < 10; digit++) {
                        g.pose().pushMatrix();
                        g.pose().translate(20 + digit * 22, row(i, thick)).scale(SCALES.get(i));
                        g.text(font, Component.literal(DIGITS.substring(digit, digit + 1)).withStyle(style -> style.withBold(thick)), 0, 0, GOLD, false);
                        g.pose().popMatrix();
                    }
                    g.pose().pushMatrix();
                    g.pose().translate(245, row(i, thick)).scale(SCALES.get(i));
                    g.text(font, Component.literal("26.7kn 초기화 작전 중").withStyle(style -> style.withBold(thick)), 0, 0, WHITE, false);
                    g.pose().popMatrix();
                }
                for (int bold = 0; bold < 2; bold++) {
                    boolean thick = bold == 1;
                    g.text(font, Component.literal(BLACK_TEXT).withStyle(style -> style.withBold(thick)), 20 + bold * 200, BLACK_ROW, 0xFF000000, false);
                }
                for (int i = 0; i < HALVES.length; i++) {
                    g.pose().pushMatrix();
                    g.pose().translate(20 + i * 100 + HALVES[i][0], HALF_ROW + HALVES[i][1]);
                    g.text(font, DENSE_TEXT, 0, 0, WHITE, false);
                    g.pose().popMatrix();
                }
            }
        });
        context.waitFor(client -> client.gui.overlay() == null, 2400);
        context.waitTicks(20);
        BufferedImage image;
        try { image = ImageIO.read(context.takeScreenshot("hoi-text-outline-digits-gui2").toFile()); } catch (IOException error) { throw new AssertionError(error); }
        for (int i = 0; i < SCALES.size(); i++) for (int bold = 0; bold < 2; bold++) {
            var name = "scale " + SCALES.get(i) + (bold == 1 ? " bold" : "");
            var ink = new boolean[10][][];
            var edge = new boolean[10][][];
            for (int digit = 0; digit < 10; digit++) {
                ink[digit] = pixels(image, i, bold == 1, digit, GOLD);
                edge[digit] = pixels(image, i, bold == 1, digit, 0);
                var paper = pixels(image, i, bold == 1, digit, PAPER);
                for (int y = 1; y < paper.length - 1; y++) {
                    int x = left(ink[digit][y]);
                    require(x == 0 || x == paper.length || !paper[y][x - 1], name + ": digit " + digit + " has no edge on its left side at " + x + "," + y);
                }
            }
            require(open(ink[2], edge[2]) >= .3, name + ": the gaps of 2 must stay open, open share " + open(ink[2], edge[2]));
            for (int other : new int[]{3, 5, 6, 8, 9, 0}) {
                int differ = 0;
                for (int y = 0; y < edge[2].length; y++) for (int x = 0; x < edge[2].length; x++) if (edge[2][y][x] != edge[other][y][x]) differ++;
                require(differ >= 5, name + ": 2 and " + other + " have the same edge, differing pixels " + differ);
            }
        }
        int dark = 0, soft = 0;
        for (int y = BLACK_ROW * 2 - 8; y < (BLACK_ROW + 14) * 2; y++) for (int x = 20; x < 840; x++) {
            int color = image.getRGB(x, y);
            for (int shift = 0; shift < 24; shift += 8) require((color >> shift & 255) <= (PAPER >> shift & 255), "black text has a light edge at " + x + "," + y);
            if ((color & 0xFFFFFF) == 0) dark++;
            if (Math.abs((color >> 16 & 255) - (PAPER >> 16 & 255) * (1 - UiTextOutline.BLACK_STRENGTH)) <= 1) soft++;
        }
        require(dark > 500, "black text is missing, black pixels " + dark);
        require(soft > 500, "black text has no soft black edge, edge pixels " + soft);
        var whole = shape(image, 0);
        require(whole.size() > 300, "dense text is missing, pixels " + whole.size());
        for (int i = 1; i < HALVES.length; i++) require(shape(image, i).equals(whole), "text drawn on half a pixel lost or doubled a stroke, place " + i);
        int filled = 0;
        for (int y = BLACK_ROW * 2; y < (BLACK_ROW + 9) * 2; y++) for (int x = 40; x < 400; x++) {
            int row = y, column = x;
            BiPredicate<Integer, Integer> ink = (dx, dy) -> (image.getRGB(column + dx, row + dy) & 0xFFFFFF) == 0;
            if (!ink.test(0, 0) && (ink.test(-1, 0) && (ink.test(1, 0) || ink.test(2, 0)) || ink.test(-2, 0) && ink.test(1, 0) || ink.test(0, -1) && ink.test(0, 1)) && (image.getRGB(x, y) & 0xFFFFFF) != (PAPER & 0xFFFFFF)) filled++;
        }
        require(filled == 0, "gaps between the strokes and letters of black text are filled, pixels " + filled);
        context.runOnClient(client -> client.gui.setScreen(null));
    }
}
