package dev.hoi.client.screen.agency;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiPanelButton;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.agency.AgencyView.Item;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class AgencyUpgradeButton extends UiPanelButton {
    private final Item item;
    private final UiMenuStyle.Frame entry;
    private final boolean running;
    AgencyUpgradeButton(Item item, UiMenuStyle.Frame entry, boolean running, Runnable action) {
        super(item.title(), entry.ix(10), entry.iy(-22), entry.len(168), entry.len(96), action);
        this.item = item; this.entry = entry; this.running = running;
        int category = AgencyScreen.upgradeCategory(item);
        sound("ui.agency." + (category == 0 ? "intel" : category == 1 ? "defense" : category == 2 ? "operations" : category == 3 ? "training" : "cryptology"));
    }
    Item item() { return item; }
    private String shape() {
        if (item.texture().startsWith("agency/unique_")) return "star";
        return switch (AgencyScreen.upgradeCategory(item)) {
            case 1 -> "triangle";
            case 3 -> "circle";
            case 4 -> "octagon";
            default -> item.texture().equals("agency/humint") ? "circle" : item.texture().equals("agency/sigint") ? "octagon" : "diamond";
        };
    }
    @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {
        if (item.enabled()) super.playDownSound(manager);
    }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var font = Minecraft.getInstance().font;
        boolean completed = item.progress() >= 1;
        if (running) {
            long time = net.minecraft.util.Util.getMillis();
            int next = Math.round(255 * (time % 1000) / 1000f), shown = (int)(time / 1000 % 3);
            for (int i = 0; i < 2; i++) UiAssets.drawExact(g, "agency/ui/glow/frame_" + (shown + i) % 3, entry.x(23), entry.y(-40), entry.size(141), entry.size(115), (i == 0 ? 255 - next : next) << 24 | 0xFFFFFF);
        }
        entry.art(g, "agency/ui/" + (completed ? "completed" : running || item.enabled() ? "available" : "unavailable"), 10, 24);
        entry.art(g, "agency/frames/" + shape() + "_" + (completed ? "completed" : "unavailable"), 10, -22);
        entry.art(g, item.texture(), 10, -22);
        if (item.factories() > 0) {
            entry.art(g, "construction/summary/civilian_factory", 178, 35, 21.6, 18.4);
            UiMenuStyle.text(g, font, entry, Component.literal(Integer.toString(item.factories())), 170, 60, 40, 0, Boolean.FALSE.equals(item.factoriesAvailable()) ? 0xFFFF3232 : 0xFFE0E3DD);
        }
        int stages = AgencyScreen.upgradeStages(item), level = AgencyScreen.upgradeLevel(item);
        for (int i = 0; stages > 1 && i < stages; i++)
            entry.art(g, i < level ? "agency/stage_complete" : "agency/stage_empty", 90 - stages * 6.5 + i * 13, 63, 22.4, 22.4);
        var lines = Tooltips.split(font, Component.literal(item.title()), entry.len(160));
        if (lines.size() == 2 && entry.len(36) >= 18)
            for (int i = 0; i < 2; i++) UiText.marquee(g, font, lines.get(i), entry.x(14), UiText.middleY(entry.y(43 + 18 * i), 1), entry.size(160), 1, 0xFFE0E3DD, true, 0);
        else UiText.centered(g, font, item.title(), entry.ix(14), entry.iy(34), entry.len(160), entry.len(36), 0xFFE0E3DD);
    }
}
