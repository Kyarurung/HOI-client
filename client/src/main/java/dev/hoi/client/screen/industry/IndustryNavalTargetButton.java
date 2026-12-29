package dev.hoi.client.screen.industry;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.map.commander.CommanderInsigniaWindow;
import dev.hoi.client.ui.*;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.industry.IndustryView.NavalTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class IndustryNavalTargetButton extends UiPanelButton {
    private static final String ENTRY = "production/deployment/entry";
    private final NavalTarget target;
    private final UiMenuStyle.Frame row;
    private final int from, to;
    private final Runnable locate;
    IndustryNavalTargetButton(NavalTarget target, UiMenuStyle.Frame row, int from, int to, Runnable choose, Runnable locate) {
        super(target.name(), row.ix(0), row.iy(0), row.len(335), row.len(35), choose);
        this.target = target; this.row = row; this.from = from; this.to = to; this.locate = locate;
        setTooltip(Tooltips.createExact(IndustryNavalDeployment.tooltip(target)));
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !isMouseOver(event.x(), event.y()) || target.port().isEmpty()) return super.mouseClicked(event, twice);
        if (active) { playDownSound(Minecraft.getInstance().getSoundManager()); locate.run(); }
        return true;
    }
    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        double middle = UiAssets.visibleCenter(ENTRY);
        g.enableScissor(row.ix(0), from, row.ix(335), to);
        row.art(g, ENTRY, 0, 0);
        if (target.fleet()) shield(g, target, row.x(2), row.y(2), row.scale());
        else {
            String icon = "production/deployment/" + (target.id().isEmpty() ? "theater" : "port");
            row.art(g, icon, 3, middle - UiAssets.visibleCenter(icon));
        }
        text(g, Tooltips.officerText(target.fleet() || target.id().isEmpty() ? target.name() : target.name() + " (§e" + target.level() + "§r)"), 39, middle, 280);
        g.disableScissor();
    }
    static void shield(GuiGraphicsExtractor g, NavalTarget fleet, float x, float y, float scale) {
        if (fleet.insignia() != null && fleet.color() != null) UiAssets.drawExact(g, CommanderInsigniaWindow.fleetShield(fleet.insignia()), x, y, 33 * scale, 32 * scale, CommanderInsigniaWindow.fleetTint(fleet.insignia(), fleet.color()));
    }
    private void text(GuiGraphicsExtractor g, Component value, double x, double middle, double width) {
        UiMenuStyle.text(g, Minecraft.getInstance().font, row, value, x, middle, width, 0, UiMenuStyle.TEXT);
    }
}
