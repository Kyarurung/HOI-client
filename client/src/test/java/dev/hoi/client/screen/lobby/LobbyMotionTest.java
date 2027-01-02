package dev.hoi.client.screen.lobby;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LobbyMotionTest {
    @Test void theHighestViewStaysInsideTheLoadedLandAndTheMap() {
        double aspect = 16 / 9.0;
        assertEquals(1500 / Math.tan(Math.toRadians(35)), LobbyCamera.ceiling(1e9, 70, aspect, 4096, 3000), 1e-6);
        assertEquals(4096 / 2.0 / aspect / Math.tan(Math.toRadians(35)), LobbyCamera.ceiling(1e9, 70, aspect, 4096, 1000), 1e-6);
        double near = LobbyCamera.ceiling(8 * 16 - 16, 70, aspect, 4096, 3000), far = LobbyCamera.ceiling(32 * 16 - 16, 70, aspect, 4096, 3000);
        assertTrue(far > near);
        assertEquals(496, far * Math.tan(Math.toRadians(35)) * Math.sqrt(1 + aspect * aspect), 1e-6);
        assertEquals(LobbyCamera.OVERVIEW, LobbyCamera.ceiling(2 * 16 - 16, 110, aspect, 4096, 3000));
    }
    @Test void theReadyLightSweepsForTwoSecondsAndRests() {
        assertEquals(0, LobbyReadyGlow.phase(0));
        assertEquals(.5, LobbyReadyGlow.phase(1000));
        assertEquals(1, LobbyReadyGlow.phase(2000));
        assertEquals(1, LobbyReadyGlow.phase(2199));
        assertEquals(0, LobbyReadyGlow.phase(2200));
    }
    @Test void windowsSlowDownAsTheyArrive() {
        assertEquals(1, LobbyScreen.remaining(0));
        assertEquals(.25, LobbyScreen.remaining(500));
        assertEquals(0, LobbyScreen.remaining(1000));
        assertEquals(0, LobbyScreen.remaining(60_000));
    }
}
