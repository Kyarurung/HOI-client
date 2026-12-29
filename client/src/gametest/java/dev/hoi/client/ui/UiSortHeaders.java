package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class UiSortHeaders {
    private UiSortHeaders() {}
    public static void press(Screen screen, String label, int frame) { press(screen, index(screen, label), frame); }
    public static void press(Screen screen, int index, int frame) {
        var header = headers(screen).get(index);
        screen.mouseClicked(new MouseButtonEvent(header.getX() + header.getWidth() / 2., header.getY() + header.getHeight() / 2., new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        check(screen, index, frame);
    }
    public static void check(Screen screen, String label, int frame) { check(screen, index(screen, label), frame); }
    public static void check(Screen screen, int index, int frame) {
        var headers = headers(screen);
        for (int i = 0; i < headers.size(); i++) {
            int expected = i == index ? frame : 0;
            if (!headers.get(i).image().endsWith("/frame_" + expected)) throw new AssertionError("Sort header " + i + " " + headers.get(i).getMessage().getString() + " must show frame " + expected + ": " + headers.get(i).image());
        }
    }
    private static List<UiImageButton> headers(Screen screen) {
        return screen.children().stream().filter(UiImageButton.class::isInstance).map(UiImageButton.class::cast).filter(button -> button.image().contains("/gfx_sort_")).toList();
    }
    private static int index(Screen screen, String label) {
        var headers = headers(screen);
        var found = IntStream.range(0, headers.size()).filter(i -> headers.get(i).getMessage().getString().equals(label)).toArray();
        if (found.length != 1) throw new AssertionError("Sort header " + label + " must exist once: " + found.length);
        return found[0];
    }
}
