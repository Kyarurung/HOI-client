package dev.hoi.client.ui;

import dev.hoi.protocol.menu.MenuTab;

public enum UiSlideSource {
    POLITICS(-606, 78, -5, 78), DIPLOMACY(-606, 78, -6, 78), RESEARCH(-606, 78, -6, 78), DECISIONS(-606, 78, -6, 78),
    TRADE(-600, 78, -6, 78), CONSTRUCTION(-606, 78, -9, 78), PRODUCTION(-606, 78, -6, 78), RECRUITMENT(-606, 78, -6, 78),
    LOGISTICS(-606, 78, -6, 78), OFFICER_CORPS(-606, 78, -6, 78), INTELLIGENCE(-606, 78, -6, 78),
    FORCES(-606, 78, -6, 78), OCCUPATION(-606, 78, -6, 78),
    POLITICAL_IDEAS(-350, 80, 710, 80), POWER_BALANCE(45, 0, 717, 2), TEMPLATES(-356, 78, 538, 78),
    EQUIPMENT_INFO(-356, 78, 539, 78), FUEL_INFO(-356, 78, 539, 78), EQUIPMENT_LIST(-356, 78, 539, 78),
    EQUIPMENT_OVERVIEW(-356, 78, 540, 78), NAVAL_REPAIR(-356, 78, 542, 78), PRODUCTION_DEPLOYMENT(-356, 78, 540, 78),
    ARMY_HEADQUARTERS(-356, 83, 538, 83), OCCUPATION_SETTING(400, 120, 539, 120);
    public static final int MILLIS = 300;
    private final int hiddenX, hiddenY, shownX, shownY;
    UiSlideSource(int hiddenX, int hiddenY, int shownX, int shownY) {
        this.hiddenX = hiddenX; this.hiddenY = hiddenY; this.shownX = shownX; this.shownY = shownY;
    }
    public int hiddenX() { return hiddenX; }
    public int hiddenY() { return hiddenY; }
    public int shownX() { return shownX; }
    public int shownY() { return shownY; }
    public boolean panel() { return shownX < 0; }
    public static UiSlideSource of(MenuTab tab) { return valueOf(tab.name()); }
}
