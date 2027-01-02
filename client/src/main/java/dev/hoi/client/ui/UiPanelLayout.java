package dev.hoi.client.ui;

import dev.hoi.protocol.menu.MenuTab;

public final class UiPanelLayout {
    private UiPanelLayout() {}
    public static int width(MenuTab tab, int screenWidth) {
        int original = switch (tab) {
            case POLITICS -> 726;
            case TRADE -> 620;
            case LOGISTICS -> 560;
            default -> 550;
        };
        return Math.max(1, Math.min(screenWidth - 16, original / 2));
    }
}
