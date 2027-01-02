package dev.hoi.client.screen.commander;

import java.awt.image.BufferedImage;

public final class CommanderRosterNumbersTest {
    private CommanderRosterNumbersTest() {}
    public static int centred(BufferedImage shot, String number, int rowX, int rowY, double middle, int width) {
        int left = Integer.MAX_VALUE, right = -1, top = Integer.MAX_VALUE, bottom = -1;
        for (int y = 17; y < 37; y++) for (int x = 438; x < 496; x++) if (stroke(shot.getRGB(rowX + x, rowY + y))) left = Math.min(left, x);
        for (int y = 17; y < 37; y++) for (int x = left; x < (width == 0 ? 496 : Math.min(496, left + width)); x++) if (stroke(shot.getRGB(rowX + x, rowY + y))) {
            right = Math.max(right, x + 1);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y + 1);
        }
        String measured = number + " in the row at " + rowX + "," + rowY + " covers " + left + ".." + right + " by " + top + ".." + bottom + " of the cell around " + middle + ",27, width " + width;
        System.out.println("ROSTER_NUMBER " + measured);
        if (right - left < 4 * number.length() || width > 0 && right - left != width || Math.abs((left + right) / 2. - middle) > .5 || Math.abs((top + bottom) / 2. - 27) > .5) throw new AssertionError("The number stands in the middle of its cell: " + measured);
        return right - left;
    }
    public static void levels(BufferedImage shot, int rowX, int rowY) {
        level(shot, rowX + 2, rowX + 55, rowY + 13, rowY + 63, 225, rowX + 28.5, "skill");
        for (int i = 0; i < 4; i++) level(shot, rowX + 306 + 26 * i, rowX + 332 + 26 * i, rowY + 32, rowY + 51, 200, rowX + 324 + 26 * i, "ability " + i);
    }
    private static void level(BufferedImage shot, int from, int to, int top, int bottom, int bright, double middle, String name) {
        int left = Integer.MAX_VALUE, right = -1;
        for (int y = top; y < bottom; y++) for (int x = from; x < to; x++) {
            int color = shot.getRGB(x, y);
            if (Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255)) < bright) continue;
            left = Math.min(left, x); right = Math.max(right, x + 1);
        }
        System.out.println("ROSTER_LEVEL " + name + " " + left + ".." + right + " around " + middle);
        if (right < 0 || Math.abs((left + right) / 2. - middle) > 1) throw new AssertionError("The level stands in the middle of its cell: " + name + " " + left + ".." + right + " around " + middle);
    }
    private static boolean stroke(int color) { return Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255)) >= 130; }
}
