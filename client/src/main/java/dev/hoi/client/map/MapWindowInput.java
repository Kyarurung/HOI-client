package dev.hoi.client.map;

import dev.hoi.client.map.agency.AgencyIdeologyWindow;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.map.commander.CommanderAirWingHud;
import dev.hoi.client.map.commander.CommanderBattleHud;
import dev.hoi.client.map.commander.CommanderCombatLogHud;
import dev.hoi.client.map.commander.CommanderForceWindow;
import dev.hoi.client.map.commander.CommanderInsigniaWindow;
import dev.hoi.client.map.commander.CommanderShipHud;
import dev.hoi.client.screen.commander.CommanderDivisionHud;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudVisibility;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

public final class MapWindowInput {
    private MapWindowInput() {}
    public static void register() {
        CommanderShipHud.register();
        CommanderAirWingHud.register();
        CommanderDivisionHud.register();
        CommanderCombatLogHud.register();
        CommanderBattleHud.register();
        CommanderForceWindow.register();
        CommanderInsigniaWindow.register();
        AgencyIdeologyWindow.register();
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!HudVisibility.own(screen)) return;
            ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> cursor(current) || !HudVisibility.open(event.x(), event.y()) || !click(event, false));
            ScreenMouseEvents.allowMouseDrag(screen).register((current, event, dx, dy) -> cursor(current) || !drag(event, dx, dy));
            ScreenMouseEvents.allowMouseRelease(screen).register((current, event) -> cursor(current) || !release(event));
            ScreenMouseEvents.allowMouseScroll(screen).register((current, x, y, horizontal, vertical) -> cursor(current) || !HudVisibility.open(x, y) || !scroll(x, y, horizontal, vertical));
        });
    }
    private static boolean cursor(Screen screen) { return (screen instanceof DialogStack stack ? stack.backdrop() : screen) instanceof MapCursor; }
    public static boolean click(MouseButtonEvent event, boolean twice) {
        return AgencyIdeologyWindow.click(event) || CommanderInsigniaWindow.click(event) || CommanderForceWindow.click(event) || CommanderBattleHud.click(event) || CommanderCombatLogHud.click(event) || CommanderDivisionHud.click(event, twice)
                || CommanderAirWingHud.click(event) || CommanderShipHud.click(event) || AgencyRaidHud.click(event, twice);
    }
    public static boolean drag(MouseButtonEvent event, double dx, double dy) {
        return AgencyIdeologyWindow.drag(event) || CommanderInsigniaWindow.drag(event) || CommanderForceWindow.drag(event) || CommanderBattleHud.drag(event) || CommanderCombatLogHud.drag(event) || CommanderDivisionHud.drag(event)
                || CommanderAirWingHud.drag(event) || CommanderShipHud.drag(event) || AgencyRaidHud.drag(event, dx, dy);
    }
    public static boolean release(MouseButtonEvent event) {
        return AgencyIdeologyWindow.release() || CommanderInsigniaWindow.release() || CommanderForceWindow.release() || CommanderBattleHud.release() || CommanderCombatLogHud.release() || CommanderDivisionHud.release()
                || CommanderAirWingHud.release() || CommanderShipHud.release() || AgencyRaidHud.release(event);
    }
    public static boolean scroll(double x, double y, double horizontal, double vertical) {
        return AgencyIdeologyWindow.covers(x, y) || CommanderInsigniaWindow.scroll(x, y, vertical) || CommanderForceWindow.scroll(x, y, vertical) || CommanderBattleHud.scroll(x, y, vertical) || CommanderCombatLogHud.scroll(x, y, vertical)
                || CommanderDivisionHud.scroll(x, y, vertical) || CommanderShipHud.scroll(x, y, vertical) || AgencyRaidHud.scroll(x, y, horizontal, vertical);
    }
}
