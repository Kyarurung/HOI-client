package dev.hoi.client.screen.industry;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiPanelButton;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.industry.IndustryEquipmentDesigns;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.industry.IndustryTankDesigner;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import static dev.hoi.protocol.industry.IndustryPayloads.Action.*;

final class IndustryVariantWindow {
    private static final int WIDTH = 545, HEIGHT = 416, ROWS = 5;
    private static final double ROW_CENTER = 256.5, ROW_STEP = 19.7;
    private static final int SCREEN_TEXT = 0xFF13170E, UNAVAILABLE = 0xC5C5C5;
    private static final String CONTROLS = "production/design/controls/";
    private static final int[][] SLOTS = {{30, 80}, {30, 150}, {409, 80}, {409, 150}};
    private static final String[] LINES = {"topleft", "bottomleft", "topright", "bottomright"};
    private static final int[][] LINE_AT = {{102, 44}, {102, 34}, {-107, 44}, {-112, 34}};
    private record Save(boolean rename, int experience, boolean enabled, String tooltip) {}
    private final IndustryScreen screen;
    private final String team;
    private final boolean outdated;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private EditBox name;
    private UiPanelButton save;
    private Save state;
    private UiScrollBar bar;
    private double moveX, moveY, grabX, grabY;
    private boolean moving, scrolling;
    private int scroll;
    IndustryVariantWindow(IndustryScreen screen, IndustryTankDesigner opened) {
        this.screen = screen;
        team = team(opened);
        outdated = outdated(opened);
    }
    private static String team(IndustryTankDesigner design) {
        return design.designTeam() == null || design.designTeam().assigned() == null ? "" : design.designTeam().assigned().id();
    }
    private static boolean outdated(IndustryTankDesigner design) { return design.designTeam() != null && design.designTeam().outdated(); }
    static int slot(String upgrade) {
        return switch (upgrade) {
            case "tank_armor_upgrade", "plane_reliability_upgrade" -> 0;
            case "tank_reliability_upgrade", "plane_range_upgrade", "cv_plane_range_upgrade" -> 1;
            default -> upgrade.endsWith("_engine_upgrade") ? 3 : 2;
        };
    }
    private double left() { return screen.width / 2.0 - 150 * screen.productionScale(); }
    private double top() { return screen.height / 2.0 - 250 * screen.productionScale(); }
    private UiMenuStyle.Frame frame() {
        float scale = screen.productionScale();
        double x = Math.clamp(left() + moveX, 0, Math.max(0, screen.width - WIDTH * scale));
        double y = Math.clamp(top() + moveY, screen.hudBottom(), Math.max(screen.hudBottom(), screen.height - 40 * scale));
        return new UiMenuStyle.Frame((float) x, (float) y, scale);
    }
    private static boolean inside(UiMenuStyle.Frame at, double x, double y, double px, double py, double w, double h) {
        return x >= at.x(px) && x < at.x(px + w) && y >= at.y(py) && y < at.y(py + h);
    }
    boolean contains(double x, double y) { return inside(frame(), x, y, 0, 0, WIDTH, HEIGHT); }
    boolean typing() { return name != null && screen.getFocused() == name; }
    List<AbstractWidget> widgets() { return widgets; }
    void init() {
        var design = screen.view().tankDesigner();
        var at = frame();
        int first = screen.children().size();
        screen.overlay(at.ix(0), at.iy(0), at.len(WIDTH), at.len(HEIGHT));
        screen.addRenderableWidget(UiMenuStyle.close("파생형 제작 창 닫기", "menu/close", at.x(503), at.y(9), at.size(32), at.size(33), () -> screen.send(TANK_CLOSE, "", "", 0)));
        for (var upgrade : design.upgrades()) {
            int[] place = SLOTS[slot(upgrade.id())];
            step(at, upgrade, false, place[0] + 6, place[1] + 30);
            step(at, upgrade, true, place[0] + 68, place[1] + 30);
        }
        if (name == null) {
            name = new EditBox(UiNativeFont.HOI_18MBS.font(), 0, 0, 1, 10, Component.literal("파생형 이름"));
            name.setBordered(false);
            name.setMaxLength(80);
            name.setValue(design.name());
            name.moveCursorToStart(false);
        }
        name.setPosition(at.ix(133), Math.round(at.y(63) - 4.5f));
        name.setWidth(at.len(284));
        screen.addRenderableWidget(name);
        var organizations = design.designTeam();
        boolean refit = outdated(design);
        var upgrade = screen.sourceButton("최신 특성으로 개량", at, 25, 365, 30, 30, () -> screen.send(TANK_DESIGN_TEAM_UPGRADE, "", "", 0),
                (g, self) -> at.art(g, CONTROLS + (refit ? "upgrade" : "upgrade_disabled"), 25, 365));
        upgrade.active &= refit;
        upgrade.setTooltip(Tooltips.createExact(organizations == null ? "" : organizations.upgradeTooltip()));
        screen.designTeamButton("파생형 군수산업체", at.ix(65), at.iy(345), at.len(63), g -> {
            if (organizations != null && organizations.assigned() != null) UiAssets.drawContent(g, organizations.assigned().icon(), at.ix(65), at.iy(345), at.len(63), at.len(63));
            else at.art(g, manufacturer(design) + (organizations == null || organizations.choices().isEmpty() ? "_disabled" : ""), 65, 345);
        });
        save = screen.sourceButton("파생형 저장", at, 403, 361, 123, 36, () -> screen.send(TANK_SAVE, name.getValue().isBlank() ? design.name() : name.getValue(), "", 0),
                (g, self) -> drawSave(g, at));
        state = null;
        refreshSave();
        widgets.clear();
        for (var child : screen.children().subList(first, screen.children().size())) if (child instanceof AbstractWidget widget) widgets.add(widget);
    }
    private void step(UiMenuStyle.Frame at, IndustryTankDesigner.Upgrade upgrade, boolean increase, int x, int y) {
        boolean enabled = increase ? upgrade.level() < upgrade.maximum() : upgrade.level() > 0;
        var button = screen.sourceButton(upgrade.name() + (increase ? " 증가" : " 감소"), at, x, y, 33, 33, () -> screen.changeUpgrade(upgrade, increase),
                (g, self) -> image(g, at, CONTROLS + (increase ? "increase" : "decrease"), x, y, enabled));
        button.active &= enabled;
        button.setTooltip(Tooltips.createExact(ProtocolTooltip.delayed("§e" + upgrade.name() + "§r\n\n" + IndustryScreen.upgradeClicks(increase), "\n\n", upgrade.description())));
    }
    private String manufacturer(IndustryTankDesigner design) {
        return switch (screen.equipmentGroup(design.chassis())) {
            case "armor" -> "production/tank/manufacturer";
            case "air" -> CONTROLS + "air_manufacturer";
            case "navy" -> CONTROLS + "navy_manufacturer";
            default -> CONTROLS + "army_manufacturer";
        };
    }
    private static void image(GuiGraphicsExtractor g, UiMenuStyle.Frame at, String path, double x, double y, boolean colored) {
        if (colored) { at.art(g, path, x, y); return; }
        int[] size = UiAssets.imageSize(path);
        g.pose().pushMatrix();
        g.pose().translate(at.x(x), at.y(y));
        g.pose().scale(at.scale());
        UiAssets.drawGrayscale(g, path, 0, 0, size[0], size[1]);
        g.pose().popMatrix();
    }
    private void refreshSave() {
        var design = screen.view().tankDesigner();
        boolean teamChanged = !team(design).equals(team) || outdated && !outdated(design);
        boolean renamed = !name.getValue().isBlank() && !name.getValue().equals(design.name());
        Save next;
        if (design.experience() <= 0 && (renamed || design.variant() && !teamChanged)) next = new Save(true, 0, renamed, renamed ? "" : "DESIGNER_NO_CHANGES");
        else {
            boolean changed = design.experience() > 0 || teamChanged;
            Double available = screen.branchExperience(design.branch());
            boolean affordable = available != null && available >= design.experience();
            next = new Save(false, design.experience(), changed && affordable, !changed ? "DESIGNER_NO_CHANGES" : affordable ? "" : "DESIGNER_EXPENSIVE");
        }
        if (!next.equals(state)) {
            state = next;
            save.setTooltip(Tooltips.createExact(next.tooltip().isEmpty() ? "" : IndustryEquipmentDesigns.tooltip(next.tooltip())));
        }
        save.active = next.enabled() && !screen.waiting();
    }
    private void experience(GuiGraphicsExtractor g, UiMenuStyle.Frame at, Component text, double center, double middle, double gap, boolean colored) {
        String icon = "hud/" + screen.view().tankDesigner().branch() + "_experience";
        double size = UiAssets.imageSize(icon)[0], length = UiNativeFont.HOI_18MBS.font().width(text) / at.scale(), left = center - (size + gap + length) / 2;
        image(g, at, icon, left, middle - size / 2, colored);
        screen.tradeText(g, UiNativeFont.HOI_18MBS.font(), at, text, left + size + gap, middle, length + 1, UiMenuStyle.TEXT, -1);
    }
    private void drawSave(GuiGraphicsExtractor g, UiMenuStyle.Frame at) {
        String button = "commander/commands/button_123x34/atlas";
        double middle = 361 + UiAssets.visibleCenter(button);
        image(g, at, button, 403, 361, state.enabled());
        if (state.rename()) { screen.tradeText(g, UiNativeFont.HOI_18MBS.font(), at, Component.literal(IndustryEquipmentDesigns.tooltip("DESIGNER_RENAME")), 403, middle, 123, UiMenuStyle.BUTTON, 0); return; }
        String[] caption = IndustryEquipmentDesigns.tooltip("DESIGNER_" + screen.view().tankDesigner().branch().toUpperCase(Locale.ROOT) + "_SAVE").replaceFirst("£\\S+\\s*", "").split("\\$VALUE[^$]*\\$", -1);
        var text = Component.literal(caption[0]).withColor(UiMenuStyle.BUTTON).append(Component.literal(Integer.toString(state.experience())).withColor(state.enabled() ? Tooltips.GOLD : UNAVAILABLE)).append(caption[1]);
        experience(g, at, text, 464.5, middle, 2, state.enabled());
    }
    void extract(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var design = screen.view().tankDesigner();
        var at = frame();
        g.nextStratum();
        at.art(g, CONTROLS + "variant_panel", 0, 0);
        UiMenuStyle.title(g, UiNativeFont.HOI_36HEADER.font(), at, IndustryEquipmentDesigns.tooltip("DESIGNER_CREATE_VARIANT"), 30, 27.5, 250, -1, UiMenuStyle.TEXT);
        String national = design.texture() + "_" + screen.view().country().toLowerCase(Locale.ROOT), picture = UiAssets.imageSize(national)[0] > 0 ? national : design.texture();
        int[] size = UiAssets.imageSize(picture);
        at.art(g, picture, 272.5 - size[0] / 2.0, 160.5 - size[1] / 2.0);
        for (var upgrade : design.upgrades()) {
            int slot = slot(upgrade.id());
            at.art(g, CONTROLS + "variant_line_" + LINES[slot], SLOTS[slot][0] + LINE_AT[slot][0], SLOTS[slot][1] + LINE_AT[slot][1]);
        }
        for (var upgrade : design.upgrades()) {
            int[] place = SLOTS[slot(upgrade.id())];
            at.art(g, CONTROLS + "variant_entry", place[0] + 18, place[1] + 32);
            screen.tradeText(g, UiNativeFont.HOI_18MBS.font(), at, Component.literal(upgrade.name()), place[0] - 27, place[1] + 17, 160, UiMenuStyle.TEXT, 0);
            UiMenuStyle.source(g, UiNativeFont.HOI_18MBS, at, Component.literal(Integer.toString(upgrade.level())), place[0] + 39, place[1] + 38, 30, 0, UiMenuStyle.TEXT);
            String tooltip = ProtocolTooltip.delayed("§e" + upgrade.name(), "\n\n", upgrade.description());
            tip(at, tooltip, place[0], place[1] + 7, 106, 20);
            tip(at, tooltip, place[0] + 39, place[1] + 30, 29, 33);
        }
        stats(g, at, design);
        screen.tradeText(g, UiNativeFont.HOI_18MBS.font(), at, Component.literal(UiCommandLabels.text("INDUSTRIAL_ORG_LIST_WINDOW_TITLE", "군수산업체")), 135, 377, 160, UiMenuStyle.TEXT, -1);
        at.art(g, "commander/commands/generic_box_smallest/atlas", 305, 366);
        Double available = screen.branchExperience(design.branch());
        experience(g, at, Component.literal(available == null ? "—" : IndustryScreen.integer(available)), 340, 379, 4, true);
        tip(at, IndustryEquipmentDesigns.tooltip("CURRENT_EXPERIENCE"), 305, 366, 70, 26);
        refreshSave();
        for (var widget : widgets) widget.extractRenderState(g, mx, my, delta);
    }
    private void tip(UiMenuStyle.Frame at, String text, double x, double y, double w, double h) { screen.productionTip(text, at.ix(x), at.iy(y), at.len(w), at.len(h)); }
    private void stats(GuiGraphicsExtractor g, UiMenuStyle.Frame at, IndustryTankDesigner design) {
        var font = UiNativeFont.TYPEWRITER16.font();
        var stats = design.stats().stream().filter(stat -> stat.change() != 0).toList();
        int lines = (stats.size() + 1) / 2;
        bar = new UiScrollBar(at.ix(511), at.iy(ROW_CENTER - ROW_STEP / 2), at.iy(ROW_CENTER + ROW_STEP * (ROWS - .5)), ROWS, lines);
        scroll = Math.clamp(scroll, 0, bar.maximum());
        bar.draw(g, scroll);
        for (int i = scroll * 2; i < Math.min(stats.size(), (scroll + ROWS) * 2); i++) {
            var stat = stats.get(i);
            double left = i % 2 == 0 ? 20 : 278, edge = i % 2 == 0 ? 266 : bar.maximum() > 0 ? 508 : 524, center = ROW_CENTER + ROW_STEP * (i / 2 - scroll), right = edge;
            if (Math.abs(stat.change()) > .001) {
                boolean beneficial = IndustryEquipmentDesigns.beneficial(stat.id(), stat.change());
                String arrow = stat.change() > 0 ? beneficial ? CONTROLS + "stat_increase" : "keywords/source/decrease_reversed_texticon" : "keywords/source/" + (beneficial ? "increase_reversed" : "decrease") + "_texticon";
                int[] size = UiAssets.imageSize(arrow);
                right -= size[0];
                at.art(g, arrow, right, center - size[1] / 2.0);
                right -= 2;
            }
            String value = IndustryEquipmentDesigns.statValue(stat, stat.value());
            double length = font.width(value) / at.scale();
            text(g, at, value, right - length, center, length + 1);
            text(g, at, IndustryEquipmentDesigns.statCaption(stat.id(), stat.name()), left, center, right - length - 6 - left);
            tip(at, IndustryEquipmentDesigns.statTooltip(stat), left, center - ROW_STEP / 2, edge - left, ROW_STEP);
        }
    }
    private void text(GuiGraphicsExtractor g, UiMenuStyle.Frame at, String value, double left, double center, double width) {
        var font = UiNativeFont.TYPEWRITER16.font();
        UiText.marquee(g, font, value, at.x(left), UiText.centeredY(font, value, at.y(center) - font.lineHeight / 2f, font.lineHeight, 1), at.size(width), 1, SCREEN_TEXT, false, -1);
    }
    boolean click(MouseButtonEvent event, boolean twice) {
        boolean primary = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
        for (var widget : List.copyOf(widgets)) {
            if (event.x() < widget.getX() || event.x() >= widget.getRight() || event.y() < widget.getY() || event.y() >= widget.getBottom()) continue;
            if (widget.mouseClicked(event, twice)) {
                screen.setFocused(screen.children().contains(widget) ? widget : null);
                screen.setDragging(primary);
            }
            return true;
        }
        if (!primary) return true;
        if (bar != null && bar.contains(event.x(), event.y())) {
            scrolling = !bar.arrow(event.y());
            scroll = scrolling ? bar.offset(event.y()) : bar.step(event.y(), scroll, 1);
            return true;
        }
        var at = frame();
        boolean box = inside(at, event.x(), event.y(), 125, 49, 300, 32);
        screen.setFocused(box ? name : null);
        if (!box) {
            moving = true;
            grabX = event.x() - at.x(0);
            grabY = event.y() - at.y(0);
        }
        return true;
    }
    boolean drag(MouseButtonEvent event) {
        if (scrolling) scroll = bar.offset(event.y());
        else if (moving) {
            moveX = event.x() - grabX - left();
            moveY = event.y() - grabY - top();
            screen.rebuildWidgets();
        }
        return scrolling || moving;
    }
    boolean release() {
        boolean held = scrolling || moving;
        scrolling = moving = false;
        return held;
    }
    void scroll(double vertical) { scroll -= (int) vertical; }
}
