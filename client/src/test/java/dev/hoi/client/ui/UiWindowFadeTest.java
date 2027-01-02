package dev.hoi.client.ui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

final class UiWindowFadeTest {
    private static double alpha(double from, boolean shown, double frames, int millis) { return UiWindowFade.alpha(from, shown, Math.round(frames * 1e9 / 60), millis); }
    @Test void brightnessGathersTheElapsedTimeOfEveryFrameLikeTheOriginal() {
        double gathered = 0;
        for (int frame = 1; frame <= 11; frame++) {
            gathered = Math.min(1, gathered + frame / 60.0 / .5);
            assertEquals(gathered, alpha(0, true, frame, 500), 1e-6);
            assertEquals(1 - gathered, alpha(1, false, frame, 500), 1e-6);
        }
        assertEquals(1, alpha(0, true, 10.5, 500));
    }
    @Test void turningBackStartsAtTheBrightnessReached() {
        assertEquals(.4, alpha(.4, false, 0, 200), 1e-9);
        assertTrue(alpha(.4, false, 1, 200) < .4);
        assertEquals(0, alpha(.4, false, 60, 200));
    }
    @Test void noTimeMeansNoEffect() {
        assertEquals(1, alpha(0, true, 0, 0));
        assertEquals(0, alpha(1, false, 0, 0));
    }
    @Test void windowsKeepTheirOriginalTimes() {
        assertEquals(300, UiWindowFade.millis("hoi:division_window"));
        assertEquals(400, UiWindowFade.millis("hoi:combat_log"));
        assertEquals(0, UiWindowFade.millis("hoi:country_hud"));
    }
}
