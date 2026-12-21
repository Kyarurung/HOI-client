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
        return new DecisionPanel.Hit("plp_focus_select_button", "", "", x, y, width, height, "plp_focus_select_button@1", true, layout(0.0, 0.0, null, null, null, sound), null);
    }
    @Test void windowsUseTheirSourceCornerOrTheScreenMiddle() {
        assertEquals(new DecisionPanel.Rect(550, 100, 857, 715), DecisionPanel.placed(layout(550.0, 100.0, null, null, null, null), SCREEN, 857, 715));
        assertEquals(new DecisionPanel.Rect(720, 379, 480, 322), DecisionPanel.placed(layout(0.0, 0.0, "center", "center", null, null), SCREEN, 480, 322));
        assertEquals(new DecisionPanel.Rect(720, 379, 480, 322), DecisionPanel.placed(layout(-240.0, -161.0, "center", null, null, null), SCREEN, 480, 322));
        assertEquals(new DecisionPanel.Rect(1910, 1060, 10, 20), DecisionPanel.placed(layout(0.0, 0.0, "lower_right", "lower_right", null, null), SCREEN, 10, 20));
        assertEquals(new DecisionPanel.Rect(-5, -10, 10, 20), DecisionPanel.placed(layout(0.0, 0.0, null, null, true, null), SCREEN, 10, 20));
    }
    @Test void rowsCutByTheScrollAreaKeepOnlyTheirVisiblePart() {
        var area = new DecisionPanel.Area(null, 10, 20, 100, 60, 10, 20);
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
        assertEquals("ui.page_flip", hit(0, 0, 1, 1, "tno_page_flip").sound());
    }
    @Test void delayedPartsFollowTheEngineSeparatorAfterTheDelay() {
        var layout = layout(0.0, 0.0, null, null, null, null);
        String mark = dev.hoi.protocol.ProtocolTooltip.DELAYED;
        assertEquals("요약" + mark + "\n--------------\n이유", new DecisionPanel.Hit("a", "요약", "이유", 0, 0, 1, 1, "", false, layout, null).tooltip());
        assertEquals(mark + "이유", new DecisionPanel.Hit("a", "", "이유", 0, 0, 1, 1, "", false, layout, null).tooltip());
        assertEquals("요약", new DecisionPanel.Hit("a", "요약", "", 0, 0, 1, 1, "", false, layout, null).tooltip());
    }
    @Test void transparentPixelsOfACheckedSpriteLetThePointerThroughInTheShownFrame() {
        var clear = new java.util.BitSet();
        clear.set(3);
        var mask = new DecisionPanel.Mask(6, 1, clear);
        var first = new DecisionPanel.Hit("a", "", "", 10, 20, 4, 2, "", true, null, new DecisionPanel.Pierce(mask, 10, 20, 4, 2, 0, 2));
        var second = new DecisionPanel.Hit("a", "", "", 10, 20, 4, 2, "", true, null, new DecisionPanel.Pierce(mask, 10, 20, 4, 2, 2, 2));
        assertTrue(first.contains(12.5, 21));
        assertTrue(second.contains(10.5, 21));
        assertFalse(second.contains(12.5, 21));
        assertFalse(second.contains(14, 21));
        assertTrue(new DecisionPanel.Hit("a", "", "", 10, 20, 4, 2, "", true, null, null).contains(12.5, 21));
    }
    @Test void buttonLabelsScrollWhenTheirCentredTextLeavesTheVisiblePart() {
        assertFalse(DecisionPanel.hidden(315, 12, 303, 223));
        assertTrue(DecisionPanel.hidden(315, 12, 303, 300));
        assertTrue(DecisionPanel.hidden(315, 12, 303, 338));
        assertFalse(DecisionPanel.hidden(315, 0, 315, 315));
        assertTrue(DecisionPanel.hidden(315, 0, 315, 316));
    }
    @Test void openedWindowsPlayTheSoundNamedByTheirSource() {
        assertEquals("ui.window_open", DecisionPanelWindows.openSound(new DecisionPanelView.Window(true, true, "menu_open_window", null)));
        assertEquals("", DecisionPanelWindows.openSound(new DecisionPanelView.Window(true, false, null, "event_header")));
        assertEquals("", DecisionPanelWindows.openSound(null));
    }
}
