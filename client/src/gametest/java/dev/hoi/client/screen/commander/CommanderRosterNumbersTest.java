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
    private static boolean stroke(int color) { return Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255)) >= 130; }
}
