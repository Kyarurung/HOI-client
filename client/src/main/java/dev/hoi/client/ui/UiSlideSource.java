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
    ARMY_HEADQUARTERS(-356, 83, 538, 83), OCCUPATION_SETTING(400, 120, 539, 120),
    STATE(-416, -549, -8, -685), SEA_REGION(-438, -302, 2, -302),
    ARMY_COMMAND(-270, 0, -270, -245), NAVY_COMMAND(-300, 0, -300, -245), NAVAL_FORCES(-340, 82, 0, 82), OPERATIVE_COMMAND(-250, 100, -250, -210, 120),
    PEACE_ACTIONS(-328, 87, -3, 87), PEACE_DEMANDS(0, 87, -335, 87), RAID_SETUP(-300, -200, 5, -200), NAVAL_LOSS_FILTER(0, -300, 0, 25, 500), DECISION_WINDOW(550, -1000, 550, 100),
    DECISION_PLAN(-500, -6000, -500, -80, 700), DECISION_NUCLEAR_PLAN(0, 1584, 0, 0, 250), DECISION_SIGNATURE(285, 200, 285, 22, 150);
    public static final int MILLIS = 300;
    private final int hiddenX, hiddenY, shownX, shownY, millis;
    UiSlideSource(int hiddenX, int hiddenY, int shownX, int shownY) { this(hiddenX, hiddenY, shownX, shownY, 300); }
    UiSlideSource(int hiddenX, int hiddenY, int shownX, int shownY, int millis) {
        this.hiddenX = hiddenX; this.hiddenY = hiddenY; this.shownX = shownX; this.shownY = shownY; this.millis = millis;
    }
    public int hiddenX() { return hiddenX; }
    public int hiddenY() { return hiddenY; }
    public int shownX() { return shownX; }
    public int shownY() { return shownY; }
    public int millis() { return millis; }
    public boolean panel() { return shownX < 0 || this == SEA_REGION; }
    public static UiSlideSource of(MenuTab tab) { return valueOf(tab.name()); }
}
