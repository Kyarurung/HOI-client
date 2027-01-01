package dev.hoi.client.ui;

import static org.junit.jupiter.api.Assertions.*;

import dev.hoi.protocol.menu.MenuTab;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.junit.jupiter.api.Test;

final class UiSlideMotionTest {
    private static final int MILLIS = UiSlideSource.MILLIS;
    private static long at(int millis) { return millis * 1_000_000L; }
    private static List<Integer> places(UiSlideMotion motion, int from) {
        return java.util.stream.Stream.of(0, 75, 150, 225, 300).map(time -> motion.x(at(from + time), MILLIS)).toList();
    }
    @Test void enteringPanelSlowsDownTowardsItsPlace() {
        var motion = new UiSlideMotion(UiSlideSource.PRODUCTION, false, 0, MILLIS);
        assertEquals(List.of(-606, -137, -50, -20, -6), places(motion, 0));
        assertEquals(78, motion.y(at(75), MILLIS));
        assertFalse(motion.moving(at(300), MILLIS));
    }
    @Test void leavingPanelSpeedsUpTowardsTheEdge() {
        var motion = new UiSlideMotion(UiSlideSource.PRODUCTION, true, 0, MILLIS);
        motion.show(false, at(1000), MILLIS);
        assertEquals(List.of(-6, -9, -44, -196, -606), places(motion, 1000));
    }
    @Test void turningBackStartsWhereThePanelIs() {
        var motion = new UiSlideMotion(UiSlideSource.POLITICS, false, 0, MILLIS);
        int reached = motion.x(at(75), MILLIS);
        motion.show(false, at(75), MILLIS);
        assertEquals(reached, motion.x(at(75), MILLIS));
        int left = motion.x(at(225), MILLIS);
        assertTrue(left < reached && left > -606);
        motion.show(true, at(225), MILLIS);
        assertEquals(left, motion.x(at(225), MILLIS));
        motion.show(true, at(300), MILLIS);
        assertTrue(motion.moving(at(524), MILLIS));
        assertEquals(-5, motion.x(at(525), MILLIS));
    }
    @Test void everyMenuTabHasItsPanelAndSideWindowsPassBothAxes() {
        for (var tab : MenuTab.ORDER) assertTrue(UiSlideSource.of(tab).panel());
        var balance = new UiSlideMotion(UiSlideSource.POWER_BALANCE, false, 0, MILLIS);
        assertEquals(45, balance.x(0, MILLIS));
        assertEquals(0, balance.y(0, MILLIS));
        assertEquals(717, balance.x(at(300), MILLIS));
        assertEquals(2, balance.y(at(300), MILLIS));
    }
    @Test void partsBelongToTheWindowTheyAreDrawnIn() {
        var panel = new UiSlideWindow(UiSlideSource.LOGISTICS, .5f, -3, 39, 280, 720);
        var side = new UiSlideWindow(UiSlideSource.FUEL_INFO, .5f, 272, 39, 470, 500);
        var both = List.of(panel, side);
        assertEquals(UiSlideSource.LOGISTICS, UiPanelSlide.owner(new ScreenRectangle(0, 39, 280, 600), both));
        assertEquals(UiSlideSource.FUEL_INFO, UiPanelSlide.owner(new ScreenRectangle(272, 39, 198, 400), both));
        assertNull(UiPanelSlide.owner(new ScreenRectangle(900, 100, 40, 40), both));
        assertEquals(UiSlideSource.FUEL_INFO, UiPanelSlide.owner(new ScreenRectangle(460, 30, 14, 14), List.of(side)));
        assertNull(UiPanelSlide.owner(new ScreenRectangle(100, 100, 600, 300), List.of(side)));
    }
    @Test void leavingPanelTakesNoPointerAndMovingPanelTakesItWhereItIsDrawn() {
        long[] time = {0};
        var panel = new UiSlideWindow(UiSlideSource.PRODUCTION, .5f, -3, 39, 280, 720);
        var open = Map.of(UiSlideSource.PRODUCTION, List.of(panel));
        UiPanelSlide.clock = () -> time[0];
        try {
            UiPanelSlide.update(Map.of(), null);
            UiPanelSlide.update(open, null);
            time[0] = at(75);
            UiPanelSlide.update(open, null);
            assertEquals(new UiPanelSlide.SlidePointer(165, 200, false), UiPanelSlide.through(100, 200));
            assertTrue(UiPanelSlide.through(270, 200).blocked());
            time[0] = at(300);
            UiPanelSlide.update(open, null);
            assertEquals(new UiPanelSlide.SlidePointer(270, 200, false), UiPanelSlide.through(270, 200));
            UiPanelSlide.update(Map.of(), null);
            time[0] = at(525);
            UiPanelSlide.update(Map.of(), null);
            assertEquals(new UiPanelSlide.SlidePointer(100, 200, false), UiPanelSlide.through(100, 200));
            time[0] = at(600);
            UiPanelSlide.update(Map.of(), null);
        } finally { UiPanelSlide.clock = System::nanoTime; }
    }
}
