package dev.hoi.client.map.commander;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderBattlePayloads.*;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CommanderBattleTactics extends CommanderBattleWindow {
    static final int WIDTH = 392, HEIGHT = 613;
    private static final int ENTRY = 94, TOP = 125;
    private static final String[] ICONS = {"attack", "defend", "width", "speed", "attacker_org", "defender_org"};
    static final double[] ICON_X = {115, 210, 108, 222, 115, 178}, ICON_Y = {33, 33, 61, 61, 61, 61}, VALUE_X = {140, 235, 140, 247, 140, 203};
    static final double LOCK_X = 275, LOCK_OPAQUE_X = 27, CHANCE_RIGHT = 332;
    public static final int DIGITS = 11;
    private static final int[] UNDER_NAME = {1, 2, 0, 3}, OVER_NAME = {4, 5};
    private static final long CHANCE_SCALE = 100000;
    private final CommanderLandBattleWindow battle;
    private final Scroll list = new Scroll(366, ENTRY / 2);
    CommanderBattleTactics(CommanderLandBattleWindow battle) {
        super(Kind.LAND, battle.id(), WIDTH, HEIGHT, 0, 0);
        this.battle = battle;
        var frame = battle.frame();
        place(frame.x(CommanderLandBattleWindow.WIDTH + 4), frame.y(0));
    }
    @Override void close() {}
    @Override void render(GuiGraphicsExtractor g, Font font) {
        var land = battle.land();
        frame.tile(g, "commander/commands/tiled_window_1b_border/frame_0", 0, 0, WIDTH, HEIGHT, 64, UiMenuStyle.TILE);
        closeButton(g, "raids/gfx_closebutton_small/frame_0", 361, 5, 26, 26, land == null ? "" : land.label("CLOSE"));
        if (land == null) return;
        UiMenuStyle.title(g, font, frame, land.label("TACTICS_LIST_VIEW_TITLE"), 14, 18, 340, 0, UiMenuStyle.TEXT);
        text(g, font, land.phase(), 14, 52, 340, 0);
        hit(14, 42, 340, 20, land.label("TACTICS_CURRENT_PHASE_DESC"));
        float scale = UiText.scale(font);
        int lineY = frame.iy(66);
        for (var line : font.split(Tooltips.panelText(land.label("PREFERRED_TACTIC_DESC")), Math.max(1, (int) (frame.size(340) / scale)))) {
            UiText.marquee(g, font, line, frame.x(20), lineY, frame.size(340), scale, UiMenuStyle.TEXT, false, -1);
            lineY += Math.round(font.lineHeight * scale);
        }
        var rows = land.tactics();
        list.begin(g, new Box(13, TOP, 354, HEIGHT - TOP - 14), ENTRY * rows.size());
        for (int i = 0; i < rows.size(); i++) row(g, font, rows.get(i), TOP + ENTRY * i - list.offset);
        list.end(g);
    }
    private void row(GuiGraphicsExtractor g, Font font, TacticRow row, double y) {
        hit(13, y, 350, ENTRY, row.tooltip());
        entry(g, font, frame, y, !row.unlocked() ? 2 : row.attacking() ? 1 : 0, row.image(), true, row.name(), row.phase(), row.effects(), !row.unlocked());
        text(g, font, percent(row.chance()) + "%", 288, y + 41, 13 + CHANCE_RIGHT - 288, 1);
    }
    public static void entry(GuiGraphicsExtractor g, Font font, UiMenuStyle.Frame frame, double y, int background, String image, boolean offered, String name, String phase, List<String> effects, boolean locked) {
        frame.art(g, "tactic/ui/background/frame_" + background, 13, y);
        frame.art(g, image, 28, y + 33, offered);
        for (int i : UNDER_NAME) effect(g, font, frame, effects, i, y);
        UiMenuStyle.text(g, font, frame, Tooltips.panelText("§e" + name + "§r"), 27, y + 18, phase.isEmpty() ? 320 : 150, -1, UiMenuStyle.TEXT);
        if (locked) frame.art(g, "tactic/ui/locked/frame_0", 13 + LOCK_X, y + 50);
        if (!phase.isEmpty()) UiMenuStyle.text(g, font, frame, Tooltips.panelText(phase), 180, y + 18, 168, 1, UiMenuStyle.TEXT);
        for (int i : OVER_NAME) effect(g, font, frame, effects, i, y);
    }
    private static void effect(GuiGraphicsExtractor g, Font font, UiMenuStyle.Frame frame, List<String> effects, int i, double y) {
        if (i >= effects.size()) return;
        String icon = "tactic/ui/" + ICONS[i] + "/frame_0";
        frame.art(g, icon, 13 + ICON_X[i], y + ICON_Y[i]);
        if (shown(effects, i)) UiMenuStyle.number(g, font, frame, Tooltips.panelText(effects.get(i)), 13 + VALUE_X[i], y + ICON_Y[i] + UiAssets.visibleCenter(icon), DIGITS, UiMenuStyle.TEXT);
    }
    static boolean shown(List<String> effects, int i) {
        if (i != 2 && i != 4 || effects.size() <= 4) return true;
        boolean width = zero(effects.get(2)), organization = zero(effects.get(4));
        return i == 2 ? !width || organization : !organization;
    }
    private static boolean zero(String value) { return "0%".equals(value.replaceAll("§.", "")); }
    static long percent(double chance) { return (Math.round(chance * CHANCE_SCALE) + CHANCE_SCALE / 200) / (CHANCE_SCALE / 100); }
}
