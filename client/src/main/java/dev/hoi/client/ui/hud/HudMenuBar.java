package dev.hoi.client.ui.hud;

import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.protocol.ProtocolNumberBounds;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.client.ui.*;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.ui.tooltip.Tooltips;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;

public final class HudMenuBar {
    private static CountryHud cachedHud;
    private static List<HudIndicator> cachedIndicators = List.of();
    private HudMenuBar() {}
    public static void clear() {
        cachedHud = null; cachedIndicators = List.of(); seenDecisions.clear(); seenUnlocked = null; productionOpen = false; pressedControl = ""; hoveredControl = ""; behind = List.of(); behindKey = ""; HudTooltip.clear(); HudAlertBar.clear();
        GLOWS.values().forEach(glow -> { if (glow != null) Minecraft.getInstance().getTextureManager().release(glow.id()); });
        GLOWS.clear(); GLOW_SHOWN.clear();
    }
    private static final java.util.Set<String> seenDecisions = new java.util.HashSet<>();
    private static Integer seenUnlocked;
    private static boolean productionOpen;
    private record Glow(Identifier id, String path, int[] first, int[] second, int width, int height, net.minecraft.client.renderer.texture.DynamicTexture texture, int[] step) {}
    private static final java.util.Map<String, Glow> GLOWS = new java.util.HashMap<>();
    private static final java.util.Map<String, Long> GLOW_SHOWN = new java.util.HashMap<>();
    private static String pressedControl = "", hoveredControl = "";
    static final String DEFCON = "hud/defcon";
    public static void register() {
        HudTimeControls.register();
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
                net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.afterMouseRelease(screen).register((current, event, consumed) -> {
                    if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) pressedControl = "";
                    return consumed;
                }));
    }
    static void press(String control) { pressedControl = control; }
    static void hover(String control, boolean hovered, String sound) {
        if (hovered && !control.equals(hoveredControl)) {
            hoveredControl = control;
            if (sound != null) AudioUiSounds.play(sound);
        } else if (!hovered && control.equals(hoveredControl)) hoveredControl = "";
        if (!hovered && control.equals(pressedControl)) pressedControl = "";
    }
    static UiDiplomacyAssets.State state(String control) {
        return !control.equals(hoveredControl) ? UiDiplomacyAssets.State.UP : control.equals(pressedControl) ? UiDiplomacyAssets.State.DOWN : UiDiplomacyAssets.State.OVER;
    }
    static String suffix(String control) { return suffix(state(control)); }
    private static String suffix(UiDiplomacyAssets.State state) { return state == UiDiplomacyAssets.State.DOWN ? "_down" : state == UiDiplomacyAssets.State.OVER ? "_over" : ""; }
    private static final int[] TAB_X = {109, 164, 220, 275, 331, 387, 442, 497, 553};
    private static final int TAB_Y = 35, TAB_WIDTH = 55, TAB_HEIGHT = 41, FLAG_X = 1, FLAG_Y = 6, FLAG_WIDTH = 98, FLAG_HEIGHT = 67;
    private static final int TENSION_WIDTH = 73, TENSION_HEIGHT = 93;
    public static float scale(int width) { return Math.min(1f, (width - 23f) * 2 / (TAB_X[TAB_X.length - 1] + TAB_WIDTH + HudTimeControls.DEFCON_X + TENSION_WIDTH)); }
    public static int height(int width) { return (int)Math.ceil(41 * scale(width)); }
    public static float windowTop(int width) { return 39 * scale(width); }
    public static int dockWidth(int width) { return Math.round(338 * scale(width)); }
    public static final int STATS_TOP = 2, STATS_HEIGHT = 15;
    public static int flagWidth(int width) { return Math.round(FLAG_WIDTH * scale(width) / 2); }
    public static int statsLeft(int width) { return Math.round(48 * scale(width)); }
    public static boolean showingTensionTooltip;
    static float tensionLeft(int width) { return width - TENSION_WIDTH * scale(width) / 2; }
    public static int tensionX(int width) { return (int)Math.floor(tensionLeft(width)); }
    public static int statsRight(int width) { return HudTimeControls.left(width); }
    public enum HudFormat { NUMBER, POLITICAL_POWER, COMMAND_POWER, EXPERIENCE, NUCLEAR, PERCENT, MONEY, FUEL_INCREASING, FUEL_DECREASING, FUEL_CAPPED_INCREASING, FUEL_CAPPED_DECREASING }
    public record HudIndicator(String icon, String label, Number raw, HudFormat format, String barLabel, Double ratio, String value) {
        public HudIndicator(String icon, String label, Number raw, HudFormat format, String barLabel, Double ratio) { this(icon, label, raw, format, barLabel, ratio, value(icon, raw, format)); }
        public HudIndicator(String icon, String label, Number raw, HudFormat format) { this(icon, label, raw, format, null, null); }
        public int width() { return format == HudFormat.MONEY ? 67 : format == HudFormat.POLITICAL_POWER || format == HudFormat.PERCENT ? 54 : format == HudFormat.EXPERIENCE || format == HudFormat.COMMAND_POWER ? 48 : icon.equals("manpower") ? 56 : icon.equals("fuel") || icon.equals("convoys") || icon.equals("factories") ? 52 : 40; }
        private static String value(String icon, Number raw, HudFormat format) {
            if (icon.equals("party_support")) return ProtocolNumberBounds.truncatedPercent(raw == null ? 0.0 : raw.doubleValue(), 0);
            if (raw == null) return icon.equals("supplies") ? "0%" : "0";
            if (icon.equals("supplies")) return ProtocolNumberBounds.truncatedPercent(Math.clamp(raw.doubleValue(), 0, 1), 0);
            return switch (format) {
                case NUMBER, FUEL_INCREASING, FUEL_DECREASING, FUEL_CAPPED_INCREASING, FUEL_CAPPED_DECREASING -> switch (icon) {
                    case "factories" -> Long.toString(raw.longValue());
                    case "manpower" -> ProtocolNumberBounds.abbreviated(raw.longValue(), 2, "B");
                    case "convoys" -> ProtocolNumberBounds.abbreviated(raw.longValue(), 0, "B");
                    default -> number(raw.doubleValue());
                };
                case POLITICAL_POWER -> politicalPower(raw.doubleValue());
                case COMMAND_POWER -> ProtocolNumberBounds.truncated(raw.doubleValue(), 0);
                case EXPERIENCE -> ProtocolNumberBounds.truncated(Math.clamp(raw.doubleValue(), 0, 1000), 0);
                case NUCLEAR -> Long.toString(Math.clamp(raw.longValue(), 0, 999));
                case PERCENT -> percent(raw.doubleValue());
                case MONEY -> money(raw.doubleValue());
            };
        }
    }
    public static CountryHud snapshot(CountryHud supplied) {
        var current = dev.hoi.client.ClientCampaignHud.hud();
        if (dev.hoi.client.ClientCampaignHud.visible() && !current.equals(CountryHud.UNKNOWN)) return current;
        return supplied == null || supplied.equals(CountryHud.UNKNOWN) ? dev.hoi.client.ClientCampaignHud.hud() : supplied;
    }
    public static List<HudIndicator> indicators(CountryHud hud) {
        hud = snapshot(hud);
        if (hud == cachedHud) return cachedIndicators;
        var n = hud.national();
        var items = new ArrayList<>(List.of(
                new HudIndicator("political_power", "정치력", n.politicalPower(), HudFormat.POLITICAL_POWER),
                new HudIndicator("stability", "안정도", n.stability(), HudFormat.PERCENT),
                new HudIndicator("war_support", "전쟁 지지도", n.warSupport(), HudFormat.PERCENT),
                new HudIndicator("manpower", "인력", n.manpower(), HudFormat.NUMBER),
                new HudIndicator("factories", "공장", n.factories(), HudFormat.NUMBER, "에너지", n.energyRatio()),
                fuelIndicator(n),
                new HudIndicator("supplies", "병참 상황", n.supplyEfficiency(), HudFormat.PERCENT, "병참 상황", n.supplyEfficiency()),
                new HudIndicator("convoys", "수송", n.convoys(), HudFormat.NUMBER, "수송 효율", n.transportEfficiency()),
                new HudIndicator("command_power", "지휘력", n.commandPower(), HudFormat.COMMAND_POWER),
                new HudIndicator("army_experience", "육군 경험치", hud.armyExperience(), HudFormat.EXPERIENCE),
                new HudIndicator("navy_experience", "해군 경험치", hud.navyExperience(), HudFormat.EXPERIENCE),
                new HudIndicator("air_experience", "공군 경험치", hud.airExperience(), HudFormat.EXPERIENCE),
                new HudIndicator("party_support", "정당 인기도", n.rulingPartySupport(), HudFormat.PERCENT)));
        items.add(new HudIndicator("nuclear", "핵폭탄", hud.nuclearStockpile(), HudFormat.NUCLEAR));
        items.add(new HudIndicator("gdp", "실질 GDP (십억 달러)", hud.gdpBillions(), HudFormat.MONEY));
        items.add(new HudIndicator("debt", "국가부채 (십억 달러)", hud.debtBillions(), HudFormat.MONEY));
        cachedHud = hud; cachedIndicators = List.copyOf(items);
        return cachedIndicators;
    }
    public static int maximumScroll(int width, CountryHud hud) {
        return Math.max(0, indicators(hud).stream().mapToInt(HudIndicator::width).sum() - (statsRight(width) - statsLeft(width) - 3));
    }
    public static int scroll(int width, CountryHud hud, int offset, double horizontal, double vertical) {
        if (horizontal == 0 && HudTooltip.scroll(snapshot(hud), vertical)) return offset;
        return Math.clamp(offset - (int)((horizontal != 0 ? horizontal : vertical) * 42), 0, maximumScroll(width, hud));
    }
    public static void draw(GuiGraphicsExtractor g, int width, CountryHud hud, int mx, int my, int offset) {
        if (dev.hoi.client.screen.dialog.DialogCoordinator.renderingContent()) return;
        drawBackground(g, width, hud, offset);
        drawTooltip(g, width, hud, mx, my, offset);
    }
    public static void drawBackground(GuiGraphicsExtractor g, int width, CountryHud hud, int offset) {
        if (dev.hoi.client.screen.dialog.DialogCoordinator.renderingContent()) return;
        if (!HudVisibility.own(Minecraft.getInstance().gui.screen())) { pressedControl = ""; hoveredControl = ""; }
        hud = snapshot(hud);
        topbar(g, width);
        var items = indicators(hud);
        int maxScroll = maximumScroll(width, hud), left = statsLeft(width) - Math.clamp(offset, 0, maxScroll);
        int contentWidth = items.stream().mapToInt(HudIndicator::width).sum();
        int right = statsRight(width);
        g.enableScissor(statsLeft(width), 0, right - 2, STATS_HEIGHT + 1);
        for (var item : items) {
            if (item.icon().equals("gdp") && maxScroll == 0) left += Math.max(0, right - statsLeft(width) - contentWidth - 3);
            if (left + item.width() > statsLeft(width) && left < right - 2) stat(g, item, left);
            left += item.width();
        }
        g.disableScissor();
        HudTimeControls.draw(g, width);
        drawTension(g, width, hud);
    }
    private static final Identifier TOPBAR = Identifier.parse("hoi:textures/gui/hud/topbar_background.png");
    private static void topbar(GuiGraphicsExtractor g, int width) {
        float k = scale(width) / 2;
        int band = (int)Math.ceil(width / k) - 724;
        g.pose().pushMatrix();
        g.pose().scale(k, k);
        art(g, 0, 0, 724, 82, 4, 1, 728, 83);
        if (band > 0) art(g, 724, 0, 724 + band, 38, 728, 1, 728 + Math.min(1612, band), 39);
        g.pose().popMatrix();
    }
    private static void art(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int u0, int v0, int u1, int v1) {
        g.blit(TOPBAR, x0, y0, x1, y1, u0 / 2346f, u1 / 2346f, v0 / 87f, v1 / 87f);
    }
    public static void drawTooltip(GuiGraphicsExtractor g, int width, CountryHud hud, int mx, int my, int offset) {
        hud = snapshot(hud);
        HudIndicator hovered = null;
        int maxScroll = maximumScroll(width, hud), left = statsLeft(width) - Math.clamp(offset, 0, maxScroll);
        int contentWidth = indicators(hud).stream().mapToInt(HudIndicator::width).sum();
        for (var item : indicators(hud)) {
            if (item.icon().equals("gdp") && maxScroll == 0) left += Math.max(0, statsRight(width) - statsLeft(width) - contentWidth - 3);
            if (mx >= Math.max(statsLeft(width), left) && mx < Math.min(statsRight(width) - 2, left + item.width()) && my >= STATS_TOP && my < STATS_HEIGHT) hovered = item;
            left += item.width();
        }
        showingTensionTooltip = mx >= tensionX(width) && mx < width && my >= 0 && my < TENSION_HEIGHT * scale(width) / 2;
        if (showingTensionTooltip) hovered = new HudIndicator("world_tension", "세계 긴장도", hud.worldTension(), HudFormat.PERCENT);
        try { HudTooltip.draw(g, width, hud, hovered, mx, my); }
        finally { showingTensionTooltip = false; }
    }
    public static void drawPassive(GuiGraphicsExtractor g, int width, CountryHud hud, String country) {
        draw(g, width, hud, -1, -1, 0);
        for (var tab : MenuTab.ORDER) drawTab(g, tab, country, false, UiDiplomacyAssets.State.UP, width, snapshot(hud));
        HudAlertBar.draw(g, width, HudAlertBar.update(snapshot(hud), country));
    }
    private static List<Button> behind = List.of();
    private static String behindKey = "";
    public static void drawBehind(GuiGraphicsExtractor g, int width, CountryHud hud, String country, int mx, int my) {
        draw(g, width, hud, mx, my, 0);
        if (!behindKey.equals(country + " " + width)) {
            behind = buttons(width, country, null, tab -> {});
            behindKey = country + " " + width;
        }
        for (var button : behind) button.extractRenderState(g, mx, my, 0);
    }
    private static void drawTension(GuiGraphicsExtractor g, int width, CountryHud hud) {
        float s = scale(width), k = s / 2, left = tensionLeft(width);
        var font = Minecraft.getInstance().font;
        int frame = defconFrame(hud.worldTension());
        g.pose().pushMatrix();
        g.pose().translate(left, 0);
        g.pose().scale(k, k);
        UiAssets.draw(g, "hud/defcon/background", 0, 0, TENSION_WIDTH, TENSION_HEIGHT);
        if (frame >= 0) UiAssets.draw(g, DEFCON + "/" + frame + suffix(DEFCON), 16, 25, 44, 34);
        g.pose().popMatrix();
        if (frame < 0) UiText.centered(g, font, "0", Math.round(left + 2 * s), Math.round(4.5f * s), Math.round(34 * s), Math.round(30 * s), UiMenuStyle.TEXT, false);
        UiText.centered(g, font, hud.worldTension() == null ? "0" : percent(hud.worldTension()), Math.round(left + s), Math.round(36.5f * s), Math.round(36.5f * s), Math.round(9 * s), UiMenuStyle.TEXT, false);
    }
    public static int defconFrame(Double tension) {
        if (tension == null) return -1;
        for (int frame = 0; frame < 9; frame++)
            if (tension < (frame + 1) / 10.0) return frame;
        return 9;
    }
    static String politicalPower(Double value) {
        return value == null ? "0" : ProtocolNumberBounds.truncated(value, 0);
    }
    public static String number(Double value) {
        if (value == null) return "0";
        double magnitude = Math.abs(value);
        if (magnitude >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", value / 1_000_000);
        return magnitude >= 1000 ? String.format(Locale.ROOT, "%.1fK", value / 1000) : rawNumber(value);
    }
    public static String rawNumber(Number value) {
        if(value==null)return "0";
        try {return new java.math.BigDecimal(value.toString()).setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}
        catch(NumberFormatException e){return value.toString();}
    }
    private static String percent(double value) { return ProtocolNumberBounds.truncatedPercent(value, 0); }
    static String money(Double value) {
        if (value == null) return "0";
        if (Math.abs(value) >= 1000) return ProtocolNumberBounds.truncated(value / 1000, 3) + "조";
        var billions = java.math.BigDecimal.valueOf(value);
        long eok = billions.movePointRight(1).setScale(0, java.math.RoundingMode.HALF_UP).longValue();
        if (Math.abs(eok) < 10000) return String.format(Locale.ROOT, "%,d억", eok);
        return billions.movePointLeft(3).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "조";
    }
    private static void stat(GuiGraphicsExtractor g, HudIndicator item, int x) {
        int w = item.width(), h = STATS_HEIGHT - STATS_TOP;
        UiAssets.nineSlice(g, "commander/commands/generic_box_smallest/frame_0", x, STATS_TOP, w - 1, h, 6, .5);
        UiAssets.draw(g, "hud/" + icon(item), x + 2, STATS_TOP + (h - 10) / 2, 11, 10);
        var font = Minecraft.getInstance().font;
        String value = item.value();
        int color = indicatorColor(item);
        UiText.cell(g, font, value, x + 15, STATS_TOP, w - 18, item.barLabel() == null ? h : 10, color, false);
        if (item.barLabel() != null) {
            g.fill(x + 15, STATS_TOP + 10, x + w - 3, STATS_TOP + 12, 0xFF18201A);
            if (item.ratio() != null) g.fill(x + 15, STATS_TOP + 10, x + 15 + (int)Math.round((w - 18) * Math.clamp(item.ratio(),0,1)), STATS_TOP + 12, 0xFF6D9C61);
        }
    }
    static HudIndicator fuelIndicator(CountryHud.NationalIndicators n) {
        if(n.fuelRatio()!=null&&n.fuelRatio()>=1)return new HudIndicator("fuel","연료",n.fuel(),HudFormat.NUMBER,"연료 비축",n.fuelRatio(),"가득 참");
        Long days=n.fuelDuration();
        if(days==null)return new HudIndicator("fuel","연료",n.fuel(),HudFormat.NUMBER,"연료 비축",n.fuelRatio());
        int limit=CountryHud.NationalIndicators.FUEL_STOCKPILE_DURATION_MAX;
        long shown=Math.min(Math.abs(days),limit);
        var format=Math.abs(days)>limit?(days<0?HudFormat.FUEL_CAPPED_DECREASING:HudFormat.FUEL_CAPPED_INCREASING):days<0?HudFormat.FUEL_DECREASING:HudFormat.FUEL_INCREASING;
        String text=days==0?(n.fuel()!=null&&n.fuel()<1?"0":"가득 참"):shown>=365?ProtocolNumberBounds.truncated(shown/365.0,1)+" 년":shown+" 일";
        return new HudIndicator("fuel","연료",n.fuel(),format,"연료 비축",n.fuelRatio(),text);
    }
    static String icon(HudIndicator item) {
        return item.format()==HudFormat.FUEL_INCREASING?"fuel_increasing":item.format()==HudFormat.FUEL_DECREASING?"fuel_decreasing":item.icon();
    }
    static int indicatorColor(HudIndicator item) {
        if(item.icon().equals("fuel")&&item.ratio()!=null&&item.ratio()>=1)return 0xFF000000|Tooltips.GOOD;
        if(item.format()==HudFormat.FUEL_INCREASING)return 0xFF000000|(item.value().equals("0")?Tooltips.BAD:Tooltips.GOOD);
        if(item.format()==HudFormat.FUEL_CAPPED_INCREASING)return 0xFF000000|Tooltips.GOOD;
        if(item.format()==HudFormat.FUEL_DECREASING||item.format()==HudFormat.FUEL_CAPPED_DECREASING)return 0xFF000000|Tooltips.BAD;
        if (item.icon().equals("supplies")) return item.raw() != null && item.raw().doubleValue() < 1 ? 0xFF000000|Tooltips.BAD : 0xFFFFFFFF;
        return item.icon().equals("gdp") ? UiEffectColors.GOOD : item.icon().equals("debt") ? UiEffectColors.BAD : UiMenuStyle.TEXT;
    }
    public static List<Button> buttons(int width, String country, MenuTab selected, Consumer<MenuTab> select) {
        return buttons(width, country, selected, select, Integer.MAX_VALUE);
    }
    public static List<Button> buttons(int width, String country, MenuTab selected, Consumer<MenuTab> select, int bottom) {
        var buttons = new ArrayList<Button>(MenuTab.ORDER.stream().map(tab -> new HudTabButton(tab, country, selected == tab, width, () -> select.accept(tab))).toList());
        float s = scale(width), left = tensionLeft(width);
        for (int part = 0; part < 2; part++) {
            boolean defcon = part == 0;
            int buttonX = (int)Math.floor(left + (part == 0 ? 4 : 2) * s / 2), buttonY = (int)Math.floor((part == 0 ? 9 : 71) * s / 2);
            int buttonWidth = (int)Math.ceil(left + (part == 0 ? 72 : 71) * s / 2) - buttonX, buttonHeight = (int)Math.ceil((part == 0 ? 69 : 92) * s / 2) - buttonY;
            buttons.add(new Button(buttonX, buttonY, buttonWidth, Math.max(0, Math.min(buttonHeight, bottom - buttonY)), Component.literal(part == 0 ? "데프콘" : "세계 긴장도 %"),
                    b -> dev.hoi.client.HoiClient.openWorldTension(), message -> message.get()) {
                @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play("ui.click"); }
                @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
                    if (defcon && active && visible && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && isMouseOver(event.x(), event.y())) press(DEFCON);
                    return super.mouseClicked(event, doubleClick);
                }
                @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) { if (defcon) hover(DEFCON, isHovered() && active, null); }
            });
        }
        buttons.add(new HudMusicButton(width));
        buttons.addAll(HudTimeControls.buttons(width));
        buttons.add(HudAlertBar.button(width, country));
        return List.copyOf(buttons);
    }
    public static String flagTexture(String country) {
        return CountryDisplays.flag(country);
    }
    public static final class HudTabButton extends Button {
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) { AudioUiSounds.play("ui.menu_tab"); }
        private final MenuTab tab;
        private final String country;
        private final boolean selected;
        private final int screenWidth;
        private HudTabButton(MenuTab tab, String country, boolean selected, int screenWidth, Runnable action) {
            this(tab, country, selected, screenWidth, bounds(tab, scale(screenWidth)), action);
        }
        private HudTabButton(MenuTab tab, String country, boolean selected, int screenWidth, int[] bounds, Runnable action) {
            super(bounds[0], bounds[1], bounds[2], bounds[3], Component.literal(tab.label() + " 메뉴"), b -> action.run(), DEFAULT_NARRATION);
            this.tab = tab; this.country = country; this.selected = selected; this.screenWidth = screenWidth;
            if (tab != MenuTab.POLITICS && tab != MenuTab.DECISIONS) setTooltip(Tooltips.createOfficer(topbarTooltip("TOPBAR_" + topbarKey(tab))));
        }
        @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
            boolean hovered = Tooltips.contains(this, mx, my);
            hover("menu/" + tab.id(), hovered && active, "ui.menu_over");
            drawTab(g, tab, country, selected, state("menu/" + tab.id()), screenWidth, snapshot(null));
            if (tab == MenuTab.POLITICS && hovered) {
                String name = CountryDisplays.name(country, "");
                if (!name.isBlank()) Tooltips.drawExact(g, Minecraft.getInstance().font, flagTooltip(name), mx, my);
            }
            if (tab == MenuTab.DECISIONS && hovered) Tooltips.drawExact(g, Minecraft.getInstance().font, decisionTooltip(snapshot(null), country), mx, my);
        }
        @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            boolean right = event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT;
            if (!active || !visible || !isMouseOver(event.x(), event.y())) return super.mouseClicked(event, doubleClick);
            if (tab == MenuTab.POLITICS && right) { toggleOwnDiplomacy(country); return true; }
            if (tab == MenuTab.DECISIONS && right) { muteDecisions(snapshot(null), country); return true; }
            if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
                press("menu/" + tab.id());
                if (tab == MenuTab.PRODUCTION) seen(tab, snapshot(null));
            }
            return super.mouseClicked(event, doubleClick);
        }
    }
    private static String topbarKey(MenuTab tab) {
        return switch (tab) {
            case RESEARCH -> "TECHNOLOGY"; case RECRUITMENT -> "DEPLOYMENT"; case OFFICER_CORPS -> "OFFICER_CORP"; default -> tab.name();
        };
    }
    static String topbarTooltip(String key) {
        return ProtocolTooltip.delayed("§Y" + IndustryEquipmentDesigns.tooltip(key) + "§!", "\n", IndustryEquipmentDesigns.tooltip(key + "_DESC"));
    }
    public static String flagTooltip(String name) {
        return ProtocolTooltip.delayed(name, "\n", IndustryEquipmentDesigns.tooltip("TOPBAR_FLAG_DESC"));
    }
    public static void toggleOwnDiplomacy(String country) {
        if (country == null || country.isBlank()) return;
        if (dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.diplomacy.DiplomacyCountryScreen screen && country.equals(screen.target())) {
            AudioUiSounds.play("ui.menu_tab"); screen.onClose(); return;
        }
        dev.hoi.client.network.NetworkScreens.openCountry(country);
    }
    private static int[] bounds(MenuTab tab, float s) {
        boolean flag = tab == MenuTab.POLITICS;
        int x = flag ? FLAG_X : TAB_X[tab.ordinal() - 1], y = flag ? FLAG_Y : TAB_Y, w = flag ? FLAG_WIDTH : TAB_WIDTH, h = flag ? FLAG_HEIGHT : TAB_HEIGHT;
        int left = Math.round(x * s / 2), top = Math.round(y * s / 2);
        return new int[]{left, top, Math.round((x + w) * s / 2) - left, Math.round((y + h) * s / 2) - top};
    }
    public static void drawFlag(GuiGraphicsExtractor g, String country, int x, int y, int w, int h) {
        UiMenuStyle.metal(g, x, y, w, h);
        flag(g, country, x, y, w, h, UiDiplomacyAssets.State.UP);
    }
    private static void flag(GuiGraphicsExtractor g, String country, int x, int y, int w, int h, UiDiplomacyAssets.State state) {
        String texture = flagTexture(country);
        if (texture.isEmpty()) g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF4B5257);
        else {
            double scale = Math.min(w / 98.0, h / 67.0);
            int frameW = (int)Math.round(98 * scale), frameH = (int)Math.round(67 * scale);
            g.pose().pushMatrix();
            g.pose().translate(x + (w - frameW) / 2, y + (h - frameH) / 2);
            g.pose().scale(frameW / 98f, frameH / 67f);
            UiAssets.cover(g, texture, 8, 9, 82, 50, UiDiplomacyAssets.Effect.MASKED_FLAG, state);
            g.pose().popMatrix();
        }
        UiAssets.draw(g, "menu/flag_overlay", x, y, w, h);
    }
    private static void drawTab(GuiGraphicsExtractor g, MenuTab tab, String country, boolean selected, UiDiplomacyAssets.State state, int width, CountryHud hud) {
        if (dev.hoi.client.screen.dialog.DialogCoordinator.renderingContent()) return;
        float s = scale(width), k = s / 2;
        boolean drawn = true;
        g.pose().pushMatrix();
        g.pose().scale(k, k);
        if (tab == MenuTab.POLITICS) flag(g, country, FLAG_X, FLAG_Y, FLAG_WIDTH, FLAG_HEIGHT, state);
        else {
            int x = TAB_X[tab.ordinal() - 1];
            drawn = UiAssets.draw(g, "menu/" + tab.id() + (selected ? "_selected" : "") + suffix(state), x, TAB_Y, TAB_WIDTH, TAB_HEIGHT);
            if (tab == MenuTab.DECISIONS || tab == MenuTab.PRODUCTION) {
                String kind = glowKind(tab);
                if (tab == MenuTab.DECISIONS ? selected : selected && !productionOpen) seen(tab, hud);
                if (tab == MenuTab.PRODUCTION) productionOpen = selected;
                boolean added = added(tab, hud);
                showGlow(kind, added);
                if (added) glow(g, kind, "menu/glow/" + kind, x, TAB_Y);
            }
        }
        g.pose().popMatrix();
        var font = Minecraft.getInstance().font;
        int[] bounds = bounds(tab, s);
        if (!drawn) g.centeredText(font, "◇", bounds[0] + bounds[2] / 2, bounds[1] + (bounds[3] - 8) / 2, UiMenuStyle.ACCENT);
        if (tab != MenuTab.DECISIONS) return;
        var alerts = hud.decisionAlerts();
        int timeouts = alerts == null ? 0 : alerts.timeouts().size();
        Integer count = alerts == null ? hud.availableDecisions() : (Integer) trackedDecisions(alerts, country).size();
        int x = Math.round(57 * s), size = Math.round(10 * s);
        if (timeouts > 0) badge(g, font, 1, timeouts, x, Math.round(18 * s), size, 0xFF000000 | Tooltips.BAD);
        if (count != null && count > 0) badge(g, font, 0, count, x, Math.round(28 * s), size, 0xFFFFFFFF);
    }
    private static void badge(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int frame, int amount, int x, int y, int size, int color) {
        UiAssets.draw(g, "mio/ui/gfx_topbar_alert_bg/frame_" + frame, x, y, size, size);
        UiText.centered(g, font, Integer.toString(amount), x - 6, y, size + 12, size, color, false);
    }
    private static String glowKind(MenuTab tab) { return tab == MenuTab.DECISIONS ? "decisions" : "production"; }
    public static float glowBlend(MenuTab tab) { return blend(glowKind(tab)); }
    static float blend(String key) {
        Long shown = GLOW_SHOWN.get(key);
        if (shown == null) return 0;
        float cycle = Math.floorMod(net.minecraft.util.Util.getMillis() - shown, 2000L) / 1000f;
        return cycle < 1 ? cycle : 2 - cycle;
    }
    static void showGlow(String key, boolean shown) {
        if (shown) GLOW_SHOWN.putIfAbsent(key, net.minecraft.util.Util.getMillis());
        else GLOW_SHOWN.remove(key);
    }
    static void glow(GuiGraphicsExtractor g, String key, String path, int x, int y) {
        var glow = GLOWS.get(key);
        if (glow != null && !glow.path().equals(path)) { Minecraft.getInstance().getTextureManager().release(glow.id()); GLOWS.remove(key); }
        if (!GLOWS.containsKey(key)) GLOWS.put(key, loadGlow(key, path));
        glow = GLOWS.get(key);
        if (glow == null) return;
        int step = Math.round(blend(key) * 255);
        if (glow.step()[0] != step) {
            var pixels = glow.texture().getPixels();
            for (int i = 0; i < glow.first().length; i++) pixels.setPixel(i % glow.width(), i / glow.width(), blendTexel(glow.first()[i], glow.second()[i], step));
            glow.texture().upload();
            glow.step()[0] = step;
        }
        g.blit(glow.id(), x, y, x + glow.width(), y + glow.height(), 0, 1, 0, 1);
    }
    public static int blendTexel(int from, int to, int step) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8)
            out |= ((from >>> shift & 0xFF) * (255 - step) + (to >>> shift & 0xFF) * step + 127) / 255 << shift;
        return out;
    }
    private static Glow loadGlow(String key, String path) {
        var manager = Minecraft.getInstance().getResourceManager();
        int[][] frames = new int[2][];
        int width = 0, height = 0;
        for (int frame = 0; frame < 2; frame++) {
            var resource = manager.getResource(Identifier.parse("hoi:textures/gui/" + path + "/frame_" + frame + ".png"));
            if (resource.isEmpty()) return null;
            try (var input = resource.get().open(); var image = com.mojang.blaze3d.platform.NativeImage.read(input)) {
                if (frame > 0 && (image.getWidth() != width || image.getHeight() != height)) return null;
                width = image.getWidth(); height = image.getHeight();
                frames[frame] = new int[width * height];
                for (int i = 0; i < frames[frame].length; i++) frames[frame][i] = image.getPixel(i % width, i / width);
            } catch (java.io.IOException failure) {
                return null;
            }
        }
        var image = new com.mojang.blaze3d.platform.NativeImage(width, height, false);
        net.minecraft.client.renderer.texture.DynamicTexture texture;
        try {
            texture = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "HOI menu glow " + key, image);
        } catch (RuntimeException | Error failure) {
            image.close();
            throw failure;
        }
        var id = Identifier.fromNamespaceAndPath("hoi", "menu_glow/" + key);
        try {
            Minecraft.getInstance().getTextureManager().register(id, texture);
        } catch (RuntimeException | Error failure) {
            texture.close();
            throw failure;
        }
        return new Glow(id, path, frames[0], frames[1], width, height, texture, new int[]{-1});
    }
    static String decisionCountry(String country) {
        return country == null || country.isBlank() ? dev.hoi.client.ClientCampaignHud.country() : country;
    }
    static List<CountryHud.DecisionAlerts.Item> trackedDecisions(CountryHud.DecisionAlerts alerts, String country) {
        var preferences = dev.hoi.client.screen.decision.DecisionPreferences.current();
        String owner = decisionCountry(country);
        return alerts.available().stream().filter(item -> preferences.tracked(owner, item.id())).toList();
    }
    public static boolean added(MenuTab tab, CountryHud hud) {
        if (tab == MenuTab.DECISIONS && hud.decisionAlerts() != null)
            return hud.decisionAlerts().timeouts().stream().anyMatch(item -> item.glow() && !seenDecisions.contains(item.id()));
        if (tab == MenuTab.PRODUCTION && hud.unlockedEquipment() != null) {
            if (seenUnlocked == null) seenUnlocked = hud.unlockedEquipment();
            return hud.unlockedEquipment() > seenUnlocked;
        }
        return false;
    }
    private static void seen(MenuTab tab, CountryHud hud) {
        if (tab == MenuTab.DECISIONS && hud.decisionAlerts() != null) {
            seenDecisions.clear();
            hud.decisionAlerts().timeouts().stream().filter(CountryHud.DecisionAlerts.Item::glow).forEach(item -> seenDecisions.add(item.id()));
        }
        if (tab == MenuTab.PRODUCTION && hud.unlockedEquipment() != null) seenUnlocked = hud.unlockedEquipment();
    }
    public static String decisionTooltip(CountryHud hud, String country) {
        var alerts = hud.decisionAlerts();
        if (alerts == null) return MenuTab.DECISIONS.label();
        var texts = alerts.texts();
        var text = new StringBuilder("§Y").append(texts.getOrDefault("TOPBAR_DECISIONVIEW", MenuTab.DECISIONS.label())).append("§!");
        var sections = new StringBuilder();
        if (!alerts.timeouts().isEmpty()) {
            var list = alerts.timeouts().stream().map(item -> fill(texts.getOrDefault("TOPBAR_TIMEOUT_ITEM_LOC", "$NAME$"), java.util.Map.of("NAME", item.name(), "DAYS", Integer.toString(item.days())))).toList();
            sections.append(fill(texts.getOrDefault("TOPBAR_DECISIONS_TIMEOUT_DESC", ""), java.util.Map.of("AMOUNT", Integer.toString(list.size()), "LIST", String.join("\n", list))));
        }
        var tracked = trackedDecisions(alerts, country);
        if (!tracked.isEmpty())
            sections.append(fill(texts.getOrDefault("TOPBAR_DECISIONS_CAN_TAKE_DESC", ""), java.util.Map.of("AMOUNT", Integer.toString(tracked.size()), "LIST", String.join("\n", tracked.stream().map(CountryHud.DecisionAlerts.Item::name).filter(name -> !name.isEmpty()).toList()))));
        if (!sections.isEmpty()) text.append("\n\n").append(sections);
        return ProtocolTooltip.delayed(text.toString(), "\n", (texts.getOrDefault("TOPBAR_DECISIONVIEW_DESC", "") + "\n" + texts.getOrDefault("TOPBAR_DECISIONS_DESC", "")).strip());
    }
    private static void muteDecisions(CountryHud hud, String country) {
        var alerts = hud.decisionAlerts();
        if (alerts == null || alerts.available().isEmpty()) return;
        AudioUiSounds.play("ui.click");
        dev.hoi.client.screen.decision.DecisionPreferences.current().mute(decisionCountry(country), alerts.available().stream().map(CountryHud.DecisionAlerts.Item::id).toList());
    }
    static String fill(String template, java.util.Map<String, String> values) {
        var matcher = java.util.regex.Pattern.compile("\\$([A-Za-z_]+)(\\|[^$]*)?\\$").matcher(template);
        var out = new StringBuilder();
        while (matcher.find()) {
            String value = values.get(matcher.group(1)), format = matcher.group(2) == null ? "" : matcher.group(2);
            char color = 0;
            for (char c : format.toCharArray()) if ("HYRG".indexOf(c) >= 0) { color = c; break; }
            String replacement = value == null ? matcher.group() : color == 0 ? value : "§" + color + value + "§!";
            matcher.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }
}
