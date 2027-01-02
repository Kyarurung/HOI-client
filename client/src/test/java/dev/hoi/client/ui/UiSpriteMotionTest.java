package dev.hoi.client.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.hoi.client.ui.UiSpriteMotion.Kind;
import dev.hoi.client.ui.UiSpriteMotion.Layer;
import org.junit.jupiter.api.Test;

class UiSpriteMotionTest {
    private static Layer layer(Kind kind, double rotation, double seconds, double delay, boolean looping) { return new Layer("", "", kind, rotation, seconds, delay, looping); }
    @Test void aTurningTextureStartsUprightAndMakesOneRoundBeforeItRests() {
        var layer = layer(Kind.CLOCKWISE, 0, 20, .2, true);
        assertArrayEquals(new double[]{.5, .5}, layer.place(.5, .5, 164, 50, 164, 164, 7), 1e-9);
        assertArrayEquals(new double[]{0, .5 - 25 / 164.0}, layer.place(0, 0, 164, 50, 164, 164, 0), 1e-9);
        assertArrayEquals(new double[]{.5 - 25 / 164.0, 1}, layer.place(0, 0, 164, 50, 164, 164, 5), 1e-9);
        assertArrayEquals(layer.place(0, 0, 164, 50, 164, 164, 0), layer.place(0, 0, 164, 50, 164, 164, 20.1), 1e-9);
        assertArrayEquals(layer.place(0, 0, 164, 50, 164, 164, 1), layer.place(0, 0, 164, 50, 164, 164, 21.2), 1e-9);
        assertArrayEquals(layer.place(.2, .3, 164, 50, 164, 164, 5), layer(Kind.COUNTERCLOCKWISE, 0, 20, .2, true).place(.2, .3, 164, 50, 164, 164, 15), 1e-9);
    }
    @Test void aShineCrossesTheWholePictureOnce() {
        var layer = layer(Kind.SCROLL, -90, .75, 0, false);
        for (double u = 0; u <= 1; u += .25) for (double v = 0; v <= 1; v += .25) {
            assertTrue(layer.place(u, v, 87, 88, 87, 88, 0)[1] <= 0);
            assertTrue(layer.place(u, v, 87, 88, 87, 88, .75)[1] >= 1);
        }
        double[] left = layer.place(0, .5, 88, 88, 88, 88, .375), right = layer.place(1, .5, 88, 88, 88, 88, .375);
        assertEquals(1, left[1] - right[1], 1e-9);
        assertEquals(left[0], right[0], 1e-9);
        assertEquals(-1, layer(Kind.SCROLL, 90, .75, 0, false).place(0, .5, 88, 88, 88, 88, .375)[1] - layer(Kind.SCROLL, 90, .75, 0, false).place(1, .5, 88, 88, 88, 88, .375)[1], 1e-9);
    }
    @Test void aLoopingScrollWithoutRestKeepsItsSpeedForever() {
        var layer = layer(Kind.SCROLL, 0, 26, 0, true);
        double speed = (1.4142 * 50 / 61 * 164 / 50 + 1) / 26;
        assertEquals(speed, layer.place(.5, .5, 164, 50, 157, 61, 101)[1] - layer.place(.5, .5, 164, 50, 157, 61, 100)[1], 1e-9);
        assertEquals(50 / 61.0, layer.place(.5, 1, 164, 50, 157, 61, 0)[1] - layer.place(.5, 0, 164, 50, 157, 61, 0)[1], 1e-9);
    }
    @Test void aPulseRisesFallsAndRests() {
        var layer = layer(Kind.PULSE, 0, 2, .2, true);
        assertEquals(0, layer.pulse(0), 1e-9);
        assertEquals(.5, layer.pulse(.5), 1e-9);
        assertEquals(1, layer.pulse(1), 1e-9);
        assertEquals(0, layer.pulse(2.1), 1e-9);
        assertEquals(1, layer.pulse(3.2), 1e-9);
    }
}
