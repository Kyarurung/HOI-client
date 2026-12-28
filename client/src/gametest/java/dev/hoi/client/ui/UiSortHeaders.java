package dev.hoi.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class UiSortHeaders {
    private UiSortHeaders() {}
    public static void press(Screen screen, String label, int frame) {
        var header = screen.children().stream().filter(UiImageButton.class::isInstance).map(UiImageButton.class::cast).filter(button -> button.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing sort header " + label));
        screen.mouseClicked(new MouseButtonEvent(header.getX() + header.getWidth() / 2., header.getY() + header.getHeight() / 2., new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
        check(screen, label, frame);
    }
    public static void check(Screen screen, String label, int frame) {
        var headers = screen.children().stream().filter(UiImageButton.class::isInstance).map(UiImageButton.class::cast).filter(button -> button.image().contains("/gfx_sort_")).toList();
        if (headers.stream().noneMatch(button -> button.getMessage().getString().equals(label))) throw new AssertionError("Missing sort header " + label);
        for (var header : headers) {
            int expected = header.getMessage().getString().equals(label) ? frame : 0;
            if (!header.image().endsWith("/frame_" + expected)) throw new AssertionError("Sort header " + header.getMessage().getString() + " must show frame " + expected + ": " + header.image());
        }
    }
}
