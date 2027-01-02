package dev.hoi.client.screen.agency;

import dev.hoi.client.ui.UiGlow;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiPanelButton;
import dev.hoi.client.ui.UiSpriteMotion;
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
        var font = dev.hoi.client.ui.UiNativeFont.VCR02_14.font();
        boolean completed = item.progress() >= 1;
        if (running) UiGlow.draw(g, "agency/upgrade/" + item.id(), "agency/ui/glow", entry.x(23), entry.y(-40), entry.size(141), entry.size(115));
        entry.art(g, "agency/ui/" + (completed ? "completed" : running || item.enabled() ? "available" : "unavailable"), 10, 24);
        if (completed || running) UiSpriteMotion.draw(g, completed ? UiSpriteMotion.COMPLETED : UiSpriteMotion.UPGRADE_CURRENT, "agency/ui/completed", entry.x(10), entry.y(24), entry.size(168), entry.size(50));
        entry.art(g, "agency/frames/" + shape() + "_" + (completed ? "completed" : "unavailable"), 10, -22);
        entry.art(g, item.texture(), 10, -22);
        if (item.factories() > 0) {
            entry.art(g, "construction/summary/civilian_factory", 178, 35, 21.6, 18.4);
            UiMenuStyle.text(g, font, entry, Component.literal(Integer.toString(item.factories())), 170, 60, 40, 0, Boolean.FALSE.equals(item.factoriesAvailable()) ? 0xFFFF3232 : 0xFFE0E3DD);
        }
        int stages = AgencyScreen.upgradeStages(item), level = AgencyScreen.upgradeLevel(item);
        for (int i = 0; stages > 1 && i < stages; i++)
            entry.art(g, i < level ? "agency/stage_complete" : "agency/stage_empty", 90 - stages * 6.5 + i * 13, 63, 22.4, 22.4);
        if (running && stages > 1 && level < stages) entry.art(g, UiGlow.step("effect/agency_upgrade", 12), 90 - stages * 6.5 + level * 13 + 5.7, 68.7, 11.7, 11.7);
        var title = Component.literal(item.title());
        if (Tooltips.split(font, title, entry.len(160)).size() > 1) UiText.centeredSingleLine(g, font, title, entry.ix(14), entry.iy(34), entry.len(160), entry.len(36), 0xFFE0E3DD);
        else UiText.centered(g, font, title, entry.ix(14), entry.iy(34), entry.len(160), entry.len(36), 0xFFE0E3DD);
    }
}
