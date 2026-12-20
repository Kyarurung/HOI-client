package dev.hoi.client.screen.decision;

import dev.hoi.protocol.decision.DecisionPanelView;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DecisionPanelPlacementTest {
    private static final DecisionPanel.Rect SCREEN = new DecisionPanel.Rect(0, 0, 1920, 1080);
    private static DecisionPanelView.Layout layout(Double x, Double y, String orientation, String origo, Boolean center, String sound) {
        return new DecisionPanelView.Layout(x, y, null, null, orientation, center, null, null, null, null, null, null, origo, null, null, null, sound, null);
    }
    private static DecisionPanel.Hit hit(int x, int y, int width, int height, String sound) {
        return new DecisionPanel.Hit("plp_focus_select_button", "", "", x, y, width, height, "plp_focus_select_button@1", true, layout(0.0, 0.0, null, null, null, sound));
    }
    @Test void windowsUseTheirSourceCornerOrTheScreenMiddle() {
        assertEquals(new DecisionPanel.Rect(550, 100, 857, 715), DecisionPanel.placed(layout(550.0, 100.0, null, null, null, null), SCREEN, 857, 715));
        assertEquals(new DecisionPanel.Rect(720, 379, 480, 322), DecisionPanel.placed(layout(0.0, 0.0, "center", "center", null, null), SCREEN, 480, 322));
        assertEquals(new DecisionPanel.Rect(720, 379, 480, 322), DecisionPanel.placed(layout(-240.0, -161.0, "center", null, null, null), SCREEN, 480, 322));
        assertEquals(new DecisionPanel.Rect(1910, 1060, 10, 20), DecisionPanel.placed(layout(0.0, 0.0, "lower_right", "lower_right", null, null), SCREEN, 10, 20));
        assertEquals(new DecisionPanel.Rect(-5, -10, 10, 20), DecisionPanel.placed(layout(0.0, 0.0, null, null, true, null), SCREEN, 10, 20));
    }
    @Test void rowsCutByTheScrollAreaKeepOnlyTheirVisiblePart() {
        var area = new DecisionPanel.Area(null, 10, 20, 100, 60);
        var half = DecisionPanelWindows.inside(hit(30, 10, 40, 20, null), area);
        assertEquals(java.util.List.of(30, 20, 40, 10), java.util.List.of(half.x(), half.y(), half.width(), half.height()));
        assertEquals("plp_focus_select_button@1", half.button());
        assertEquals(hit(30, 40, 40, 20, null), DecisionPanelWindows.inside(hit(30, 40, 40, 20, null), area));
        assertNull(DecisionPanelWindows.inside(hit(30, 0, 40, 20, null), area));
        assertNull(DecisionPanelWindows.inside(hit(30, 80, 40, 20, null), area));
        assertNull(DecisionPanelWindows.inside(hit(110, 30, 40, 20, null), area));
    }
    @Test void closingButtonsPlayTheirOwnSourceSound() {
        assertEquals("ui.close", hit(0, 0, 1, 1, "click_close").sound());
        assertEquals("ui.click", hit(0, 0, 1, 1, "click_default").sound());
        assertEquals("ui.click", hit(0, 0, 1, 1, null).sound());
    }
    @Test void openedWindowsPlayTheSoundNamedByTheirSource() {
        assertEquals("ui.window_open", DecisionPanelWindows.openSound(new DecisionPanelView.Window(true, true, "menu_open_window")));
        assertEquals("", DecisionPanelWindows.openSound(new DecisionPanelView.Window(true, false, null)));
        assertEquals("", DecisionPanelWindows.openSound(null));
    }
}
