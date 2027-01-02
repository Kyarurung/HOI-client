package dev.hoi.client.ui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

final class UiGlowTest {
    private static final int FROM = 183, WIDTH = 246, HEIGHT = 84, STRIPE = 20, END = 16, CORNER = 9, RIM = 6;
    private static final int[] MOVED = {0, 2, 5, 7, 9, 11, 14, 16, 18};
    @Test void aWiderPlateKeepsItsEndsAndRepeatsTheStripesWithoutABreak() {
        var frames = new ArrayList<int[]>();
        for (int moved : MOVED) {
            var pixels = new int[FROM * HEIGHT];
            for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < FROM; x++) pixels[y * FROM + x] = gray(x < RIM || x >= FROM - RIM ? 10 + x % 5 : 180 - x / 2 + (lit(x, y, moved) ? 40 : 0));
            frames.add(pixels);
        }
        var wide = UiGlow.widened(frames, FROM, HEIGHT, WIDTH, STRIPE, END, CORNER, RIM);
        assertEquals(frames.size(), wide.size());
        for (int frame = 0; frame < wide.size(); frame++) for (int y = 0; y < HEIGHT; y++) {
            int[] before = frames.get(frame), after = wide.get(frame);
            assertEquals(WIDTH * HEIGHT, after.length);
            for (int x = 0; x < END + STRIPE; x++) assertEquals(before[y * FROM + x], after[y * WIDTH + x]);
            for (int x = 1; x <= RIM; x++) assertEquals(before[y * FROM + FROM - x], after[y * WIDTH + WIDTH - x]);
            int light = 180;
            for (int x = RIM; x < (Math.min(y, HEIGHT - 1 - y) < CORNER ? WIDTH - END : WIDTH - RIM); x++) {
                int value = (after[y * WIDTH + x] & 0xFF) - (lit(x, y, MOVED[frame]) ? 40 : 0);
                assertEquals(light, value, x == RIM ? 4 : 1, "frame " + frame + " at " + x + "," + y);
                light = value;
            }
        }
    }
    @Test void aMissingPlateStaysEmpty() { assertEquals(List.of(), UiGlow.widened(List.of(), 0, 0, WIDTH, STRIPE, END, CORNER, RIM)); }
    private static boolean lit(int x, int y, int moved) { return Math.floorMod(x + Math.abs(y - 42) - moved, STRIPE) < 7; }
    private static int gray(int value) { return 0xFF000000 | value * 0x010101; }
}
